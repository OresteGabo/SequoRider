package dev.orestegabo.sequorider.model

import kotlinx.serialization.Serializable

enum class RiderProblemReason(val legacyLabel: String) {
    PACKAGE_MISSING("Package missing"),
    PACKAGE_DAMAGED("Package damaged"),
    PICKUP_UNAVAILABLE("Pickup unavailable"),
    RECIPIENT_UNREACHABLE("Recipient unreachable"),
    ADDRESS_UNCLEAR("Address unclear"),
    RELAY_UNAVAILABLE("Relay full or unavailable"),
    SEQUO_UNAVAILABLE("SEQUO receiving point unavailable"),
    OTHER("Other field problem"),
    FLAT_TIRE("Flat tire"),
    COLLISION("Collision"),
    MECHANICAL_BREAKDOWN("Mechanical breakdown"),
    POLICE_STOP("Police stop"),
    ROAD_BLOCKED_WEATHER("Road blocked by weather"),
    PACKAGE_LOST("Package lost"),
}

data class RiderProblemDraft(
    val reason: RiderProblemReason,
    val note: String?,
    val photo: RiderIncidentPhoto? = null,
    val location: RiderProblemLocation? = null,
    val requestParcelTransfer: Boolean = false,
)

@Serializable
data class RiderProblemLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double? = null,
)

class RiderIncidentPhoto internal constructor(internal val jpeg: ByteArray)

data class RiderProblemReport(
    val draft: RiderProblemDraft,
    val idempotencyKey: String,
    val expectedUpdatedAt: String?,
)

enum class RiderParcelHolder { MERCHANT, RIDER, SEQUO, RELAY, UNKNOWN }

enum class RiderIncidentAction {
    WAIT_FOR_OPERATIONS,
    KEEP_PARCEL_AND_CONTACT_OPERATIONS,
    CONTACT_OPERATIONS,
}

data class RiderIncident(
    val holder: RiderParcelHolder,
    val nextAction: RiderIncidentAction,
    val awaitingOperations: Boolean,
    val reason: RiderProblemReason? = null,
    val note: String? = null,
    val photoAttached: Boolean = false,
    val location: RiderProblemLocation? = null,
    val requestParcelTransfer: Boolean = false,
)

data class RiderProblemReceipt(
    val assignmentReleased: Boolean,
    val incident: RiderIncident?,
    val photoAttached: Boolean = incident?.photoAttached == true,
    val requestParcelTransfer: Boolean = incident?.requestParcelTransfer == true,
)

data class RiderReleasedAssignment(val reference: String, val incident: RiderIncident?)
