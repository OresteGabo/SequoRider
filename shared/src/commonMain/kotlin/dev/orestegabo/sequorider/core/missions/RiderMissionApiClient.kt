package dev.orestegabo.sequorider.core.missions

import dev.orestegabo.sequorider.core.network.NetworkConfig
import dev.orestegabo.sequorider.core.network.RiderRequestSession
import dev.orestegabo.sequorider.core.network.withRiderSession
import dev.orestegabo.sequorider.model.DropoffStop
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionServiceType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.PickupStop
import dev.orestegabo.sequorider.model.ProofRequirement
import dev.orestegabo.sequorider.model.RiderConsolidationReceipt
import dev.orestegabo.sequorider.model.RiderIncident
import dev.orestegabo.sequorider.model.RiderIncidentAction
import dev.orestegabo.sequorider.model.RiderParcelHolder
import dev.orestegabo.sequorider.model.RiderProblemLocation
import dev.orestegabo.sequorider.model.RiderProblemReason
import dev.orestegabo.sequorider.model.RiderProblemReceipt
import dev.orestegabo.sequorider.model.RiderProblemReport
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderRelayDepositReceipt
import dev.orestegabo.sequorider.model.RiderOfferMapPoint
import dev.orestegabo.sequorider.model.RiderOfferMapPreview
import dev.orestegabo.sequorider.model.RiderOfferTiming
import dev.orestegabo.sequorider.model.RiderStopLocation
import dev.orestegabo.sequorider.model.RiderWorkAvailability
import dev.orestegabo.sequorider.model.RiderWorkBlockReason
import dev.orestegabo.sequorider.model.RouteStop
import dev.orestegabo.sequorider.core.network.defaultNetworkJson
import dev.orestegabo.sequorider.platform.RiderApplicationDocumentLimit
import dev.orestegabo.sequorider.platform.isRiderApplicationJpeg
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
import io.ktor.client.request.accept
import io.ktor.client.request.bearerAuth
import io.ktor.http.contentType
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.round

class RiderMissionApiClient(
    private val baseUrl: String = NetworkConfig.BaseUrl,
    private val accessTokenProvider: () -> String?,
    private val httpClient: HttpClient = createMissionHttpClient(),
) {
    internal constructor(session: RiderRequestSession) : this(
        accessTokenProvider = { null },
        httpClient = createMissionHttpClient().withRiderSession(session),
    )

    suspend fun listMissions(courierId: String? = null, status: MissionStatus? = null): List<RiderMission> =
        httpClient.get(apiUrl("rider/missions")) {
            bearer()
            url { parameters.append("summary", "true") }
        }.body<List<DeliveryMissionDto>>()
            .map { it.toModel() }
            .filter { status == null || it.status == status }

    suspend fun getMission(missionId: String, includeRecipientDetails: Boolean = true): RiderMission =
        httpClient.get(apiUrl("rider/missions/$missionId")) {
            bearer()
        }.body<DeliveryMissionDto>().toModel(includeRecipientDetails = includeRecipientDetails)

    suspend fun acceptMission(missionId: String, offerAttempt: Long? = null): RiderMission =
        httpClient.post(apiUrl("rider/missions/$missionId/accept")) {
            bearer()
            accept(ContentType.Application.Json)
            if (offerAttempt != null) {
                require(offerAttempt > 0)
                contentType(ContentType.Application.Json)
                setBody(AcceptOfferRequest(offerAttempt))
            }
        }.body<DeliveryMissionDto>().toModel()

    suspend fun declineOffer(missionId: String, offerAttempt: Long) {
        require(offerAttempt > 0) { "An offer attempt is required to decline." }
        httpClient.post(apiUrl("rider/missions/$missionId/decline")) {
            bearer()
            contentType(ContentType.Application.Json)
            setBody(DeclineOfferRequest(offerAttempt))
        }
    }

    suspend fun cancelAssignment(missionId: String, assignmentAttempt: Long, reason: String) {
        require(assignmentAttempt >= 0)
        val normalizedReason = reason.splitToSequence('\n', '\r', '\t')
            .map(String::trim)
            .filter(String::isNotEmpty)
            .joinToString(" ")
        require(normalizedReason.isNotEmpty())
        val response = httpClient.post(apiUrl("rider/missions/$missionId/cancel")) {
            bearer()
            contentType(ContentType.Application.Json)
            setBody(CancelAssignmentRequest(normalizedReason, assignmentAttempt))
        }
        check(response.status == HttpStatusCode.NoContent)
    }

    suspend fun hasCancellationReceipt(missionId: String, assignmentAttempt: Long): Boolean {
        require(assignmentAttempt >= 0)
        return try {
            val response = httpClient.get(apiUrl("rider/missions/$missionId/cancel")) {
                bearer()
                url { parameters.append("assignmentAttempt", assignmentAttempt.toString()) }
            }
            response.status == HttpStatusCode.NoContent
        } catch (error: RiderMissionApiException) {
            if (error.statusCode == 404) false else throw error
        }
    }

    suspend fun startPickup(missionId: String): RiderMission =
        postMissionWithoutBody(missionId, "pickup/start")

    suspend fun markPickedUp(
        missionId: String,
        proofMetadata: String?,
        idempotencyKey: String?,
        receivedPackageCount: Int? = null,
        expectedAssignmentAt: String? = null,
    ): RiderMission {
        require(!proofMetadata.isNullOrBlank()) { "Pickup proof is required." }
        require(receivedPackageCount == null || receivedPackageCount > 0) { "Received package count must be positive." }
        return postMission(
            missionId, "pickup/complete",
            ProofRequest(
                proofMetadata = proofMetadata,
                idempotencyKey = idempotencyKey,
                receivedPackageCount = receivedPackageCount,
                expectedAssignmentAt = expectedAssignmentAt,
            ),
        )
    }

    suspend fun startDelivery(missionId: String): RiderMission =
        postMissionWithoutBody(missionId, "delivery/start")

    suspend fun markDelivered(missionId: String, proofMetadata: String?, deliveryPin: String?, idempotencyKey: String?): RiderMission =
        postMission(missionId, "delivery/complete", ProofRequest(proofMetadata = proofMetadata, deliveryPin = deliveryPin, idempotencyKey = idempotencyKey))

    suspend fun depositAtRelay(missionId: String, proofMetadata: String?, idempotencyKey: String?, relayPointId: String? = null, lockerCode: String? = null): RiderMission =
        postMission(missionId, "relay-deposit", ProofRequest(proofMetadata = proofMetadata, idempotencyKey = idempotencyKey, relayPointId = relayPointId, lockerCode = lockerCode))

    suspend fun reportProblem(missionId: String, report: RiderProblemReport): RiderMission {
        val request = ProblemRequest(
            reason = listOfNotNull(report.draft.reason.legacyLabel, report.draft.note).joinToString(". "),
            reasonCode = report.draft.reason.name,
            note = report.draft.note,
            expectedUpdatedAt = report.expectedUpdatedAt,
            idempotencyKey = report.idempotencyKey,
            location = report.draft.location,
            requestParcelTransfer = report.draft.requestParcelTransfer,
        )
        val photo = report.draft.photo?.jpeg ?: return postMission(missionId, "problem", request)
        require(photo.size <= RiderApplicationDocumentLimit && isRiderApplicationJpeg(photo))
        require(!report.expectedUpdatedAt.isNullOrBlank() && report.idempotencyKey.isNotBlank())
        val multipart = MultiPartFormDataContent(formData {
            append("report", defaultNetworkJson.encodeToString(ProblemRequest.serializer(), request),
                Headers.build { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) })
            append("evidenceSource", "CAMERA_CAPTURE")
            append("photo", photo, Headers.build {
                append(HttpHeaders.ContentType, ContentType.Image.JPEG.toString())
                append(HttpHeaders.ContentDisposition, "filename=incident.jpg")
            })
        })
        return httpClient.post(apiUrl("rider/missions/$missionId/problem")) {
            bearer()
            accept(ContentType.Application.Json)
            timeout {
                requestTimeoutMillis = 120_000L
                socketTimeoutMillis = 120_000L
            }
            contentType(multipart.contentType)
            setBody(multipart)
        }.body<DeliveryMissionDto>().toModel()
    }

    suspend fun getProblemReceipt(missionId: String, idempotencyKey: String?): RiderProblemReceipt? = try {
        httpClient.get(apiUrl("rider/missions/$missionId/problem")) {
            bearer()
            if (idempotencyKey != null) url { parameters.append("idempotencyKey", idempotencyKey) }
        }.body<ProblemReceiptDto>().toModel()
    } catch (error: RiderMissionApiException) {
        if (error.statusCode == 404 || error.statusCode == 405) null else throw error
    }

    suspend fun workAvailability(): RiderWorkAvailability =
        httpClient.get(apiUrl("rider/missions/availability")) {
            bearer()
        }.body<RiderWorkAvailabilityDto>().toModel()

    suspend fun setAvailableForOffers(available: Boolean): RiderWorkAvailability =
        httpClient.put(apiUrl("rider/missions/availability")) {
            bearer()
            contentType(ContentType.Application.Json)
            setBody(RiderOfferAvailabilityRequest(available))
        }.body<RiderWorkAvailabilityDto>().toModel()

    fun close() {
        httpClient.close()
    }

    private suspend inline fun <reified T : Any> postMission(missionId: String, action: String, body: T?): RiderMission =
        httpClient.post(apiUrl("rider/missions/$missionId/$action")) {
            bearer()
            accept(ContentType.Application.Json)
            contentType(ContentType.Application.Json)
            if (body != null) setBody(body)
        }.body<DeliveryMissionDto>().toModel()

    private suspend fun postMissionWithoutBody(missionId: String, action: String): RiderMission =
        httpClient.post(apiUrl("rider/missions/$missionId/$action")) {
            bearer()
            accept(ContentType.Application.Json)
        }.body<DeliveryMissionDto>().toModel()

    private fun io.ktor.client.request.HttpRequestBuilder.bearer() {
        accessTokenProvider()?.takeIf { it.isNotBlank() }?.let { bearerAuth(it) }
    }

    private fun apiUrl(path: String): String =
        "${baseUrl.trimEnd('/')}/api/${path.trimStart('/')}"
}

class NetworkRiderMissionRepository(
    private val apiClient: RiderMissionApiClient,
) : RiderMissionRepository {
    override fun close() = apiClient.close()
    override suspend fun listMissions(courierId: String?, status: MissionStatus?): List<RiderMission> =
        apiClient.listMissions(courierId, status)

    override suspend fun getMission(missionId: String, includeRecipientDetails: Boolean): RiderMission =
        apiClient.getMission(missionId, includeRecipientDetails)

    override suspend fun acceptMission(missionId: String, offerAttempt: Long?): RiderMission =
        apiClient.acceptMission(missionId, offerAttempt)

    override suspend fun declineOffer(missionId: String, offerAttempt: Long) =
        apiClient.declineOffer(missionId, offerAttempt)

    override suspend fun cancelAssignment(missionId: String, assignmentAttempt: Long, reason: String) =
        apiClient.cancelAssignment(missionId, assignmentAttempt, reason)

    override suspend fun hasCancellationReceipt(missionId: String, assignmentAttempt: Long): Boolean =
        apiClient.hasCancellationReceipt(missionId, assignmentAttempt)

    override suspend fun startPickup(missionId: String): RiderMission =
        apiClient.startPickup(missionId)

    override suspend fun markPickedUp(
        missionId: String,
        proofMetadata: String?,
        idempotencyKey: String?,
        receivedPackageCount: Int?,
        expectedAssignmentAt: String?,
    ): RiderMission = apiClient.markPickedUp(missionId, proofMetadata, idempotencyKey, receivedPackageCount, expectedAssignmentAt)

    override suspend fun startDelivery(missionId: String): RiderMission =
        apiClient.startDelivery(missionId)

    override suspend fun markDelivered(missionId: String, proofMetadata: String?, deliveryPin: String?, idempotencyKey: String?): RiderMission =
        apiClient.markDelivered(missionId, proofMetadata, deliveryPin, idempotencyKey)

    override suspend fun depositAtRelay(missionId: String, proofMetadata: String?, idempotencyKey: String?, relayPointId: String?, lockerCode: String?): RiderMission =
        apiClient.depositAtRelay(missionId, proofMetadata, idempotencyKey, relayPointId, lockerCode)

    override suspend fun reportProblem(missionId: String, report: RiderProblemReport): RiderMission =
        apiClient.reportProblem(missionId, report)

    override suspend fun getProblemReceipt(missionId: String, idempotencyKey: String?): RiderProblemReceipt? =
        apiClient.getProblemReceipt(missionId, idempotencyKey)

    override suspend fun workAvailability(): RiderWorkAvailability = apiClient.workAvailability()
    override suspend fun setAvailableForOffers(available: Boolean): RiderWorkAvailability = apiClient.setAvailableForOffers(available)

    override fun activeRoute() =
        dev.orestegabo.sequorider.model.RiderRoutePlan("", "", "", "", 0, emptyList())
}

@Serializable
private data class OfferMapDto(val pickup: OfferMapPointDto? = null, val dropoff: OfferMapPointDto? = null) {
    fun toModel(): RiderOfferMapPreview? {
        val safePickup = pickup?.toModel()
        val safeDropoff = dropoff?.toModel()
        return if (safePickup == null && safeDropoff == null) null else RiderOfferMapPreview(safePickup, safeDropoff)
    }
}

@Serializable
private data class OfferMapPointDto(val latitude: Double, val longitude: Double) {
    fun toModel(): RiderOfferMapPoint? {
        if (latitude !in -85.0..85.0 || longitude !in -180.0..180.0) return null
        if (!latitude.isOfferCellCenter() || !longitude.isOfferCellCenter()) return null
        return RiderOfferMapPoint(latitude, longitude)
    }

    private fun Double.isOfferCellCenter(): Boolean {
        // Only accept centers of the API's 0.02° privacy grid. Never render an exact stop as an offer preview.
        val cell = (this - 0.01) / 0.02
        return abs(cell - round(cell)) < 0.000001
    }
}

@Serializable
private data class DeliveryMissionDto(
    val id: String,
    val deliveryCode: String,
    val orderId: String,
    val merchantSubOrderId: String? = null,
    val courierId: String? = null,
    val deliveryMode: MissionServiceType,
    val status: MissionStatus,
    val destinationType: MissionDestinationType,
    val assignedAt: String? = null,
    val acceptedAt: String? = null,
    val pickupAt: String? = null,
    val deliveredAt: String? = null,
    val relayDepositedAt: String? = null,
    val customerDeliveryFeeCfa: Int = 0,
    val courierFeeCfa: Int? = null,
    val shortfallCfa: Int = 0,
    val problemMetadata: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val packageCount: Int = 0,
    val pickupName: String? = null,
    val pickupArea: String? = null,
    val pickupContactPhone: String? = null,
    val pickupSource: String? = null,
    val pickupReference: String? = null,
    val operatorPickupRequired: Boolean = false,
    val deliveryPinRequired: Boolean? = null,
    val pickupSite: StopSiteDto? = null,
    val dropoffName: String? = null,
    val dropoffArea: String? = null,
    val homeDestination: HomeDestinationDto? = null,
    val relayDestination: RelayDestinationDto? = null,
    val relayPointId: String? = null,
    val relayParcelReference: String? = null,
    val relayDepositReceipt: RelayDepositReceiptDto? = null,
    val consolidationReceipt: ConsolidationReceiptDto? = null,
    val incident: IncidentDto? = null,
    val deliveryOption: DeliveryModeDto? = null,
    val assignmentWorkforceType: String? = null,
    val publicReference: String? = null,
    val orderReference: String? = null,
    val merchantSubOrderReference: String? = null,
    val offerAttempt: Long? = null,
    val offerOpenedAt: String? = null,
    val offerExpiresAt: String? = null,
    val offerServerTime: String? = null,
    val offerFareCfa: Int? = null,
    val assignmentAttempt: Long? = null,
    val offerMap: OfferMapDto? = null,
    val operationsSupportPhone: String? = null,
) {
    fun toModel(includeRecipientDetails: Boolean = false): RiderMission {
        val scopedDetail = includeRecipientDetails && !courierId.isNullOrBlank()
        val collecting = scopedDetail && status == MissionStatus.ACCEPTED_BY_COURIER
        val delivering = scopedDetail && status == MissionStatus.PICKED_UP_FROM_SELLER
        val recipient = homeDestination.takeIf { delivering && destinationType == MissionDestinationType.CUSTOMER_ADDRESS }
        val relay = relayDestination.takeIf { delivering && destinationType == MissionDestinationType.RELAY_POINT }
        val scopedPickupSite = pickupSite.takeIf { collecting }
        val receipt = consolidationReceipt.takeIf {
            scopedDetail && destinationType == MissionDestinationType.SEQUO_CONSOLIDATION &&
                (status == MissionStatus.PICKED_UP_FROM_SELLER || status == MissionStatus.HANDED_TO_SEQUO)
        }
        val receivingSite = receipt?.receivingSite.takeIf { delivering && receipt?.awaitingOperationsReceipt == true }
        val confirmedPickupName = pickupName?.trim()?.takeIf(String::isNotBlank)
        val pickup = PickupStop(
            id = merchantSubOrderId ?: id,
            title = confirmedPickupName ?: merchantSubOrderReference?.takeIf(String::isNotBlank) ?: merchantSubOrderId ?: publicReference?.takeIf(String::isNotBlank) ?: deliveryCode,
            area = pickupArea?.trim().orEmpty(),
            merchantSubOrderId = merchantSubOrderId,
            completed = pickupAt != null,
        )
        val reportedDropoffArea = dropoffArea?.trim()?.takeIf(String::isNotBlank)
        val relayArea = relayDestination?.let { stopAddress(it.neighborhood, it.city) }.orEmpty()
        val dropoffAddress = when {
            relay != null -> stopAddress(relay.landmark, relay.neighborhood, relay.city)
            recipient != null -> stopAddress(recipient.streetHint, recipient.area, recipient.city)
            receivingSite != null -> receivingSite.displayAddress()
            else -> ""
        }
        val currentStop = when {
            collecting -> RiderStopLocation(
                address = if (scopedPickupSite != null) {
                    scopedPickupSite.displayAddress().takeIf { scopedPickupSite.hasAddressDetail() }.orEmpty()
                } else {
                    pickup.area.takeIf(String::isNotBlank)?.let { stopAddress(confirmedPickupName, it) }.orEmpty()
                },
                latitude = scopedPickupSite?.latitude,
                longitude = scopedPickupSite?.longitude,
                contactPhone = pickupContactPhone,
            )
            recipient != null -> RiderStopLocation(
                address = dropoffAddress.takeUnless { recipient.streetHint.isNullOrBlank() && recipient.area.isNullOrBlank() }.orEmpty(),
                latitude = recipient.latitude,
                longitude = recipient.longitude,
                contactPhone = recipient.phoneNumber,
            )
            relay != null -> RiderStopLocation(
                address = dropoffAddress.takeUnless { relay.landmark.isNullOrBlank() && relay.neighborhood.isNullOrBlank() }.orEmpty(),
                latitude = relay.latitude,
                longitude = relay.longitude,
            )
            receivingSite != null -> RiderStopLocation(
                address = dropoffAddress.takeIf { receivingSite.hasAddressDetail() }.orEmpty(),
                latitude = receivingSite.latitude,
                longitude = receivingSite.longitude,
            )
            else -> null
        }
        val dropoff = DropoffStop(
            id = "$id-dropoff",
            destinationType = destinationType,
            title = receivingSite?.name?.trim()?.takeIf(String::isNotBlank)
                ?: dropoffName ?: relayDestination?.name ?: recipient?.recipientName ?: destinationType.name,
            area = dropoffAddress.ifBlank { reportedDropoffArea ?: relayArea },
            completed = deliveredAt != null || relayDepositedAt != null || status == MissionStatus.HANDED_TO_SEQUO,
        )
        return RiderMission(
            id = id,
            code = deliveryCode,
            orderId = orderId,
            publicReference = publicReference,
            orderReference = orderReference,
            merchantSubOrderReference = merchantSubOrderReference,
            merchantSubOrderId = merchantSubOrderId,
            courierId = courierId,
            serviceType = deliveryMode,
            destinationType = destinationType,
            relayPointId = relayPointId?.trim()?.takeIf(String::isNotBlank) ?: relayDestination?.id,
            relayParcelReference = relayParcelReference?.trim()?.takeIf(String::isNotBlank),
            relayDepositReceipt = relayDepositReceipt?.takeIf {
                scopedDetail && destinationType == MissionDestinationType.RELAY_POINT && !relayDepositedAt.isNullOrBlank() &&
                    (status == MissionStatus.DEPOSITED_AT_RELAY || status == MissionStatus.RELEASED_BY_RELAY)
            }?.let { receipt ->
                RiderRelayDepositReceipt(
                    receipt.address?.trim()?.takeIf(String::isNotBlank),
                    receipt.lockerCode?.trim()?.takeIf(String::isNotBlank),
                )
            },
            status = status,
            pickupStops = listOf(pickup),
            dropoffStop = dropoff,
            routeStops = listOf(
                RouteStop(1, pickup.title, pickup.area, deliveryMode.name, pickup.completed),
                RouteStop(2, dropoff.title, dropoff.area, destinationType.name, dropoff.completed),
            ),
            proofRequirements = proofRequirements(),
            pickupName = confirmedPickupName.orEmpty(),
            pickupSource = pickupSource ?: "MERCHANT".takeIf { merchantSubOrderId != null },
            pickupReference = pickupReference?.trim()?.takeIf { collecting && it.isNotBlank() },
            operatorPickupRequired = operatorPickupRequired,
            pickupArea = pickup.area,
            dropoffArea = reportedDropoffArea ?: dropoff.area,
            packageCount = packageCount,
            distanceKm = "",
            etaMinutes = 0,
            expectedPayoutCfa = courierFeeCfa?.takeIf { it >= 0 },
            customerDeliveryFeeCfa = customerDeliveryFeeCfa,
            shortfallCfa = shortfallCfa,
            slaLabel = deliveryOption?.timingLabel().orEmpty(),
            deliveryOptionId = deliveryOption?.id,
            assignmentWorkforceType = assignmentWorkforceType,
            customerDeliveryNote = recipient?.streetHint,
            assignedAt = assignedAt,
            acceptedAt = acceptedAt,
            pickupAt = pickupAt,
            relayDepositedAt = relayDepositedAt,
            deliveredAt = deliveredAt,
            problemMetadata = problemMetadata,
            createdAt = createdAt,
            updatedAt = updatedAt,
            offerAttempt = offerAttempt?.takeIf { it > 0 && status == MissionStatus.OFFERED_TO_COURIER },
            offerExpiresAt = offerExpiresAt.takeIf { status == MissionStatus.OFFERED_TO_COURIER },
            // Keep list snapshots stable while polling. The detail response anchors the visible timer.
            offerTiming = if (includeRecipientDetails && status == MissionStatus.OFFERED_TO_COURIER) {
                RiderOfferTiming.fromServer(offerOpenedAt, offerExpiresAt, offerServerTime)
            } else null,
            offerFareCfa = offerFareCfa?.takeIf { it >= 0 && status == MissionStatus.OFFERED_TO_COURIER },
            assignmentAttempt = assignmentAttempt?.takeIf {
                it >= 0 && status == MissionStatus.ACCEPTED_BY_COURIER && !courierId.isNullOrBlank() &&
                    pickupAt == null && relayDepositedAt == null && deliveredAt == null
            },
            currentStop = currentStop,
            operationsSupportPhone = operationsSupportPhone?.takeIf { scopedDetail && it.matches(E164SupportNumber) },
            incident = incident?.toModel(),
            offerMap = offerMap?.takeIf { includeRecipientDetails && status == MissionStatus.OFFERED_TO_COURIER }?.toModel(),
            consolidationReceipt = receipt?.let {
                RiderConsolidationReceipt(it.packageReference?.trim()?.takeIf(String::isNotBlank), it.awaitingOperationsReceipt)
            },
        )
    }

    private fun proofRequirements(): List<ProofRequirement> =
        when (status) {
            MissionStatus.OFFERED_TO_COURIER,
            MissionStatus.CREATED,
            -> emptyList()
            MissionStatus.ACCEPTED_BY_COURIER -> listOf(
                if (operatorPickupRequired) ProofRequirement.OPERATOR_PICKUP_HANDOFF else ProofRequirement.SELLER_PICKUP_PROOF,
            )
            MissionStatus.PICKED_UP_FROM_SELLER -> when (destinationType) {
                MissionDestinationType.RELAY_POINT -> listOf(ProofRequirement.RELAY_DEPOSIT_PROOF)
                MissionDestinationType.CUSTOMER_ADDRESS -> listOfNotNull(
                    ProofRequirement.CUSTOMER_DELIVERY_PROOF,
                    ProofRequirement.DELIVERY_PIN.takeIf { deliveryPinRequired != false },
                )
                MissionDestinationType.SEQUO_CONSOLIDATION -> emptyList()
            }
            MissionStatus.DEPOSITED_AT_RELAY,
            MissionStatus.HANDED_TO_SEQUO,
            MissionStatus.DELIVERED_TO_CUSTOMER,
            MissionStatus.RELEASED_BY_RELAY,
            MissionStatus.PROBLEM_REPORTED,
            MissionStatus.CANCELLED,
            -> emptyList()
        }
}

@Serializable
private data class AcceptOfferRequest(val offerAttempt: Long)

@Serializable
private data class DeclineOfferRequest(val offerAttempt: Long)

@Serializable
private data class RiderOfferAvailabilityRequest(val availableForOffers: Boolean)

@Serializable
private data class RiderWorkAvailabilityDto(
    val canTakeNewWork: Boolean,
    val reason: String? = null,
    val availableForOffers: Boolean? = null,
    val canChangeAvailability: Boolean = false,
) {
    fun toModel(): RiderWorkAvailability = RiderWorkAvailability(
        canTakeNewWork = canTakeNewWork,
        reason = RiderWorkBlockReason.entries.firstOrNull { it.name == reason },
        availableForOffers = availableForOffers,
        canChangeAvailability = canChangeAvailability,
    )
}

@Serializable
private data class ProofRequest(
    val relayPointId: String? = null,
    val lockerCode: String? = null,
    val proofMetadata: String? = null,
    val deliveryPin: String? = null,
    val idempotencyKey: String? = null,
    val receivedPackageCount: Int? = null,
    val expectedAssignmentAt: String? = null,
)

@Serializable
private data class CancelAssignmentRequest(val reason: String, val assignmentAttempt: Long)

@Serializable
private data class ProblemRequest(
    val reason: String,
    val reasonCode: String,
    val note: String?,
    val expectedUpdatedAt: String?,
    val idempotencyKey: String,
    val location: RiderProblemLocation? = null,
    val requestParcelTransfer: Boolean = false,
)

@Serializable
private data class IncidentDto(
    val holder: String? = null,
    val nextAction: String? = null,
    val awaitingOperations: Boolean = false,
    val reasonCode: String? = null,
    val note: String? = null,
    val photoAttached: Boolean = false,
    val location: RiderProblemLocation? = null,
    val requestParcelTransfer: Boolean = false,
) {
    fun toModel() = RiderIncident(
        holder = RiderParcelHolder.entries.firstOrNull { it.name == holder } ?: RiderParcelHolder.UNKNOWN,
        nextAction = RiderIncidentAction.entries.firstOrNull { it.name == nextAction } ?: RiderIncidentAction.CONTACT_OPERATIONS,
        awaitingOperations = awaitingOperations,
        reason = RiderProblemReason.entries.firstOrNull { it.name == reasonCode },
        note = note?.trim()?.takeIf(String::isNotBlank),
        photoAttached = photoAttached,
        location = location?.takeIf {
            it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 &&
                it.accuracyMeters?.let { accuracy -> accuracy.isFinite() && accuracy > 0 } != false
        },
        requestParcelTransfer = requestParcelTransfer,
    )
}

@Serializable
private data class ProblemReceiptDto(
    val assignmentReleased: Boolean,
    val incident: IncidentDto? = null,
    val photoAttached: Boolean = false,
    val requestParcelTransfer: Boolean = false,
) {
    fun toModel() = RiderProblemReceipt(
        assignmentReleased = assignmentReleased,
        incident = incident?.toModel(),
        photoAttached = photoAttached || incident?.photoAttached == true,
        requestParcelTransfer = requestParcelTransfer || incident?.requestParcelTransfer == true,
    )
}

private val E164SupportNumber = Regex("[+][1-9][0-9]{6,14}")

private fun createMissionHttpClient(json: Json = Json { ignoreUnknownKeys = true; isLenient = true }): HttpClient =
    HttpClient {
        expectSuccess = true
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 30_000
        }
        install(ContentNegotiation) { json(json) }
        HttpResponseValidator {
            handleResponseExceptionWithRequest { cause, _ ->
                when (cause) {
                    is ClientRequestException -> throw RiderMissionApiException(cause.response.status.value, cause.response.bodyAsText(), cause)
                    is ServerResponseException -> throw RiderMissionApiException(cause.response.status.value, cause.response.bodyAsText(), cause)
                }
            }
        }
    }

class RiderMissionApiException(
    val statusCode: Int,
    val responseBody: String?,
    cause: Throwable,
) : Exception("Rider mission API request failed.", cause)



@Serializable
private data class ConsolidationReceiptDto(
    val packageReference: String? = null,
    val awaitingOperationsReceipt: Boolean,
    val receivingSite: StopSiteDto? = null,
)

@Serializable
private data class StopSiteDto(
    val name: String? = null,
    val streetAddress: String? = null,
    val city: String? = null,
    val neighborhood: String? = null,
    val landmark: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
) {
    fun displayAddress(): String = stopAddress(streetAddress, landmark, neighborhood, city)
    fun hasAddressDetail(): Boolean = !streetAddress.isNullOrBlank() || !landmark.isNullOrBlank() || !neighborhood.isNullOrBlank()
}

@Serializable
private data class HomeDestinationDto(
    val recipientName: String? = null,
    val phoneNumber: String? = null,
    val city: String? = null,
    val area: String? = null,
    val streetHint: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Serializable
private data class RelayDepositReceiptDto(val address: String? = null, val lockerCode: String? = null)

@Serializable
private data class RelayDestinationDto(
    val id: String,
    val name: String,
    val city: String? = null,
    val neighborhood: String? = null,
    val landmark: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

private fun stopAddress(vararg parts: String?): String = parts
    .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
    .distinct()
    .joinToString(", ")

@Serializable
private data class DeliveryModeDto(
    val id: String? = null,
    val etaMinMinutes: Int? = null,
    val etaMaxMinutes: Int? = null,
) {
    fun timingLabel(): String {
        val min = etaMinMinutes ?: return ""
        val max = etaMaxMinutes ?: return ""
        if (min <= 0 || max < min) return ""
        return if (min == max) "$min min" else "$min–$max min"
    }
}
