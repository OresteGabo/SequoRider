package dev.orestegabo.sequorider.ui.navigation

import androidx.compose.runtime.Composable
import dev.orestegabo.sequorider.model.RiderSection

internal fun riderBackDestination(section: RiderSection, historyOrigin: RiderSection = RiderSection.Home): RiderSection? =
    when (section) {
        RiderSection.Home -> null
        RiderSection.ActiveRoute -> RiderSection.Missions
        RiderSection.History -> historyOrigin
        RiderSection.Missions, RiderSection.Payout, RiderSection.Account -> RiderSection.Home
    }

@Composable
internal expect fun RiderBackHandler(enabled: Boolean, onBack: () -> Unit)
