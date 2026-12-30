package dev.orestegabo.sequorider.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.orestegabo.sequo.design.SequoActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.feature.settings.missionPlaceText
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.platform.formatRiderHistoryTime
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.missions.missionAccent
import kotlin.time.Clock

internal data class RiderHomeMetrics(
    val earningsCfa: Long? = null,
    val completedMissions: Int? = null,
)

internal data class RiderHomeActivity(val mission: RiderMission, val recordedPayCfa: Long? = null)

internal enum class RiderHomeStatus { Loading, Searching, OfferAvailable, OnRoute, Paused, Unavailable, Offline, LoadFailed, AccessDenied }

@Composable
internal fun RiderHomeScreen(
    metrics: RiderHomeMetrics,
    status: RiderHomeStatus,
    zone: String?,
    nextMission: RiderMission?,
    latestActivity: RiderHomeActivity?,
    latestActivityKnown: Boolean,
    onOpenNext: (RiderMission) -> Unit,
    onHistory: () -> Unit,
    onPayout: () -> Unit,
    onZones: () -> Unit,
    onSupport: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    availabilityFeedback: String? = null,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = SequoDesign.ScreenGutter, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp),
    ) {
        item(key = "today") { HomeToday(metrics) }
        item(key = "availability") { HomeAvailability(status, zone, nextMission, availabilityFeedback, onOpenNext, onRefresh) }
        item(key = "shortcuts") { HomeShortcuts(onHistory, onPayout, onZones, onSupport) }
        item(key = "activity") { HomeLatestActivity(latestActivity, latestActivityKnown, onHistory) }
    }
}

@Composable
private fun HomeToday(metrics: RiderHomeMetrics) {
    val colors = MaterialTheme.colorScheme
    val tiles = listOf(
        HomeMetricTile(metrics.earningsCfa?.homeCfa(), homeText("Recorded earnings", "Gains enregistrés")),
        HomeMetricTile(metrics.completedMissions?.toString(), homeText("Deliveries", "Livraisons")),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            homeText("TODAY", "AUJOURD’HUI"),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.7.sp),
            color = colors.onSurfaceVariant,
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth < 230.dp * LocalDensity.current.fontScale) 1 else tiles.size
            HomeTileGrid(tiles, columns) { tile, tileModifier ->
                Surface(
                    modifier = tileModifier,
                    shape = HomeTileShape,
                    color = colors.surface,
                    border = HomeBorder(),
                ) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp).semantics(mergeDescendants = true) {},
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            tile.value ?: "—",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (tile == tiles.first() && tile.value != null) missionAccent() else colors.onSurface,
                            modifier = if (tile.value == null) {
                                val unavailable = homeText("Unavailable", "Indisponible")
                                Modifier.semantics { contentDescription = unavailable }
                            } else Modifier,
                        )
                        Text(tile.label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeAvailability(
    status: RiderHomeStatus,
    zone: String?,
    nextMission: RiderMission?,
    availabilityFeedback: String?,
    onOpenNext: (RiderMission) -> Unit,
    onRefresh: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val copy = status.copy()
    val accent = missionAccent()
    val active = status == RiderHomeStatus.Searching || status == RiderHomeStatus.OfferAvailable || status == RiderHomeStatus.OnRoute
    val next = nextMission.takeIf { status == RiderHomeStatus.OfferAvailable || status == RiderHomeStatus.OnRoute }
    Surface(
        shape = SequoDesign.CardShape,
        color = colors.surface,
        border = HomeBorder(),
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                HomeStatusBadge(copy.label, active, RiderMissionIcons.Bolt, Modifier.weight(1f, fill = false))
                copy.badge?.let { HomeStatusBadge(it, active, modifier = Modifier.padding(start = 6.dp)) }
            }
            HomeRadar(active, if (next != null && status == RiderHomeStatus.OfferAvailable) {
                RiderSection.Missions.navigationIcon()
            } else RiderSection.ActiveRoute.navigationIcon())
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(copy.title, Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(copy.detail, modifier = Modifier.widthIn(max = 330.dp), style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                if (!availabilityFeedback.isNullOrBlank()) {
                    Text(availabilityFeedback, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            if (next != null) {
                val route = next.homeRoute()
                SequoActionButton(
                    onClick = { onOpenNext(next) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = SequoDesign.ControlHeight),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (status == RiderHomeStatus.OnRoute) homeText("Open active route", "Ouvrir l’itinéraire")
                                else appText(RiderText.ViewOffer),
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                            Icon(RiderMissionIcons.Forward, null, Modifier.size(16.dp))
                        }
                        if (route.isNotEmpty()) Text(route, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                    }
                }
            } else if (status in setOf(RiderHomeStatus.Offline, RiderHomeStatus.Unavailable,
                    RiderHomeStatus.LoadFailed, RiderHomeStatus.AccessDenied)
            ) {
                TextButton(onClick = onRefresh) { Text(appText(RiderText.Refresh)) }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = HomeTileShape,
                color = colors.surfaceContainerLow,
            ) {
                val zoneValue = zone?.trim()?.takeIf(String::isNotBlank)?.let { missionPlaceText(it) }
                val zoneLabel = if (zoneValue != null) homeText("Zone: $zoneValue", "Zone : $zoneValue")
                else homeText("Zone information unavailable", "Informations de zone indisponibles")
                BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp)) {
                    val contentColor = if (active) accent else colors.onSurfaceVariant
                    if (maxWidth >= 280.dp * LocalDensity.current.fontScale) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            HomeLabelWithIcon(zoneLabel, RiderMissionIcons.Pin, contentColor, Modifier.weight(1f))
                            copy.radar?.let { HomeLabelWithIcon(it, RiderMissionIcons.Bolt, contentColor) }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HomeLabelWithIcon(zoneLabel, RiderMissionIcons.Pin, contentColor)
                            copy.radar?.let { HomeLabelWithIcon(it, RiderMissionIcons.Bolt, contentColor) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeStatusBadge(text: String, active: Boolean, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val contentColor = if (active) missionAccent() else colors.onSurfaceVariant
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = if (active) colors.primaryContainer.copy(alpha = 0.46f) else colors.surfaceContainerLow,
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically) {
            icon?.let { Icon(it, contentDescription = null, Modifier.size(13.dp), tint = contentColor) }
            Text(text, style = MaterialTheme.typography.labelMedium, color = contentColor, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HomeRadar(active: Boolean, icon: ImageVector) {
    val colors = MaterialTheme.colorScheme
    val accent = if (active) missionAccent() else colors.onSurfaceVariant
    Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(86.dp)) {
            val radius = size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.26f), accent.copy(alpha = 0.04f), Color.Transparent)),
                radius = radius,
            )
            listOf(0.54f, 0.76f, 0.98f).forEachIndexed { index, scale ->
                drawCircle(accent.copy(alpha = 0.33f - index * 0.09f), radius = radius * scale, style = Stroke(1.dp.toPx()))
            }
        }
        Surface(Modifier.size(31.dp), shape = CircleShape, shadowElevation = 2.dp, color = colors.surface) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = accent)
            }
        }
    }
}

@Composable
private fun HomeShortcuts(onHistory: () -> Unit, onPayout: () -> Unit, onZones: () -> Unit, onSupport: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shortcuts = listOf(
        HomeShortcut(homeText("History", "Historique"), homeText("Missions", "Courses"), RiderSection.History.navigationIcon(), onHistory),
        HomeShortcut(homeText("Payments", "Paiements"), homeText("Balance", "Solde"), RiderSection.Payout.navigationIcon(), onPayout),
        HomeShortcut(homeText("Zones", "Zones"), homeText("Service area", "Secteur"), RiderMissionIcons.Map, onZones),
        HomeShortcut(homeText("Support", "Aide"), homeText("Get help", "Assistance"), RiderSettingsIcons.Support, onSupport),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeHeading(homeText("Quick actions", "Actions rapides"))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 317.dp * LocalDensity.current.fontScale) 4 else 2
            HomeTileGrid(shortcuts, columns) { shortcut, tileModifier ->
                Surface(onClick = shortcut.onClick, modifier = tileModifier, shape = HomeTileShape, color = colors.surface, border = HomeBorder()) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = 70.dp).padding(horizontal = 3.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                    ) {
                        Icon(shortcut.icon, contentDescription = null, Modifier.size(22.dp))
                        Text(shortcut.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        Text(shortcut.detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLatestActivity(activity: RiderHomeActivity?, known: Boolean, onHistory: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeHeading(homeText("Latest activity", "Dernière activité"))
        if (activity == null) {
            Surface(Modifier.fillMaxWidth(), shape = HomeTileShape, color = colors.surface, border = HomeBorder()) {
                HomeLabelWithIcon(
                    if (known) homeText("No completed missions yet", "Aucune course terminée")
                    else homeText("Recent activity unavailable", "Activité récente indisponible"),
                    RiderSection.History.navigationIcon(), colors.onSurfaceVariant, Modifier.padding(12.dp),
                )
            }
            return@Column
        }
        val mission = activity.mission
        val missionReference = mission.displayReference.trim().takeIf(String::isNotBlank)
        val description = if (missionReference == null) homeText("Mission completed", "Course terminée")
        else homeText("Mission $missionReference completed", "Course $missionReference terminée")
        val time = mission.homeCompletionTime(language)
        val route = listOfNotNull(mission.homeRoute().takeIf(String::isNotEmpty), time).joinToString(" · ")
        val money = activity.recordedPayCfa?.takeIf { it != 0L }?.let { amount ->
            (if (amount > 0) "+" else "") + amount.homeCfa()
        }
        Surface(onClick = onHistory, modifier = Modifier.fillMaxWidth(), shape = HomeTileShape, color = colors.surface, border = HomeBorder()) {
            Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(26.dp), shape = CircleShape, color = colors.primaryContainer, contentColor = missionAccent()) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(RiderMissionIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(description, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (route.isNotEmpty()) Text(route, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                money?.let {
                    val moneyColor = if (it.startsWith("+")) missionAccent() else colors.onSurfaceVariant
                    Text(it, modifier = Modifier.widthIn(max = 94.dp), color = moneyColor, style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                }
            }
        }
    }
}

@Composable
private fun HomeHeading(title: String) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun HomeLabelWithIcon(text: String, icon: ImageVector, tint: Color, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, Modifier.size(16.dp), tint = tint)
        Text(text, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

@Composable
private fun <T> HomeTileGrid(items: List<T>, columns: Int, tile: @Composable (T, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

private val HomeTileShape = RoundedCornerShape(10.dp)

@Composable
private fun HomeBorder() = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f))

private data class HomeMetricTile(val value: String?, val label: String)

private data class HomeShortcut(val title: String, val detail: String, val icon: ImageVector, val onClick: () -> Unit)

private data class HomeAvailabilityCopy(val label: String, val badge: String?, val title: String, val detail: String, val radar: String? = null)

@Composable
private fun RiderHomeStatus.copy(): HomeAvailabilityCopy = when (this) {
    RiderHomeStatus.Loading -> HomeAvailabilityCopy(homeText("Checking…", "Vérification…"), null,
        homeText("Checking availability", "Vérification de la disponibilité"), homeText("Loading the status of your missions.", "Chargement de l’état de vos courses."))
    RiderHomeStatus.Searching -> HomeAvailabilityCopy(homeText("Looking for offers…", "Recherche en cours…"), homeText("Available", "Disponible"),
        homeText("Waiting for missions", "En attente de courses"), homeText("Stay online to receive new mission offers.", "Restez en ligne pour recevoir de nouvelles offres."),
        homeText("Checking for offers", "Offres actualisées"))
    RiderHomeStatus.OfferAvailable -> HomeAvailabilityCopy(homeText("Offer received", "Offre reçue"), homeText("Available", "Disponible"),
        homeText("A mission is available", "Une course est disponible"), homeText("Review the offer before you decide.", "Consultez l’offre avant de décider."))
    RiderHomeStatus.OnRoute -> HomeAvailabilityCopy(homeText("Assigned mission", "Course attribuée"), homeText("In progress", "En cours"),
        homeText("Continue your mission", "Reprenez votre course"), homeText("Open your route to see what’s next.", "Ouvrez votre itinéraire pour voir la prochaine étape."))
    RiderHomeStatus.Paused -> HomeAvailabilityCopy(homeText("On pause", "En pause"), null,
        homeText("Offer search paused", "Recherche en pause"), homeText("You’re currently unavailable for new missions.", "Vous êtes actuellement indisponible pour de nouvelles courses."))
    RiderHomeStatus.Unavailable -> HomeAvailabilityCopy(homeText("Unavailable", "Indisponible"), null,
        homeText("No offers available", "Aucune offre disponible"), homeText("Check your rider availability or contact support.", "Vérifiez votre disponibilité ou contactez l’assistance."))
    RiderHomeStatus.LoadFailed -> HomeAvailabilityCopy(homeText("Unavailable", "Indisponible"), null,
        homeText("Could not check for missions", "Impossible de consulter les courses"),
        homeText("Refresh to try again.", "Actualisez pour réessayer."))
    RiderHomeStatus.AccessDenied -> HomeAvailabilityCopy(homeText("Access denied", "Accès refusé"), null,
        homeText("Mission access unavailable", "Accès aux courses indisponible"), appText(RiderText.MissionReadDenied))
    RiderHomeStatus.Offline -> HomeAvailabilityCopy(homeText("Offline", "Hors ligne"), null,
        homeText("You’re offline", "Vous êtes hors ligne"), homeText("Reconnect to check for new missions.", "Reconnectez-vous pour consulter les nouvelles courses."))
}

@Composable
private fun homeText(english: String, french: String): String = if (LocalAppLanguage.current == AppLanguage.French) french else english

@Composable
private fun RiderMission.homeRoute(): String = listOf(
    pickupName.ifBlank { pickupArea }, dropoffArea,
).map { missionPlaceText(it) }.filter(String::isNotBlank).distinct().joinToString(" → ")

@Composable
private fun RiderMission.homeCompletionTime(language: AppLanguage): String? {
    val time = homeCompletedAt() ?: return null
    val minutes = (Clock.System.now() - time).inWholeMinutes
    return when (minutes) {
        0L -> homeText("Just now", "À l’instant")
        in 1L..59L -> homeText("$minutes min ago", "Il y a $minutes min")
        else -> formatRiderHistoryTime(time, language)
    }
}

private fun Long.homeCfa(): String {
    val rawValue = toString()
    val magnitude = rawValue.removePrefix("-").reversed().chunked(3).joinToString(" ").reversed()
    return if (this < 0) "-$magnitude CFA" else "$magnitude CFA"
}
