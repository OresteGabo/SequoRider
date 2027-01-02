package dev.orestegabo.sequorider.model

import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

enum class RiderSection {
    Home,
    Missions,
    ActiveRoute,
    History,
    Payout,
    Account,
}

enum class RiderFleetClass {
    InternalDriver,
    FreelanceMoto,
    FreelanceBicycle,
}

enum class RiderAvailability {
    Available,
    OnMission,
    Offline,
}

enum class MissionStatus {
    CREATED,
    OFFERED_TO_COURIER,
    ACCEPTED_BY_COURIER,
    PICKED_UP_FROM_SELLER,
    DEPOSITED_AT_RELAY,
    HANDED_TO_SEQUO,
    DELIVERED_TO_CUSTOMER,
    RELEASED_BY_RELAY,
    PROBLEM_REPORTED,
    CANCELLED,
}

enum class MissionServiceType {
    STANDARD,
    EXPRESS,
    PROGRAMMED,
    CLICK_COLLECT,
    RELAY,
}

enum class MissionDestinationType {
    CUSTOMER_ADDRESS,
    RELAY_POINT,
    SEQUO_CONSOLIDATION,
}

enum class ProofRequirement {
    SELLER_PICKUP_PROOF,
    OPERATOR_PICKUP_HANDOFF,
    CUSTOMER_DELIVERY_PROOF,
    DELIVERY_PIN,
    RELAY_DEPOSIT_PROOF,
    PROBLEM_REASON,
}

enum class PayoutStatus {
    NotApplicable,
    Estimated,
    PendingCompletion,
    Available,
    OnHold,
    ReviewRequired,
    Requested,
    Processing,
    Paid,
}

enum class PayoutEntryStatus {
    NOT_APPLICABLE,
    AVAILABLE,
    ON_HOLD,
    PROCESSING,
    PAID,
    CORRECTED,
    REVIEW_REQUIRED,
}

internal enum class RiderPayWorkforce { Independent, Salaried, Unknown }

internal fun String?.riderPayWorkforce(): RiderPayWorkforce = when (this?.trim()?.uppercase()) {
    "FREELANCER", "INDEPENDENT" -> RiderPayWorkforce.Independent
    "SEQUO_SALARIED", "SEQUOSALARIED", "SALARIED" -> RiderPayWorkforce.Salaried
    else -> RiderPayWorkforce.Unknown
}

data class RiderProfile(
    val riderId: String,
    val displayName: String,
    val fleetClass: RiderFleetClass?,
    val availability: RiderAvailability?,
    val serviceZone: String,
    val payoutProvider: String?,
    val kycApproved: Boolean?,
    val publicReference: String? = null,
)

data class RiderMission(
    val id: String,
    val code: String,
    val orderId: String,
    val merchantSubOrderId: String?,
    val courierId: String?,
    val serviceType: MissionServiceType,
    val destinationType: MissionDestinationType,
    val status: MissionStatus,
    val pickupStops: List<PickupStop>,
    val dropoffStop: DropoffStop,
    val routeStops: List<RouteStop>,
    val proofRequirements: List<ProofRequirement>,
    val pickupName: String,
    val pickupArea: String,
    val dropoffArea: String,
    val packageCount: Int,
    val distanceKm: String,
    val etaMinutes: Int,
    val expectedPayoutCfa: Int?,
    val customerDeliveryFeeCfa: Int,
    val shortfallCfa: Int,
    val slaLabel: String,
    val customerDeliveryNote: String? = null,
    val assignedAt: String? = null,
    val acceptedAt: String? = null,
    val pickupAt: String? = null,
    val relayDepositedAt: String? = null,
    val deliveredAt: String? = null,
    val problemMetadata: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val relayPointId: String? = null,
    val deliveryOptionId: String? = null,
    val pickupSource: String? = null,
    val assignmentWorkforceType: String? = null,
    val publicReference: String? = null,
    val orderReference: String? = null,
    val merchantSubOrderReference: String? = null,
    val offerAttempt: Long? = null,
    val assignmentAttempt: Long? = null,
    val currentStop: RiderStopLocation? = null,
    val pickupReference: String? = null,
    val operatorPickupRequired: Boolean = false,
    val relayParcelReference: String? = null,
    val consolidationReceipt: RiderConsolidationReceipt? = null,
    val incident: RiderIncident? = null,
    val offerMap: RiderOfferMapPreview? = null,
    val offerExpiresAt: String? = null,
    val offerTiming: RiderOfferTiming? = null,
    val offerFareCfa: Int? = null,
    val operationsSupportPhone: String? = null,
    val relayDepositReceipt: RiderRelayDepositReceipt? = null,
) {
    val displayReference: String get() = publicReference?.takeIf(String::isNotBlank) ?: code
    val displayOrderReference: String get() = orderReference?.takeIf(String::isNotBlank) ?: orderId
}

data class RiderOfferMapPoint(val latitude: Double, val longitude: Double)

data class RiderOfferMapPreview(val pickup: RiderOfferMapPoint?, val dropoff: RiderOfferMapPoint?)

internal fun RiderMission.payEstimateCfa(): Int? =
    expectedPayoutCfa?.takeIf { it >= 0 && assignmentWorkforceType.riderPayWorkforce() != RiderPayWorkforce.Salaried }

data class RiderConsolidationReceipt(
    val packageReference: String?,
    val awaitingOperationsReceipt: Boolean,
)

data class RiderRelayDepositReceipt(val address: String?, val lockerCode: String?)

internal fun RiderMission.hasRecordedRelayDeposit(): Boolean =
    destinationType == MissionDestinationType.RELAY_POINT && !relayDepositedAt.isNullOrBlank() &&
        (status == MissionStatus.DEPOSITED_AT_RELAY || status == MissionStatus.RELEASED_BY_RELAY) &&
        incident?.awaitingOperations != true

data class RiderStopLocation(
    val address: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val contactPhone: String? = null,
)

internal fun RiderMission.isInProgress(): Boolean = when (status) {
    MissionStatus.ACCEPTED_BY_COURIER, MissionStatus.PICKED_UP_FROM_SELLER -> true
    MissionStatus.PROBLEM_REPORTED -> !courierId.isNullOrBlank() || acceptedAt != null || pickupAt != null || incident?.awaitingOperations == true
    MissionStatus.CANCELLED -> incident?.awaitingOperations == true
    else -> false
}

data class PickupStop(
    val id: String,
    val title: String,
    val area: String,
    val merchantSubOrderId: String?,
    val completed: Boolean,
)

data class DropoffStop(
    val id: String,
    val destinationType: MissionDestinationType,
    val title: String,
    val area: String,
    val completed: Boolean,
)

data class RouteStop(
    val sequence: Int,
    val title: String,
    val area: String,
    val detail: String,
    val completed: Boolean,
)

data class RiderWorkAvailability(
    val canTakeNewWork: Boolean,
    val reason: RiderWorkBlockReason?,
    val availableForOffers: Boolean? = null,
    val canChangeAvailability: Boolean = false,
)

enum class RiderWorkBlockReason {
    SELF_PAUSED,
    ACCOUNT_UNAVAILABLE,
    PAUSED,
    WORKFORCE_UNSET,
    VEHICLE_UNSUPPORTED,
    AT_CAPACITY,
}

data class RiderRoutePlan(
    val routeId: String,
    val routeType: String,
    val headline: String,
    val totalDistanceKm: String,
    val estimatedDurationMin: Int,
    val stops: List<RouteStop>,
)

data class PayoutSummary(
    val availableCfa: Int,
    val pendingReviewCfa: Int,
    val onHoldCfa: Int,
    val lastPayoutCfa: Int? = null,
    val status: PayoutStatus,
    val payable: Boolean = true,
    val paidOrProcessingCfa: Int = 0,
    val historyCount: Int = 0,
    val message: String? = null,
    val workforceType: String? = null,
    val earnedTotalCfa: Int? = null,
    val settledMissionCount: Int? = null,
    val processingCfa: Int? = null,
    val paidCfa: Int? = null,
    val transferStatus: String? = null,
    val unverifiedTransferCfa: Int? = null,
    val reviewRequiredCfa: Int? = null,
)

data class PayoutHistoryItem(
    val id: String,
    val missionId: String,
    val amountCfa: Int,
    val payableAmountCfa: Int,
    val status: PayoutEntryStatus,
    val payableToRider: Boolean,
    val description: String,
    val createdAt: String,
    val workforceType: String? = null,
    val account: String? = null,
    val direction: String? = null,
    val publicReference: String? = null,
    val missionReference: String? = null,
) {
    // Amounts are magnitudes in the ledger; the server direction determines the display sign.
    val recordedPayImpactCfa: Int?
        get() = when {
            status == PayoutEntryStatus.NOT_APPLICABLE || payableAmountCfa == 0 -> 0
            direction == "Debit" -> if (payableAmountCfa > 0) -payableAmountCfa else payableAmountCfa
            direction == "Credit" && payableAmountCfa >= 0 -> payableAmountCfa
            else -> null
        }
}

enum class RiderNotificationSeverity {
    INFO,
    ACTION_REQUIRED,
    URGENT,
    SECURITY,
    FINANCIAL,
}

enum class RiderNotificationEventType {
    ORDER_READY_FOR_PICKUP,
    DIRECT_DELIVERED,
    RELAY_PARCEL_DEPOSITED,
    RELAY_PARCEL_DELAYED,
    RIDER_MISSION_OFFERED,
    RIDER_MISSION_UPDATED,
    RIDER_ACCEPTED_MISSION,
    RIDER_PICKED_UP,
    RIDER_ARRIVED,
    DELIVERY_PROBLEM_REPORTED,
    MISSING_DEPOT_BLOCKED_TOUR,
    PAYOUT_SENT,
    OTHER,
}

enum class RiderNotificationPreferenceEventType {
    ALL,
    RIDER_MISSION_OFFERED,
    RIDER_MISSION_UPDATED,
    RIDER_ACCEPTED_MISSION,
    RIDER_PICKED_UP,
    RIDER_ARRIVED,
    DELIVERY_PROBLEM_REPORTED,
    MISSING_DEPOT_BLOCKED_TOUR,
    PAYOUT_SENT,
}

data class RiderNotification(
    val id: String,
    val eventId: String,
    val appFamily: String = "SEQUO_RIDER",
    val eventType: RiderNotificationEventType,
    val severity: RiderNotificationSeverity = RiderNotificationSeverity.INFO,
    val title: String,
    val body: String,
    val actionUrl: String? = null,
    val readAt: String? = null,
    val archivedAt: String? = null,
    val createdAt: String,
    val missionTarget: RiderNotificationMissionTarget? = null,
    val deliveredInApp: Boolean = true,
) {
    val unread: Boolean get() = readAt == null
    val archived: Boolean get() = archivedAt != null
    val showsUnreadBadge: Boolean get() = deliveredInApp && unread && !archived
}

data class RiderNotificationMissionTarget(val missionId: String, val offerAttempt: Long? = null)

data class RiderNotificationPreference(
    val id: String? = null,
    val appFamily: String = "SEQUO_RIDER",
    val eventType: RiderNotificationPreferenceEventType = RiderNotificationPreferenceEventType.ALL,
    val pushEnabled: Boolean = true,
    val inAppEnabled: Boolean = true,
    val smsEnabled: Boolean = false,
    val quietHoursStart: String? = null,
    val quietHoursEnd: String? = null,
)

fun Int.formatCfa(): String = "$this FCFA"

object DemoRiderData {
    private val previewNow = Clock.System.now()
    private val completedDeliveries = listOf(
        completedDelivery("0998", "Boulangerie du Port", "Tokoin", "Ablogamé", 850, previewNow - 25.minutes),
        completedDelivery("0996", "Marché d’Assigamé", "Assigamé", "Bè", 1_100, previewNow - 62.minutes),
        completedDelivery("0995", "Les Saveurs de Lomé", "Dékon", "Tokoin", 700, previewNow - 1.days),
    )

    val profile = RiderProfile(
        riderId = "demo-rider",
        displayName = "Afi Mensah",
        fleetClass = RiderFleetClass.FreelanceMoto,
        availability = RiderAvailability.Available,
        serviceZone = "Lome Centre",
        payoutProvider = "Yas Togo",
        kycApproved = true,
    )

    val missions = listOf(
        RiderMission(
            id = "mission-1001",
            code = "SR-1001",
            orderId = "order-1001",
            merchantSubOrderId = "sub-order-1001",
            courierId = "demo-rider",
            serviceType = MissionServiceType.EXPRESS,
            destinationType = MissionDestinationType.CUSTOMER_ADDRESS,
            status = MissionStatus.OFFERED_TO_COURIER,
            pickupStops = listOf(PickupStop("pickup-1001", "Akif Burger", "Agoe", "sub-order-1001", completed = false)),
            dropoffStop = DropoffStop("dropoff-1001", MissionDestinationType.CUSTOMER_ADDRESS, "Customer handoff", "Tokoin", completed = false),
            routeStops = emptyList(),
            proofRequirements = listOf(ProofRequirement.SELLER_PICKUP_PROOF, ProofRequirement.CUSTOMER_DELIVERY_PROOF, ProofRequirement.DELIVERY_PIN),
            pickupName = "Akif Burger",
            pickupArea = "Agoe",
            dropoffArea = "Tokoin",
            packageCount = 1,
            distanceKm = "4.8 km",
            etaMinutes = 18,
            expectedPayoutCfa = 650,
            customerDeliveryFeeCfa = 400,
            shortfallCfa = 250,
            slaLabel = "Hot food priority",
            offerAttempt = 1,
            offerMap = RiderOfferMapPreview(
                pickup = RiderOfferMapPoint(6.23, 1.21),
                dropoff = RiderOfferMapPoint(6.15, 1.23),
            ),
        ),
        RiderMission(
            id = "mission-1002",
            code = "SR-1002",
            orderId = "order-1002",
            merchantSubOrderId = "sub-order-1002",
            courierId = "demo-rider",
            serviceType = MissionServiceType.STANDARD,
            destinationType = MissionDestinationType.CUSTOMER_ADDRESS,
            status = MissionStatus.ACCEPTED_BY_COURIER,
            pickupStops = listOf(PickupStop("pickup-1002", "Marche de Mulhouse", "Assigame", "sub-order-1002", completed = false)),
            dropoffStop = DropoffStop("dropoff-1002", MissionDestinationType.CUSTOMER_ADDRESS, "Customer handoff", "Be", completed = false),
            routeStops = emptyList(),
            proofRequirements = listOf(ProofRequirement.SELLER_PICKUP_PROOF, ProofRequirement.CUSTOMER_DELIVERY_PROOF),
            pickupName = "Marche de Mulhouse",
            pickupArea = "Assigame",
            dropoffArea = "Be",
            packageCount = 3,
            distanceKm = "6.2 km",
            etaMinutes = 28,
            expectedPayoutCfa = 900,
            customerDeliveryFeeCfa = 700,
            shortfallCfa = 200,
            slaLabel = "Grouped pickup",
            customerDeliveryNote = "Customer prefers one consolidated package.",
        ),
        RiderMission(
            id = "mission-0997",
            code = "SR-0997",
            orderId = "order-0997",
            merchantSubOrderId = "sub-order-0997",
            courierId = "demo-rider",
            serviceType = MissionServiceType.EXPRESS,
            destinationType = MissionDestinationType.CUSTOMER_ADDRESS,
            status = MissionStatus.PROBLEM_REPORTED,
            pickupStops = listOf(PickupStop("pickup-0997", "Tacos Express", "Be", "sub-order-0997", completed = true)),
            dropoffStop = DropoffStop("dropoff-0997", MissionDestinationType.CUSTOMER_ADDRESS, "Customer handoff", "Hedzranawoe", completed = false),
            routeStops = emptyList(),
            proofRequirements = listOf(ProofRequirement.PROBLEM_REASON),
            pickupName = "Tacos Express",
            pickupArea = "Be",
            dropoffArea = "Hedzranawoe",
            packageCount = 1,
            distanceKm = "5.4 km",
            etaMinutes = 0,
            expectedPayoutCfa = 650,
            customerDeliveryFeeCfa = 400,
            shortfallCfa = 250,
            slaLabel = "Support review",
            pickupAt = (previewNow - 35.minutes).toString(),
            problemMetadata = "Customer unavailable",
            createdAt = (previewNow - 50.minutes).toString(),
            updatedAt = (previewNow - 14.minutes).toString(),
        ),
    ) + completedDeliveries

    private fun completedDelivery(
        reference: String,
        seller: String,
        pickupArea: String,
        deliveryArea: String,
        earningsCfa: Int,
        deliveredAt: Instant,
    ) = RiderMission(
        id = "mission-$reference",
        code = "SR-$reference",
        orderId = "order-$reference",
        merchantSubOrderId = "sub-order-$reference",
        courierId = "demo-rider",
        serviceType = MissionServiceType.STANDARD,
        destinationType = MissionDestinationType.CUSTOMER_ADDRESS,
        status = MissionStatus.DELIVERED_TO_CUSTOMER,
        pickupStops = listOf(PickupStop("pickup-$reference", seller, pickupArea, "sub-order-$reference", completed = true)),
        dropoffStop = DropoffStop("dropoff-$reference", MissionDestinationType.CUSTOMER_ADDRESS, deliveryArea, deliveryArea, completed = true),
        routeStops = emptyList(),
        proofRequirements = listOf(ProofRequirement.CUSTOMER_DELIVERY_PROOF),
        pickupName = seller,
        pickupArea = pickupArea,
        dropoffArea = deliveryArea,
        packageCount = 1,
        distanceKm = "3.1 km",
        etaMinutes = 0,
        expectedPayoutCfa = earningsCfa,
        customerDeliveryFeeCfa = earningsCfa,
        shortfallCfa = 0,
        slaLabel = "Completed",
        deliveredAt = deliveredAt.toString(),
        createdAt = (deliveredAt - 35.minutes).toString(),
        updatedAt = deliveredAt.toString(),
    )

    val notifications = listOf(
        RiderNotification(
            id = "rider-notification-1",
            eventId = "event-rider-mission-offered",
            eventType = RiderNotificationEventType.RIDER_MISSION_OFFERED,
            severity = RiderNotificationSeverity.ACTION_REQUIRED,
            title = "New mission",
            body = "Pickup from Akif Burger toward Tokoin.",
            createdAt = "2026-10-12T10:15:00Z",
        ),
        RiderNotification(
            id = "rider-notification-2",
            eventId = "event-route-update",
            eventType = RiderNotificationEventType.RIDER_ARRIVED,
            title = "Route update",
            body = "Customer handoff address has been refreshed.",
            createdAt = "2026-10-12T10:05:00Z",
            readAt = "2026-10-12T10:06:00Z",
        ),
        RiderNotification(
            id = "rider-notification-3",
            eventId = "event-delivery-problem",
            eventType = RiderNotificationEventType.DELIVERY_PROBLEM_REPORTED,
            severity = RiderNotificationSeverity.URGENT,
            title = "Delivery problem",
            body = "A delivery issue needs review before payout is released.",
            createdAt = "2026-10-12T09:55:00Z",
        ),
        RiderNotification(
            id = "rider-notification-4",
            eventId = "event-payout-status",
            eventType = RiderNotificationEventType.PAYOUT_SENT,
            severity = RiderNotificationSeverity.FINANCIAL,
            title = "Payout status",
            body = "Your latest payable missions are ready for review.",
            createdAt = "2026-10-12T09:30:00Z",
        ),
    )

    val routePlan = RiderRoutePlan(
        routeId = "route-1002",
        routeType = "Cooperative route",
        headline = "3 pickups, one customer handoff",
        totalDistanceKm = "6.2 km",
        estimatedDurationMin = 28,
        stops = listOf(
            RouteStop(1, "Pickup lot A", "Assigame", "Seller package ready", completed = true),
            RouteStop(2, "Pickup lot B", "Assigame", "Verify sealed package", completed = false),
            RouteStop(3, "Dropoff", "Be", "Confirm PIN before handoff", completed = false),
        ),
    )

    val payoutHistory = completedDeliveries.map { mission ->
        val earningsCfa = requireNotNull(mission.expectedPayoutCfa)
        PayoutHistoryItem(
            id = "preview-earnings-${mission.code}",
            missionId = mission.id,
            amountCfa = earningsCfa,
            payableAmountCfa = earningsCfa,
            status = PayoutEntryStatus.AVAILABLE,
            payableToRider = true,
            description = "Completed customer delivery.",
            createdAt = requireNotNull(mission.deliveredAt),
            account = "CourierPayable",
            direction = "Credit",
            missionReference = mission.code,
        )
    }

    private val recordedEarningsCfa = payoutHistory.sumOf(PayoutHistoryItem::payableAmountCfa)

    val payoutSummary = PayoutSummary(
        availableCfa = recordedEarningsCfa,
        pendingReviewCfa = 0,
        onHoldCfa = 0,
        status = PayoutStatus.Available,
        historyCount = payoutHistory.size,
        earnedTotalCfa = recordedEarningsCfa,
        settledMissionCount = completedDeliveries.size,
    )
}
