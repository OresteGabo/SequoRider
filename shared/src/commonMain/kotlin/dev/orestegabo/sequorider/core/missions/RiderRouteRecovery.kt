package dev.orestegabo.sequorider.core.missions

import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.isInProgress

internal fun List<RiderMission>.routeSummaryFor(selectedId: String?): RiderMission? =
    if (selectedId != null) {
        firstOrNull { it.id == selectedId && it.hasRecordedAssignment() }
    } else {
        singleOrNull { it.hasRecordedAssignment() && it.isInProgress() }
    }

internal fun RiderMission.matchesRouteScope(summary: RiderMission): Boolean =
    id == summary.id && courierId == summary.courierId && hasRecordedAssignment()

private fun RiderMission.hasRecordedAssignment(): Boolean =
    !courierId.isNullOrBlank() && status != MissionStatus.CREATED && status != MissionStatus.OFFERED_TO_COURIER
