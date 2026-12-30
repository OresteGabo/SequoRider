package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderControlShape
import dev.orestegabo.sequorider.ui.components.RiderOutlineButton
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.core.application.RiderInPersonVisit
import dev.orestegabo.sequorider.core.application.RiderVerificationSite
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderSupportDialog
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.platform.RiderDirectionsTarget
import dev.orestegabo.sequorider.platform.RiderMapPin
import dev.orestegabo.sequorider.platform.rememberRiderRouteExternalActions
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.chrome.riderClipboardIcon
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.navigation.RiderBackHandler
import kotlin.math.floor
import kotlinx.coroutines.launch

@Composable
internal fun RiderInPersonVerificationScreen(
    sites: List<RiderVerificationSite>,
    visit: RiderInPersonVisit?,
    busy: Boolean,
    problem: String?,
    onSelectSite: (String) -> Unit,
    onUseInApp: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val actions = rememberRiderRouteExternalActions()
    val scope = rememberCoroutineScope()
    val verified = visit?.verifiedAt != null
    val currentOfficeAvailable = visit?.siteAvailable == true
    var changingOffice by remember(visit?.reference, visit?.siteAvailable, verified) { mutableStateOf(false) }
    val choosingOffice = !verified && (!currentOfficeAvailable || changingOffice)
    val alternateSites = sites.filterNot { it.id == visit?.site?.id }
    val canChangeOffice = currentOfficeAvailable && !verified && alternateSites.isNotEmpty()
    val eligibleSites = when {
        !choosingOffice -> emptyList()
        currentOfficeAvailable -> alternateSites
        else -> sites
    }
    var selectedOfficeId by remember(visit?.reference, visit?.siteAvailable, changingOffice) { mutableStateOf<String?>(null) }
    val selectedOffice = eligibleSites.firstOrNull { it.id == selectedOfficeId }
    val pin = visit?.site?.takeIf { currentOfficeAvailable && !verified && !changingOffice }?.verificationMapPin()
    var directionsInProgress by remember(pin) { mutableStateOf(false) }
    var directionsFailed by remember(pin) { mutableStateOf(false) }
    var confirmReturnToPhotos by remember(visit?.reference, verified) { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }
    val enabled = !busy && !directionsInProgress
    val showingVisit = visit != null && !changingOffice

    val goBack: () -> Unit = {
        if (!busy) {
            if (changingOffice) changingOffice = false else onBack()
        }
    }
    RiderBackHandler(enabled = !helpOpen && !confirmReturnToPhotos, onBack = goBack)
    Surface(modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize()) {
            OfficeVerificationHeader(onBack = goBack, onHelp = { helpOpen = true }, backEnabled = !busy, changingOffice = changingOffice)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = SequoDesign.ScreenGutter, vertical = if (showingVisit) 12.dp else SequoDesign.SectionGap),
                verticalArrangement = Arrangement.spacedBy(if (showingVisit) 10.dp else 12.dp),
            ) {
                if (busy && (visit != null || eligibleSites.isNotEmpty())) {
                    OfficeVerificationLoading(applicantText("Updating verification…", "Actualisation de la vérification…"))
                }
                if (problem != null) {
                    ApplicantFeedback(problem)
                    if (!verified) TextButton(onClick = onRefresh, enabled = enabled) { Text(appText(RiderText.Retry)) }
                }
                when {
                    verified -> OfficeVerificationStatus(
                        icon = RiderMissionIcons.Check,
                        title = applicantText("In-person verification recorded", "Vérification en agence enregistrée"),
                        message = applicantText(
                            "The Sequo team will review your application. Check the application screen for the decision.",
                            "L’équipe Sequo va examiner votre candidature. Consultez votre dossier pour connaître la décision.",
                        ),
                    )
                    changingOffice -> OfficeVerificationStatus(
                        icon = RiderMissionIcons.Store,
                        title = applicantText("Change office", "Changer d’agence"),
                        message = if (eligibleSites.isEmpty()) applicantText(
                            "No other office is available. You can keep your current office.",
                            "Aucune autre agence n’est disponible. Vous pouvez conserver votre choix actuel.",
                        ) else applicantText(
                            "Your current office stays selected until you confirm another one.",
                            "Votre agence actuelle reste sélectionnée jusqu’à ce que vous en confirmiez une autre.",
                        ),
                    )
                    visit != null && !currentOfficeAvailable -> OfficeVerificationStatus(
                        icon = RiderMissionIcons.AlertCircle,
                        title = applicantText("This office is unavailable", "Cette agence est indisponible"),
                        message = if (eligibleSites.isEmpty()) applicantText(
                            "You can complete verification with photos in the app.",
                            "Vous pouvez poursuivre la vérification avec des photos dans l’application.",
                        ) else applicantText(
                            "Choose an available office or submit your photos in the app.",
                            "Choisissez une agence disponible ou envoyez vos photos dans l’application.",
                        ),
                    )
                    visit == null -> OfficeVerificationStatus(
                        icon = RiderMissionIcons.Store,
                        title = applicantText("Verify at a Sequo office", "Faites vérifier votre dossier dans une agence Sequo"),
                        message = applicantText(
                            "Choose an office to get a reference. Bring the requested originals when you visit.",
                            "Choisissez une agence pour obtenir une référence. Présentez-vous avec les originaux demandés.",
                        ),
                    )
                }
                if (choosingOffice) {
                    when {
                        eligibleSites.isNotEmpty() -> OfficeVerificationPicker(eligibleSites, selectedOffice?.id, enabled) { selectedOfficeId = it }
                        busy -> OfficeVerificationLoading()
                        problem == null && visit == null -> OfficeVerificationStatus(
                            icon = RiderMissionIcons.Pin,
                            title = applicantText("No office available", "Aucune agence disponible"),
                            message = applicantText(
                                "You can complete verification with photos in the app.",
                                "Vous pouvez poursuivre la vérification avec des photos dans l’application.",
                            ),
                        )
                    }
                }
                if (visit != null && !changingOffice) {
                    OfficeVerificationReference(
                        reference = visit.reference,
                        qrRows = visit.qrRows.takeIf { currentOfficeAvailable && !verified }.orEmpty(),
                        showAtOffice = currentOfficeAvailable && !verified,
                        onCopy = { actions.copyLocation(visit.reference) },
                    )
                    if (currentOfficeAvailable || verified) {
                        OfficeVerificationLocation(
                            visit.site,
                            onChangeOffice = if (canChangeOffice) ({ changingOffice = true }) else null,
                            enabled = enabled,
                        )
                    }
                    if (!verified) {
                        OfficeVerificationRequirements(visit.requiredOriginalKinds)
                        if (currentOfficeAvailable && pin == null) {
                            Text(
                                applicantText("Map directions are unavailable for this office.", "L’itinéraire sur la carte est indisponible pour cette agence."),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (directionsFailed) {
                    ApplicantFeedback(applicantText("Couldn’t open the map. Use the office address for directions.", "Impossible d’ouvrir la carte. Utilisez l’adresse de l’agence pour vous y rendre."))
                }
                if (!verified && problem == null && (visit != null || eligibleSites.isEmpty()) && !busy) {
                    TextButton(onClick = onRefresh, enabled = enabled) { Text(appText(RiderText.Refresh)) }
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Surface(color = colors.surface) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    when {
                        verified -> RiderActionButton(onClick = onBack, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                            Text(applicantText("Back to application", "Retour à la candidature"))
                        }
                        choosingOffice && eligibleSites.isNotEmpty() -> RiderActionButton(
                            onClick = { selectedOffice?.let { onSelectSite(it.id) } },
                            modifier = Modifier.fillMaxWidth(), enabled = enabled && selectedOffice != null,
                        ) {
                            Text(if (busy) applicantText("Please wait…", "Veuillez patienter…") else applicantText("Confirm office", "Confirmer l’agence"))
                        }
                        pin != null -> RiderActionButton(
                            onClick = {
                                directionsInProgress = true
                                directionsFailed = false
                                scope.launch {
                                    try {
                                        directionsFailed = !actions.openDirections(RiderDirectionsTarget(query = "", pin = pin))
                                    } finally {
                                        directionsInProgress = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(), enabled = enabled,
                        ) {
                            Icon(RiderMissionIcons.Directions, contentDescription = null, modifier = Modifier.padding(end = 7.dp).size(18.dp))
                            Text(applicantText("Get directions", "Obtenir l’itinéraire"))
                        }
                    }
                    if (changingOffice) {
                        TextButton(onClick = goBack, enabled = enabled) {
                            Text(applicantText("Keep current office", "Conserver l’agence actuelle"))
                        }
                    } else if (!verified) {
                        val photoLabel = applicantText("Use in-app photos", "Envoyer des photos dans l’application")
                        if (pin != null || eligibleSites.isNotEmpty()) {
                            TextButton(onClick = { confirmReturnToPhotos = true }, enabled = enabled) { Text(photoLabel) }
                        } else {
                            RiderOutlineButton(onClick = { confirmReturnToPhotos = true }, modifier = Modifier.fillMaxWidth(), enabled = enabled) {
                                Text(photoLabel)
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmReturnToPhotos) {
        OfficeSwitchToPhotosDialog(
            hasOffice = visit != null,
            onDismiss = { confirmReturnToPhotos = false },
            onConfirm = {
                confirmReturnToPhotos = false
                if (enabled && !verified) onUseInApp()
            },
        )
    }
    if (helpOpen) RiderSupportDialog(onClose = { helpOpen = false })
}

@Composable
private fun OfficeVerificationHeader(onBack: () -> Unit, onHelp: () -> Unit, backEnabled: Boolean, changingOffice: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, enabled = backEnabled) {
                    Icon(riderChevronBackIcon, if (changingOffice) applicantText("Back to current office", "Retour à l’agence actuelle")
                        else applicantText("Back to application", "Retour à la candidature"))
                }
                Text(
                    applicantText("In-person verification", "Vérification en agence"),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = onHelp) {
                    Icon(RiderSettingsIcons.Help, applicantText("Verification help", "Aide à la vérification"))
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
        }
    }
}

@Composable
private fun OfficeVerificationStatus(icon: ImageVector, title: String, message: String) {
    val colors = MaterialTheme.colorScheme
    RiderCard {
        Row(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            OfficeVerificationIcon(icon)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun OfficeVerificationPicker(
    sites: List<RiderVerificationSite>,
    selectedId: String?,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            applicantText("Choose an office", "Choisir une agence"),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        sites.forEach { site ->
            val selected = site.id == selectedId
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RiderControlShape,
                color = if (selected) colors.primaryContainer.copy(alpha = 0.3f) else colors.surface,
                contentColor = colors.onSurface,
                border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant),
            ) {
                Row(
                    Modifier.fillMaxWidth().selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(site.id) })
                        .heightIn(min = SequoDesign.ControlHeight).padding(start = 11.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    RadioButton(selected = selected, onClick = null, enabled = enabled, modifier = Modifier.padding(top = 2.dp))
                    OfficeVerificationSiteText(site, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun OfficeVerificationSiteText(
    site: RiderVerificationSite,
    modifier: Modifier = Modifier,
    onChangeOffice: (() -> Unit)? = null,
    changeEnabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(site.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        site.address.takeIf(String::isNotBlank)?.let { Text(it, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
        site.hours?.takeIf(String::isNotBlank)?.let { hours ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Top) {
                Icon(RiderMissionIcons.Clock, contentDescription = null, modifier = Modifier.padding(top = 1.dp).size(14.dp), tint = colors.onSurfaceVariant)
                Text(hours, modifier = Modifier.weight(1f), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (onChangeOffice != null) {
            TextButton(
                onClick = onChangeOffice,
                enabled = changeEnabled,
                modifier = Modifier.heightIn(min = SequoDesign.ControlHeight),
                contentPadding = PaddingValues(end = 8.dp),
            ) {
                Text(applicantText("Change office", "Changer d’agence"))
            }
        }
    }
}

@Composable
private fun OfficeVerificationLocation(site: RiderVerificationSite, onChangeOffice: (() -> Unit)?, enabled: Boolean) {
    RiderCard {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.Top,
        ) {
            OfficeVerificationIcon(RiderMissionIcons.Pin)
            OfficeVerificationSiteText(site, Modifier.weight(1f), onChangeOffice, enabled)
        }
    }
}

@Composable
private fun OfficeVerificationIcon(icon: ImageVector) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
        Box(Modifier.size(37.dp), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun OfficeVerificationLoading(
    message: String = applicantText("Checking verification offices…", "Recherche des agences de vérification…"),
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun OfficeSwitchToPhotosDialog(hasOffice: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(applicantText("Switch to in-app photos?", "Passer aux photos dans l’application ?")) },
        text = {
            Text(if (hasOffice) applicantText(
                "This clears your office selection. You can take and submit the requested photos in the app.",
                "Ce changement efface le choix de l’agence. Vous pourrez prendre et envoyer les photos demandées dans l’application.",
            ) else applicantText(
                "You can take and submit the requested photos in the app.",
                "Vous pourrez prendre et envoyer les photos demandées dans l’application.",
            ))
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(applicantText("Use photos", "Utiliser les photos")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(appText(RiderText.Dismiss)) } },
    )
}

private fun RiderVerificationSite.verificationMapPin(): RiderMapPin? {
    val lat = latitude ?: return null
    val lon = longitude ?: return null
    if (lat !in -90.0..90.0 || lon !in -180.0..180.0 || (lat == 0.0 && lon == 0.0)) return null
    return RiderMapPin(lat, lon)
}
@Composable
private fun OfficeVerificationReference(reference: String, qrRows: List<String>, showAtOffice: Boolean, onCopy: () -> Unit) {
    if (reference.isBlank()) return
    val colors = MaterialTheme.colorScheme
    var copied by remember(reference) { mutableStateOf(false) }
    RiderCard {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(shape = CircleShape, color = colors.surfaceContainerLow, contentColor = colors.onSurfaceVariant) {
                Row(
                    Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showAtOffice) Icon(RiderMissionIcons.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = colors.primary)
                    Text(
                        if (showAtOffice) applicantText("Visit request saved", "Visite enregistrée")
                        else applicantText("Verification reference", "Référence de vérification"),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Text(
                when {
                    copied -> applicantText("Reference copied", "Référence copiée")
                    showAtOffice -> applicantText("Show this code at the office.", "Présentez ce code à l’arrivée.")
                    else -> applicantText("Keep this code for your records.", "Conservez cette référence.")
                },
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            OfficeVerificationQr(qrRows)
            OfficeReferencePill(reference) {
                onCopy()
                copied = true
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfficeReferencePill(reference: String, onCopy: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val groups = remember(reference) {
        val parts = reference.split('-')
        parts.mapIndexed { index, part -> if (index < parts.lastIndex) "$part-" else part }
    }
    Surface(
        shape = RiderControlShape,
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(Modifier.padding(start = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                modifier = Modifier.weight(1f, fill = false).clearAndSetSemantics { text = AnnotatedString(reference) },
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                groups.forEach { group ->
                    Text(
                        group,
                        softWrap = false,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        letterSpacing = 0.sp,
                        color = colors.primary,
                    )
                }
            }
            IconButton(onClick = onCopy, modifier = Modifier.size(SequoDesign.ControlHeight)) {
                Icon(
                    RiderMissionIcons.Copy,
                    applicantText("Copy verification reference", "Copier la référence de vérification"),
                    modifier = Modifier.size(19.dp),
                    tint = colors.primary,
                )
            }
        }
    }
}

@Composable
private fun OfficeVerificationRequirements(kinds: List<String>) {
    val originals = kinds.distinct().filter { it != "PROFILE_PHOTO" }
    val profileRequired = "PROFILE_PHOTO" in kinds
    if (originals.isEmpty() && !profileRequired) return
    val colors = MaterialTheme.colorScheme
    RiderCard {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(
                if (originals.isNotEmpty()) applicantText("Originals to bring", "Originaux à apporter")
                else applicantText("Profile check", "Vérification du profil"),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (originals.isNotEmpty()) {
                originals.forEach { kind ->
                    val name = when (kind) {
                        "IDENTITY_PHOTO", "DRIVING_LICENCE", "VEHICLE_DOCUMENT" -> verificationPhotoLabel(kind)
                        else -> applicantText("Requested original document", "Document original demandé")
                    }
                    OfficeVerificationRequirement(name)
                }
            }
            if (profileRequired) {
                if (originals.isNotEmpty()) HorizontalDivider(color = colors.outlineVariant)
                OfficeVerificationRequirement(
                    applicantText("Be present for the profile check.", "Présentez-vous pour la vérification du profil."),
                )
            }
        }
    }
}

@Composable
private fun OfficeVerificationRequirement(label: String) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(riderClipboardIcon, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.primary)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun OfficeVerificationQr(rows: List<String>, modifier: Modifier = Modifier) {
    val modules = rows.size
    val valid = remember(rows) {
        modules in 21..177 && (modules - 21) % 4 == 0 && rows.all { row ->
            row.length == modules && row.all { it == '0' || it == '1' }
        } && rows.any { '0' in it } && rows.any { '1' in it }
    }
    if (!valid) return
    val quietZone = 4
    val totalModules = modules + 2 * quietZone
    val codeSize = 120.dp
    if (with(LocalDensity.current) { codeSize.roundToPx() } < totalModules) return
    val label = applicantText("Verification QR code", "Code QR de vérification")
    Canvas(modifier.size(codeSize).semantics { contentDescription = label }) {
        val moduleEdge = floor(minOf(size.width, size.height) / totalModules)
        if (moduleEdge < 1f) return@Canvas
        drawRect(Color.White)
        val left = floor((size.width - totalModules * moduleEdge) / 2) + quietZone * moduleEdge
        val top = floor((size.height - totalModules * moduleEdge) / 2) + quietZone * moduleEdge
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, module ->
                if (module == '1') {
                    drawRect(Color.Black, topLeft = Offset(left + x * moduleEdge, top + y * moduleEdge), size = Size(moduleEdge, moduleEdge))
                }
            }
        }
    }
}
