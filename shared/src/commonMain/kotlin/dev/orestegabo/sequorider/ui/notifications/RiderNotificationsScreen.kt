package dev.orestegabo.sequorider.ui.notifications

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.core.notifications.inboxMayHaveUnreadNotifications
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.RiderNotification
import dev.orestegabo.sequorider.model.RiderNotificationEventType
import dev.orestegabo.sequorider.model.RiderNotificationSeverity
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
import dev.orestegabo.sequorider.ui.chrome.RiderUnderlinedTabs
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.components.RiderEmptyState
import dev.orestegabo.sequorider.ui.history.historyDateLabel
import dev.orestegabo.sequorider.ui.history.lomeDay
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

@Composable
internal fun RiderNotificationsScreen(
    notifications: List<RiderNotification>,
    includeArchived: Boolean,
    isLoading: Boolean,
    isOffline: Boolean,
    isDisconnected: Boolean,
    accessDenied: Boolean,
    actionInProgress: Boolean,
    actionFailed: Boolean,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onRefresh: () -> Unit,
    onToggleArchived: (Boolean) -> Unit,
    onMarkRead: (RiderNotification) -> Unit,
    onArchive: (RiderNotification) -> Unit,
    onUnarchive: (RiderNotification) -> Unit,
    onOpenMission: (RiderNotification) -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by remember { mutableStateOf(NotificationTab.All) }
    val colors = MaterialTheme.colorScheme
    val actionsEnabled = !isLoading && !isOffline && !accessDenied && !actionInProgress
    val canRefresh = !isLoading && !actionInProgress && !isDisconnected
    val rows = remember(notifications, tab, includeArchived, accessDenied) {
        if (accessDenied) emptyMap() else notifications.asSequence()
            .filter { includeArchived || !it.archived }
            .distinctBy { it.id }
            .map { NotificationListRow(it, it.inboxCategory(), parseRiderHistoryInstant(it.createdAt)) }
            .filter { tab == NotificationTab.All || it.category == tab }
            .sortedByDescending { it.createdAt }
            .groupBy { it.createdAt?.lomeDay() }
    }
    val feedback = when {
        accessDenied -> appText(RiderText.NotificationAccessDenied)
        isDisconnected -> notificationText(
            "You’re offline. Reconnect to refresh notifications.",
            "Vous êtes hors ligne. Reconnectez-vous pour actualiser les notifications.",
        )
        isOffline && notifications.isNotEmpty() -> notificationText(
            "Couldn’t refresh the inbox. Showing the last loaded notifications.",
            "Impossible d’actualiser la boîte. Les dernières notifications chargées sont affichées.",
        )
        isOffline -> notificationText("Couldn’t load notifications.", "Impossible de charger les notifications.")
        isLoading -> notificationText("Loading notifications…", "Chargement des notifications…")
        actionFailed -> notificationText(
            "The last action couldn’t be confirmed. Refresh the inbox to check its status.",
            "La dernière action n’a pas pu être confirmée. Actualisez la boîte pour vérifier son état.",
        )
        else -> null
    }
    val now = Clock.System.now()
    Surface(modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize()) {
            NotificationsHeader(
                includeArchived = includeArchived,
                markAllEnabled = actionsEnabled && notifications.inboxMayHaveUnreadNotifications(),
                archiveToggleEnabled = actionsEnabled,
                refreshEnabled = canRefresh,
                onBack = onBack,
                onMarkAllRead = onMarkAllRead,
                onToggleArchived = onToggleArchived,
                onRefresh = onRefresh,
            )
            RiderUnderlinedTabs(
                labels = NotificationTab.entries.map { it.label() },
                selectedIndex = tab.ordinal,
                onTabSelected = { tab = NotificationTab.entries[it] },
            )
            LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 14.dp)) {
                if (feedback != null) {
                    item {
                        NotificationsFeedback(
                            message = feedback,
                            loading = isLoading && !accessDenied && !isOffline,
                            onRetry = onRefresh.takeIf { canRefresh },
                        )
                    }
                }
                if (rows.isEmpty() && feedback == null) {
                    item {
                        RiderEmptyState(
                            RiderSettingsIcons.Bell,
                            title = tab.emptyLabel(),
                            modifier = Modifier.padding(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                        )
                    }
                }
                rows.forEach { (day, rowsOnDay) ->
                    item(key = "notification-day-${day.orEmpty()}") { NotificationDateHeading(day, now) }
                    items(rowsOnDay, key = { "notification-${it.notification.id}" }) { row ->
                        NotificationInboxRow(row, actionsEnabled, onMarkRead, onArchive, onUnarchive, onOpenMission)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationsHeader(
    includeArchived: Boolean,
    markAllEnabled: Boolean,
    archiveToggleEnabled: Boolean,
    refreshEnabled: Boolean,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onToggleArchived: (Boolean) -> Unit,
    onRefresh: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(riderChevronBackIcon, notificationText("Back", "Retour"))
            }
            Text(
                appText(RiderText.Notifications),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            TextButton(onClick = onMarkAllRead, enabled = markAllEnabled, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text(notificationText("Mark all read", "Tout lire"), style = MaterialTheme.typography.labelLarge)
            }
            Box {
                NotificationOverflowButton(notificationText("Inbox options", "Options de la boîte"), onClick = { menuOpen = true })
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(appText(RiderText.Refresh)) },
                        enabled = refreshEnabled,
                        leadingIcon = { Icon(RiderSettingsIcons.Refresh, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onRefresh()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(if (includeArchived) notificationText("Hide archived", "Masquer les archives")
                                else notificationText("Show archived", "Afficher les archives"))
                        },
                        enabled = archiveToggleEnabled,
                        leadingIcon = { Icon(RiderSettingsIcons.Inbox, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onToggleArchived(!includeArchived)
                        },
                    )
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
}

@Composable
private fun NotificationDateHeading(day: String?, now: Instant) {
    val label = when (day) {
        now.lomeDay() -> notificationText("Today", "Aujourd’hui")
        (now - 1.days).lomeDay() -> notificationText("Yesterday", "Hier")
        null -> notificationText("Date unavailable", "Date indisponible")
        else -> historyDateLabel(day)
    }
    val colors = MaterialTheme.colorScheme
    Text(
        label,
        Modifier.fillMaxWidth().background(colors.surfaceContainerLow)
            .padding(horizontal = SequoDesign.ScreenGutter, vertical = 9.dp).semantics { heading() },
        color = colors.onSurfaceVariant,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun NotificationInboxRow(
    row: NotificationListRow,
    actionsEnabled: Boolean,
    onMarkRead: (RiderNotification) -> Unit,
    onArchive: (RiderNotification) -> Unit,
    onUnarchive: (RiderNotification) -> Unit,
    onOpenMission: (RiderNotification) -> Unit,
) {
    val notification = row.notification
    val target = notification.missionTarget
    val linkedCopy = when (notification.eventType.takeIf { target != null }) {
        RiderNotificationEventType.RIDER_MISSION_OFFERED -> RiderText.NotificationNewMission to RiderText.NotificationOfferAvailable
        RiderNotificationEventType.RIDER_MISSION_UPDATED -> RiderText.NotificationRouteUpdate to RiderText.NotificationRouteChanged
        RiderNotificationEventType.DELIVERY_PROBLEM_REPORTED -> RiderText.NotificationDeliveryProblem to RiderText.NotificationIssueReported
        else -> null
    }
    val title = linkedCopy?.first?.let { appText(it) } ?: notification.title.ifBlank { row.category.label() }
    val body = linkedCopy?.second?.let { appText(it) } ?: notification.body
    val actionLabel = target?.let { appText(if (it.offerAttempt != null) RiderText.ViewOffer else RiderText.NotificationViewMission) }
    val colors = MaterialTheme.colorScheme
    val openInteraction = when {
        actionLabel != null -> Modifier.clickable(enabled = actionsEnabled, role = Role.Button, onClickLabel = actionLabel) {
            onOpenMission(notification)
        }
        notification.unread && !notification.archived -> Modifier.clickable(
            enabled = actionsEnabled, role = Role.Button, onClickLabel = appText(RiderText.NotificationMarkRead),
        ) { onMarkRead(notification) }
        else -> Modifier
    }
    val unreadLabel = notificationText("Unread", "Non lue")
    Column {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 5.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Row(
                Modifier.weight(1f).then(openInteraction).padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(Modifier.width(46.dp)) {
                    Box(Modifier.align(Alignment.TopEnd)) { NotificationCategoryIcon(row.category, notification.severity) }
                    if (notification.showsUnreadBadge) {
                        Box(Modifier.align(Alignment.CenterStart).size(6.dp).background(colors.primary, CircleShape)
                            .semantics { contentDescription = unreadLabel })
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        title, style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (notification.showsUnreadBadge) FontWeight.Bold else FontWeight.Medium,
                    )
                    if (body.isNotBlank()) Text(body, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    row.createdAt?.let {
                        Text(it.toString().substringAfter('T').take(5), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                    }
                    if (notification.archived) {
                        Text(notificationText("Archived", "Archivée"), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                    }
                    if (actionLabel != null) {
                        Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = if (actionsEnabled) colors.primary else colors.onSurfaceVariant)
                    }
                }
            }
            NotificationRowMenu(notification, title, actionsEnabled, onMarkRead, onArchive, onUnarchive)
        }
        HorizontalDivider(Modifier.padding(start = 62.dp, end = SequoDesign.ScreenGutter), color = colors.outlineVariant)
    }
}

@Composable
private fun NotificationCategoryIcon(category: NotificationTab, severity: RiderNotificationSeverity) {
    val colors = MaterialTheme.colorScheme
    val (icon, container, ink) = when (category) {
        NotificationTab.Earnings -> Triple(RiderSection.Payout.navigationIcon(), colors.secondaryContainer, colors.onSecondaryContainer)
        NotificationTab.Alerts -> when (severity) {
            RiderNotificationSeverity.SECURITY -> Triple(RiderSettingsIcons.Shield, colors.errorContainer, colors.onErrorContainer)
            RiderNotificationSeverity.URGENT -> Triple(RiderMissionIcons.Warning, colors.errorContainer, colors.onErrorContainer)
            else -> Triple(RiderMissionIcons.AlertCircle, colors.tertiaryContainer, colors.onTertiaryContainer)
        }
        NotificationTab.Trips, NotificationTab.All -> Triple(RiderSection.Missions.navigationIcon(), colors.primaryContainer, colors.onPrimaryContainer)
    }
    Surface(shape = CircleShape, color = container, contentColor = ink) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun NotificationRowMenu(
    notification: RiderNotification,
    title: String,
    enabled: Boolean,
    onMarkRead: (RiderNotification) -> Unit,
    onArchive: (RiderNotification) -> Unit,
    onUnarchive: (RiderNotification) -> Unit,
) {
    var menuOpen by remember(enabled) { mutableStateOf(false) }
    Box {
        NotificationOverflowButton(
            label = notificationText("Notification actions for $title", "Actions pour la notification $title"),
            enabled = enabled,
            onClick = { menuOpen = true },
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (notification.unread) {
                DropdownMenuItem(
                    text = { Text(notificationText("Mark as read", "Marquer comme lue")) },
                    onClick = {
                        menuOpen = false
                        onMarkRead(notification)
                    },
                )
            }
            DropdownMenuItem(
                text = {
                    Text(if (notification.archived) notificationText("Unarchive", "Désarchiver") else appText(RiderText.NotificationArchive))
                },
                onClick = {
                    menuOpen = false
                    if (notification.archived) onUnarchive(notification) else onArchive(notification)
                },
            )
        }
    }
}

@Composable
private fun NotificationOverflowButton(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f)
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.semantics { contentDescription = label }) {
        Canvas(Modifier.size(20.dp)) {
            for (offset in -1..1) {
                drawCircle(ink, radius = 1.5.dp.toPx(), center = Offset(center.x + offset * 5.dp.toPx(), center.y))
            }
        }
    }
}

@Composable
private fun NotificationsFeedback(message: String, loading: Boolean, onRetry: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), color = colors.surfaceContainerLow) {
        Row(
            Modifier.padding(start = SequoDesign.ScreenGutter, end = 12.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
            Text(
                message, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
            if (onRetry != null) TextButton(onClick = onRetry) { Text(appText(RiderText.Refresh)) }
        }
    }
}

private data class NotificationListRow(val notification: RiderNotification, val category: NotificationTab, val createdAt: Instant?)

private enum class NotificationTab {
    All, Trips, Earnings, Alerts;

    @Composable
    fun label(): String = when (this) {
        All -> notificationText("All", "Toutes")
        Trips -> notificationText("Trips", "Courses")
        Earnings -> notificationText("Earnings", "Gains")
        Alerts -> notificationText("Alerts", "Alertes")
    }

    @Composable
    fun emptyLabel(): String = when (this) {
        All -> notificationText("No notifications yet", "Aucune notification pour le moment")
        Trips -> notificationText("No trip notifications", "Aucune notification de course")
        Earnings -> notificationText("No earnings notifications", "Aucune notification de gains")
        Alerts -> notificationText("No alerts", "Aucune alerte")
    }
}

private val tripEvents = setOf(
    RiderNotificationEventType.RIDER_MISSION_OFFERED,
    RiderNotificationEventType.RIDER_MISSION_UPDATED,
    RiderNotificationEventType.RIDER_ACCEPTED_MISSION,
    RiderNotificationEventType.RIDER_PICKED_UP,
    RiderNotificationEventType.RIDER_ARRIVED,
    RiderNotificationEventType.ORDER_READY_FOR_PICKUP,
    RiderNotificationEventType.DIRECT_DELIVERED,
    RiderNotificationEventType.RELAY_PARCEL_DEPOSITED,
)

private val incidentEvents = setOf(
    RiderNotificationEventType.DELIVERY_PROBLEM_REPORTED,
    RiderNotificationEventType.MISSING_DEPOT_BLOCKED_TOUR,
    RiderNotificationEventType.RELAY_PARCEL_DELAYED,
)

private fun RiderNotification.inboxCategory(): NotificationTab = when {
    eventType in incidentEvents || severity == RiderNotificationSeverity.URGENT || severity == RiderNotificationSeverity.SECURITY -> NotificationTab.Alerts
    eventType == RiderNotificationEventType.PAYOUT_SENT || severity == RiderNotificationSeverity.FINANCIAL -> NotificationTab.Earnings
    eventType in tripEvents -> NotificationTab.Trips
    else -> NotificationTab.Alerts
}

@Composable
private fun notificationText(english: String, french: String): String =
    if (LocalAppLanguage.current == AppLanguage.French) french else english
