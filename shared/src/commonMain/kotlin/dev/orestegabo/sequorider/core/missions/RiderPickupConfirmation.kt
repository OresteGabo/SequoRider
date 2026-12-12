package dev.orestegabo.sequorider.core.missions

import dev.orestegabo.sequorider.core.network.RiderActionNeedsRetryException
import dev.orestegabo.sequorider.core.network.riderAccessDenied
import dev.orestegabo.sequorider.core.network.riderRequest
import dev.orestegabo.sequorider.model.RiderMission

internal fun RiderMission.isMerchantPickup(): Boolean =
    merchantSubOrderId != null && (pickupSource == null || pickupSource == "MERCHANT")

internal fun RiderMission.expectedMerchantPickupCount(): Int? =
    packageCount.takeIf { isMerchantPickup() && it > 0 }

internal suspend fun RiderMissionRepository.completePickupWithReadback(
    mission: RiderMission,
    note: String,
    receivedPackageCount: Int?,
): RiderMission {
    val assignmentTime = mission.acceptedAt ?: mission.assignedAt
    val retryRevision = assignmentTime ?: mission.updatedAt ?: mission.status.name
    val submitted = riderRequest {
        markPickedUp(
            mission.id, note.trim(), "${mission.id}-pickup-$retryRevision", receivedPackageCount,
            expectedAssignmentAt = assignmentTime,
        )
    }
    submitted.getOrNull()?.takeIf { it.confirmsPickupFor(mission) }?.let { return it }

    // A lost response can follow a committed pickup. Read the stored custody before letting the rider try again.
    val confirmed = riderRequest { getMission(mission.id, includeRecipientDetails = false) }.getOrNull()
    if (confirmed != null && confirmed.confirmsPickupFor(mission)) return confirmed
    val failure = submitted.exceptionOrNull()
    val rejectionCode = (failure as? RiderMissionApiException)?.statusCode
    val rejected = rejectionCode != null && rejectionCode in 400..499 && rejectionCode != 408
    if (failure != null && (rejected || riderAccessDenied(failure) || failure is RiderActionNeedsRetryException)) {
        throw failure
    }
    throw RiderPickupUnconfirmedException(failure)
}

internal class RiderPickupUnconfirmedException(cause: Throwable?) : Exception("Pickup was not confirmed.", cause)

private fun RiderMission.confirmsPickupFor(assignment: RiderMission): Boolean {
    val assignmentTime = assignment.acceptedAt ?: assignment.assignedAt
    return id == assignment.id && !courierId.isNullOrBlank() && courierId == assignment.courierId && pickupAt != null &&
        (assignmentTime == null || assignmentTime == (acceptedAt ?: assignedAt))
}
