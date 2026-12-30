package dev.orestegabo.sequorider.ui.zones

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderPanelShape
import dev.orestegabo.sequorider.ui.components.RiderOutlineButton
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.RiderDeliveryZone
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons

@Composable
internal fun RiderDeliveryZonesScreen(
    zones: List<RiderDeliveryZone>?,
    disabledZoneIds: Set<String>,
    canEdit: Boolean,
    canSave: Boolean,
    loading: Boolean,
    saving: Boolean,
    feedback: String?,
    feedbackIsError: Boolean,
    onToggle: (zoneId: String, enabled: Boolean) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onHelp: () -> Unit,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize()) {
            ZonesHeader(onBack = onBack, onHelp = onHelp, saving = saving)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (loading) {
                    Row(
                        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(19.dp), strokeWidth = 2.dp)
                        Text(zoneText("Loading delivery zones…", "Chargement des zones de livraison…"))
                    }
                }
                if (!zones.isNullOrEmpty()) {
                    ZoneList(zones, disabledZoneIds, canEdit, onToggle)
                    ZoneExplanation()
                } else {
                    if (feedback != null) ZoneFeedbackText(feedback, feedbackIsError)
                    if (onRetry != null) {
                        RiderOutlineButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                            Text(appText(RiderText.Retry))
                        }
                    }
                    if (zones != null && feedback == null && !loading) {
                        Text(
                            zoneText("There are no pickup zones to configure yet.", "Il n’y a pas encore de zones de retrait à configurer."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
            if (!zones.isNullOrEmpty()) {
                HorizontalDivider(color = colors.outlineVariant)
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (feedback != null) ZoneFeedbackText(feedback, feedbackIsError)
                    if (onRetry != null) {
                        RiderOutlineButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                            Text(appText(RiderText.Retry))
                        }
                    } else {
                        RiderActionButton(onClick = onSave, enabled = canSave, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (saving) zoneText("Saving…", "Enregistrement…")
                                else zoneText("Save preferences", "Enregistrer les préférences"),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoneFeedbackText(message: String, isError: Boolean) {
    val colors = MaterialTheme.colorScheme
    Text(
        message,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) colors.error else colors.onSurface,
    )
}

@Composable
private fun ZonesHeader(onBack: () -> Unit, onHelp: () -> Unit, saving: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, enabled = !saving) {
                    Icon(riderChevronBackIcon, zoneText("Back", "Retour"))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        appText(RiderText.HomeZones),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        zoneText("Preferences for new delivery offers", "Préférences pour les nouvelles offres"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                IconButton(onClick = onHelp, enabled = !saving) {
                    Icon(RiderSettingsIcons.Help, zoneText("How delivery zones work", "Comment fonctionnent les zones de livraison"))
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
        }
    }
}

@Composable
private fun ZoneList(
    zones: List<RiderDeliveryZone>,
    disabledZoneIds: Set<String>,
    canEdit: Boolean,
    onToggle: (String, Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            zoneText("Pickup zones", "Zones de retrait"),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            zoneText(
                "Choose where you want to pick up orders in Lomé.",
                "Choisissez les zones de Lomé où vous souhaitez retirer des commandes.",
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 5.dp),
        )
        RiderCard {
            Column {
                zones.forEachIndexed { index, zone ->
                    if (index != 0) HorizontalDivider(color = colors.outlineVariant)
                    ZoneRow(zone, zone.id !in disabledZoneIds, canEdit, onToggle)
                }
            }
        }
    }
}

@Composable
private fun ZoneRow(
    zone: RiderDeliveryZone,
    enabled: Boolean,
    canEdit: Boolean,
    onToggle: (String, Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .toggleable(value = enabled, enabled = canEdit, role = Role.Switch) { onToggle(zone.id, it) }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = if (enabled) colors.primaryContainer else colors.surfaceContainerHigh,
            contentColor = if (enabled) colors.onPrimaryContainer else colors.onSurfaceVariant,
        ) {
            Box(Modifier.size(35.dp), contentAlignment = Alignment.Center) {
                Icon(RiderMissionIcons.Pin, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(zone.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (zone.neighborhoods.isNotEmpty()) {
                Text(zone.neighborhoods.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        Switch(checked = enabled, onCheckedChange = null, enabled = canEdit)
    }
}

@Composable
private fun ZoneExplanation() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RiderPanelShape,
        color = colors.primaryContainer.copy(alpha = 0.30f),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.16f)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(RiderMissionIcons.AlertCircle, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.primary)
            Text(
                zoneText(
                    "Your choices apply to pickup locations. An offer can still appear if its pickup zone is unknown.",
                    "Vos choix s’appliquent aux lieux de retrait. Vous pouvez encore recevoir une offre si sa zone de retrait est inconnue.",
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
internal fun zoneText(english: String, french: String): String =
    if (LocalAppLanguage.current == AppLanguage.French) french else english
