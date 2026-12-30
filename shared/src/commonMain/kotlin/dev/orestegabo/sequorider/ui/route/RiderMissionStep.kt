package dev.orestegabo.sequorider.ui.route

import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderStopLocation

internal enum class RiderMissionStep(val title: RiderText?) {
    Pickup(RiderText.NextPickup),
    HomeDelivery(RiderText.HomeDelivery),
    RelayDeposit(RiderText.RelayDeposit),
    SequoReceipt(RiderText.RouteSequoHandoff),
    ReadOnly(null),
}

internal fun riderMissionStep(status: MissionStatus?, destination: MissionDestinationType?): RiderMissionStep = when (status) {
    MissionStatus.ACCEPTED_BY_COURIER -> RiderMissionStep.Pickup
    MissionStatus.PICKED_UP_FROM_SELLER -> when (destination) {
        MissionDestinationType.CUSTOMER_ADDRESS -> RiderMissionStep.HomeDelivery
        MissionDestinationType.RELAY_POINT -> RiderMissionStep.RelayDeposit
        MissionDestinationType.SEQUO_CONSOLIDATION -> RiderMissionStep.SequoReceipt
        null -> RiderMissionStep.ReadOnly
    }
    else -> RiderMissionStep.ReadOnly
}

internal fun RiderMission.navigationStop(): RiderStopLocation? {
    if (courierId.isNullOrBlank() || incident?.awaitingOperations == true) return null
    if (riderMissionStep(status, destinationType) == RiderMissionStep.ReadOnly) return null
    return currentStop
}

internal fun RiderMission.currentStepPlace(step: RiderMissionStep): List<String>? {
    val parts = when {
        step == RiderMissionStep.Pickup || (status == MissionStatus.PROBLEM_REPORTED && pickupAt == null) ->
            listOf(pickupName, pickupArea)
        step != RiderMissionStep.ReadOnly || status == MissionStatus.PROBLEM_REPORTED ||
            status == MissionStatus.DEPOSITED_AT_RELAY || status == MissionStatus.HANDED_TO_SEQUO ->
            listOf(dropoffStop.title.takeUnless { it == destinationType.name }.orEmpty(), dropoffStop.area.ifBlank { dropoffArea })
        else -> return null
    }
    return parts.map(String::trim).filter(String::isNotBlank).distinct()
}
