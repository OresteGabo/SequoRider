package dev.orestegabo.sequorider.core.missions

import dev.orestegabo.sequorider.core.network.RiderActionNeedsRetryException
import dev.orestegabo.sequorider.core.network.riderAccessDenied
import dev.orestegabo.sequorider.core.network.riderRequest
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.RiderMission

internal suspend fun RiderMissionRepository.completeCustomerDeliveryWithReadback(
    mission: RiderMission,
    deliveryPin: String?,
    note: String?,
    idempotencyKey: String = "${mission.id}-deliver",
): RiderMission = confirmCustodyWrite(mission.id, { it.confirmsDeliveryFor(mission) }, ::RiderDeliveryUnconfirmedException) {
    markDelivered(mission.id, note, deliveryPin, idempotencyKey)
}

internal suspend fun RiderMissionRepository.completeRelayDepositWithReadback(
    mission: RiderMission,
    slotCode: String,
    proof: String,
): RiderMission = confirmCustodyWrite(mission.id, { it.confirmsRelayDepositFor(mission) }, ::RiderRelayDepositUnconfirmedException) {
    depositAtRelay(mission.id, proof.trim(), "${mission.id}-relay-deposit", mission.relayPointId, slotCode.trim())
}

private suspend fun RiderMissionRepository.confirmCustodyWrite(
    missionId: String,
    confirms: (RiderMission) -> Boolean,
    unconfirmed: (Throwable?) -> Exception,
    write: suspend () -> RiderMission,
): RiderMission {
    val submitted = riderRequest { write() }
    submitted.getOrNull()?.takeIf(confirms)?.let { return it }

    // A write can commit before the reply arrives. Read scoped custody before submitting proof again.
    val confirmed = riderRequest { getMission(missionId, includeRecipientDetails = false) }.getOrNull()
    if (confirmed != null && confirms(confirmed)) return confirmed

    val failure = submitted.exceptionOrNull()
    val statusCode = (failure as? RiderMissionApiException)?.statusCode
    val rejected = statusCode != null && statusCode in 400..499 && statusCode != 408
    if (failure != null && (rejected || riderAccessDenied(failure) || failure is RiderActionNeedsRetryException)) {
        throw failure
    }
    throw unconfirmed(failure)
}

internal class RiderDeliveryUnconfirmedException(cause: Throwable?) : Exception("Delivery was not confirmed.", cause)
internal class RiderRelayDepositUnconfirmedException(cause: Throwable?) : Exception("Relay deposit was not confirmed.", cause)

private fun RiderMission.confirmsDeliveryFor(mission: RiderMission): Boolean =
    id == mission.id && !courierId.isNullOrBlank() && courierId == mission.courierId &&
        status == MissionStatus.DELIVERED_TO_CUSTOMER && !deliveredAt.isNullOrBlank() &&
        (mission.pickupAt == null || pickupAt == mission.pickupAt)

private fun RiderMission.confirmsRelayDepositFor(mission: RiderMission): Boolean =
    id == mission.id && !courierId.isNullOrBlank() && courierId == mission.courierId &&
        destinationType == MissionDestinationType.RELAY_POINT && !relayPointId.isNullOrBlank() && relayPointId == mission.relayPointId &&
        status in setOf(MissionStatus.DEPOSITED_AT_RELAY, MissionStatus.RELEASED_BY_RELAY) && !relayDepositedAt.isNullOrBlank() &&
        (mission.pickupAt == null || pickupAt == mission.pickupAt)
