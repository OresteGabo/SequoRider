package dev.orestegabo.sequorider.core.missions

import dev.orestegabo.sequorider.core.network.riderRequest
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.isInProgress

internal sealed interface RiderOfferAcceptance {
    data class Assigned(val mission: RiderMission) : RiderOfferAcceptance
    data class NotAssigned(val rejection: Throwable?, val offerAvailable: Boolean) : RiderOfferAcceptance
    data object Unconfirmed : RiderOfferAcceptance
}

internal suspend fun RiderMissionRepository.acceptWithReadback(
    missionId: String,
    offerAttempt: Long? = null,
): RiderOfferAcceptance {
    val attempt = riderRequest { acceptMission(missionId, offerAttempt) }
    attempt.getOrNull()?.takeIf { it.confirmsAcceptance(missionId) }?.let {
        return RiderOfferAcceptance.Assigned(it)
    }

    // A write can commit before its response is lost. Verify via the scoped read without replaying it.
    val readback = riderRequest { getMission(missionId, includeRecipientDetails = false) }
    if (readback.isFailure) {
        val statusCode = (readback.exceptionOrNull() as? RiderMissionApiException)?.statusCode
        return if (statusCode in setOf(403, 404)) {
            RiderOfferAcceptance.NotAssigned(attempt.exceptionOrNull(), offerAvailable = false)
        } else RiderOfferAcceptance.Unconfirmed
    }

    val mission = readback.getOrNull()
    return if (mission != null && mission.confirmsAcceptance(missionId)) {
        RiderOfferAcceptance.Assigned(mission)
    } else RiderOfferAcceptance.NotAssigned(
        rejection = attempt.exceptionOrNull(),
        offerAvailable = mission != null && mission.id == missionId && mission.status == MissionStatus.OFFERED_TO_COURIER &&
            (offerAttempt == null || mission.offerAttempt == offerAttempt),
    )
}

// For in-progress work, the authenticated Rider endpoint only returns the current courier's assignment.
internal fun RiderMission.confirmsAcceptance(missionId: String): Boolean =
    id == missionId && !courierId.isNullOrBlank() && when (status) {
        MissionStatus.PROBLEM_REPORTED -> acceptedAt != null || pickupAt != null
        MissionStatus.DEPOSITED_AT_RELAY -> true
        MissionStatus.CANCELLED -> false
        else -> isInProgress()
    }
