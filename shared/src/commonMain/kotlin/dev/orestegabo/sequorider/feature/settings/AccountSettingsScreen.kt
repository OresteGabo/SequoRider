package dev.orestegabo.sequorider.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.core.auth.CurrentUser
import dev.orestegabo.sequorider.core.network.NetworkConfig
import dev.orestegabo.sequorider.model.RiderAvailability
import dev.orestegabo.sequorider.model.RiderNotification
import dev.orestegabo.sequorider.model.RiderNotificationEventType
import dev.orestegabo.sequorider.model.RiderNotificationPreference
import dev.orestegabo.sequorider.model.RiderNotificationSeverity
import dev.orestegabo.sequorider.model.RiderProfile
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.model.RiderWorkAvailability
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.components.RiderEmptyState
import dev.orestegabo.sequorider.ui.components.RiderKeyValueRow
import dev.orestegabo.sequorider.ui.components.RiderStatusPill
import org.jetbrains.compose.resources.painterResource
import sequorider.shared.generated.resources.Res
import sequorider.shared.generated.resources.rider_auth_google_icon

private enum class AccountPanel(val title: RiderText) {
    Profile(RiderText.AccountProfile),
    Inbox(RiderText.NotificationInbox),
    NotificationSettings(RiderText.NotificationPreferences),
    Build(RiderText.ReleaseBuild),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSettingsScreen(
    profile: RiderProfile,
    account: CurrentUser?,
    workAvailability: RiderWorkAvailability?,
    availabilityWriteFailed: Boolean,
    onHistory: () -> Unit,
    onZones: () -> Unit,
    onEarnings: () -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    notifications: List<RiderNotification>,
    notificationPreference: RiderNotificationPreference,
    notificationsLoading: Boolean,
    notificationsOffline: Boolean,
    notificationsAccessDenied: Boolean = false,
    notificationActionFailed: Boolean,
    notificationPreferenceSaved: Boolean,
    includeArchivedNotifications: Boolean,
    onIncludeArchivedNotificationsChange: (Boolean) -> Unit,
    onNotificationsRefresh: () -> Unit,
    onNotificationRead: (RiderNotification) -> Unit,
    onNotificationArchive: (RiderNotification) -> Unit,
    onNotificationUnarchive: (RiderNotification) -> Unit,
    onNotificationPreferenceChange: (RiderNotificationPreference) -> Unit,
    pendingAdminLoginRequestCount: Int = 0,
    onAdminLoginRequestsClick: () -> Unit = {},
    exitLabel: RiderText,
    onExitAccount: () -> Unit,
    exitEnabled: Boolean = true,
    openInboxRequest: Int = 0,
    modifier: Modifier = Modifier,
    notificationPreferenceLoaded: Boolean = true,
    notificationWriteInProgress: Boolean = false,
    onNotificationMission: (RiderNotification) -> Unit = {},
) {
    var panel by remember(profile.riderId) { mutableStateOf<AccountPanel?>(null) }
    var languageOpen by remember { mutableStateOf(false) }
    var appearanceOpen by remember { mutableStateOf(false) }
    var supportLinkFailed by remember { mutableStateOf(false) }
    val appearance = LocalRiderAppearance.current
    val uriHandler = LocalUriHandler.current
    val english = language == AppLanguage.English
    fun openSupportPage(path: String) {
        supportLinkFailed = runCatching { uriHandler.openUri("https://www.sequoservice.com$path") }.isFailure
    }
    LaunchedEffect(openInboxRequest, profile.riderId) {
        if (openInboxRequest > 0) panel = AccountPanel.Inbox
    }

    val languageLabel = if (language == AppLanguage.English) RiderText.English else RiderText.French
    val notificationsEnabled = !notificationsLoading && !notificationsOffline && !notificationsAccessDenied && !notificationWriteInProgress
    val availability = profile.availability?.label() ?: appText(workAvailability.workStatusText())
    val reference = profile.publicReference?.takeIf(String::isNotBlank)
    val email = account?.email?.takeIf(String::isNotBlank)
    val phone = account?.phoneNumber?.takeIf(String::isNotBlank)
    val provider = when (account?.provider?.trim()?.uppercase()) {
        "GOOGLE" -> "Google"
        "APPLE" -> "Apple"
        "FACEBOOK" -> "Facebook"
        "EMAIL" -> "Sequo"
        else -> null
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = SequoDesign.ScreenGutter,
            end = SequoDesign.ScreenGutter,
            top = SequoDesign.SectionGap,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(SequoDesign.SectionGap),
    ) {
        item {
            RiderProfileCard(
                name = profile.displayName,
                contact = email ?: phone ?: reference,
                zone = profile.serviceZone.takeIf(String::isNotBlank),
                provider = provider,
                onOpen = { panel = AccountPanel.Profile },
            )
        }
        if (availabilityWriteFailed) {
            item {
                Text(
                    text = appText(RiderText.HomeAvailabilityError),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        item {
            RiderSettingsGroup(appText(RiderText.AccountActivity)) {
                RiderSettingsRow(RiderSection.History.navigationIcon(), appText(RiderText.AccountTripHistory), onClick = onHistory)
                RiderSettingsDivider()
                RiderSettingsRow(RiderSection.ActiveRoute.navigationIcon(), appText(RiderText.HomeZones), onClick = onZones)
                RiderSettingsDivider()
                RiderSettingsRow(RiderSection.Payout.navigationIcon(), appText(RiderText.AccountEarnings), onClick = onEarnings)
            }
        }
        item {
            RiderSettingsGroup(appText(RiderText.AccountPreferences)) {
                RiderSettingsRow(RiderSettingsIcons.Language, appText(RiderText.Language), value = appText(languageLabel)) {
                    languageOpen = true
                }
                RiderSettingsDivider()
                RiderSettingsRow(RiderSettingsIcons.Bell, appText(RiderText.Notifications)) {
                    panel = AccountPanel.NotificationSettings
                }
                RiderSettingsDivider()
                RiderSettingsRow(RiderSettingsIcons.Appearance, appText(RiderText.Appearance), value = appText(appearance.selected.label)) {
                    appearanceOpen = true
                }
            }
        }
        item {
            RiderSettingsGroup(appText(RiderText.Support)) {
                RiderSettingsRow(RiderSettingsIcons.Help, appText(RiderText.AccountHelp)) {
                    openSupportPage(if (english) "/en/help" else "/aide")
                }
                RiderSettingsDivider()
                RiderSettingsRow(RiderSettingsIcons.Support, appText(RiderText.AccountContact)) {
                    openSupportPage(if (english) "/en/contact" else "/contact")
                }
                RiderSettingsDivider()
                if (pendingAdminLoginRequestCount > 0) {
                    RiderSettingsRow(
                        RiderSettingsIcons.Shield,
                        appText(RiderText.AdminLoginRequests),
                        value = pendingAdminLoginRequestCount.toString(),
                        onClick = onAdminLoginRequestsClick,
                    )
                    RiderSettingsDivider()
                }
                RiderSettingsRow(RiderSettingsIcons.Build, appText(RiderText.ReleaseBuild)) { panel = AccountPanel.Build }
            }
        }
        item {
            RiderSettingsGroup {
                RiderSettingsRow(
                    RiderSettingsIcons.Exit,
                    appText(exitLabel),
                    destructive = true,
                    enabled = exitEnabled,
                    onClick = onExitAccount,
                )
            }
        }
    }

    if (languageOpen) {
        RiderLanguageDialog(language, onClose = { languageOpen = false }) {
            onLanguageChange(it)
            languageOpen = false
        }
    }
    if (appearanceOpen) RiderAppearanceDialog(onClose = { appearanceOpen = false })
    if (supportLinkFailed) {
        AlertDialog(
            onDismissRequest = { supportLinkFailed = false },
            title = { Text(appText(RiderText.Support)) },
            text = { Text(appText(RiderText.RiderSupportLinkUnavailable)) },
            confirmButton = {
                TextButton(onClick = { supportLinkFailed = false }) { Text(appText(RiderText.Dismiss)) }
            },
        )
    }

    panel?.let { activePanel ->
        ModalBottomSheet(onDismissRequest = { panel = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            LazyColumn(
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(appText(activePanel.title), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold)
                        IconButton(onClick = { panel = null }) {
                            Icon(RiderSettingsIcons.Close, appText(RiderText.Dismiss))
                        }
                    }
                }
                when (activePanel) {
                    AccountPanel.Profile -> item {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(profile.displayName, style = MaterialTheme.typography.titleMedium)
                            email?.let { RiderKeyValueRow(appText(RiderText.AccountEmail), it) }
                            phone?.let { RiderKeyValueRow(appText(RiderText.AccountPhone), it) }
                            provider?.let { RiderKeyValueRow(appText(RiderText.AccountProvider), it) }
                            reference?.let { RiderKeyValueRow(appText(RiderText.AccountReference), it) }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(appText(RiderText.AccountWorkStatus), style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(availability, style = MaterialTheme.typography.bodyMedium)
                            }
                            RiderKeyValueRow(appText(RiderText.Fleet), profile.fleetClass?.name ?: appText(RiderText.NotAvailableYet))
                            RiderKeyValueRow(appText(RiderText.ServiceZone), profile.serviceZone.ifBlank { appText(RiderText.NotAvailableYet) })
                            RiderKeyValueRow(appText(RiderText.KycApproved), when (profile.kycApproved) {
                                true -> appText(RiderText.Completed)
                                false -> appText(RiderText.Pending)
                                null -> appText(RiderText.NotAvailableYet)
                            })
                        }
                    }
                    AccountPanel.Build -> item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            RiderKeyValueRow(appText(RiderText.ReleaseId), NetworkConfig.ReleaseId)
                            RiderKeyValueRow(appText(RiderText.BuildEnvironment), NetworkConfig.Environment)
                            Text(appText(RiderText.ApiServer), style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(NetworkConfig.BaseUrl, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    AccountPanel.NotificationSettings -> item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(appText(RiderText.NotificationForegroundAvailability), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            RiderSettingsGroup {
                                RiderSettingsToggle(RiderSettingsIcons.Bell, appText(RiderText.NotificationPush),
                                    notificationPreference.pushEnabled, notificationsEnabled && notificationPreferenceLoaded) {
                                    onNotificationPreferenceChange(notificationPreference.copy(pushEnabled = it))
                                }
                                RiderSettingsDivider()
                                RiderSettingsToggle(RiderSettingsIcons.Inbox, appText(RiderText.NotificationInApp),
                                    notificationPreference.inAppEnabled, notificationsEnabled && notificationPreferenceLoaded) {
                                    onNotificationPreferenceChange(notificationPreference.copy(inAppEnabled = it))
                                }
                                RiderSettingsDivider()
                                RiderSettingsToggle(RiderSettingsIcons.Bell, appText(RiderText.NotificationSms),
                                    notificationPreference.smsEnabled, notificationsEnabled && notificationPreferenceLoaded) {
                                    onNotificationPreferenceChange(notificationPreference.copy(smsEnabled = it))
                                }
                            }
                            if (!notificationPreferenceLoaded && !notificationsLoading) {
                                TextButton(onClick = onNotificationsRefresh) { Text(appText(RiderText.Retry)) }
                            }
                            if (notificationPreferenceSaved) {
                                Text(appText(RiderText.NotificationPreferenceSaved), color = MaterialTheme.colorScheme.primary)
                            }
                            if (notificationActionFailed) {
                                Text(appText(RiderText.NotificationActionFailed), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    AccountPanel.Inbox -> {
                        val visible = notifications.filter { includeArchivedNotifications || !it.archived }
                        item {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f)) {
                                    RiderSettingsToggle(RiderSettingsIcons.Inbox, appText(RiderText.NotificationShowArchived),
                                        includeArchivedNotifications, !notificationsLoading, onIncludeArchivedNotificationsChange)
                                }
                                IconButton(onClick = onNotificationsRefresh, enabled = !notificationsLoading) {
                                    Icon(RiderSettingsIcons.Refresh, appText(RiderText.Refresh))
                                }
                            }
                        }
                        val feedback = when {
                            notificationsLoading -> RiderText.NotificationLoading
                            notificationsAccessDenied -> RiderText.NotificationAccessDenied
                            notificationsOffline -> RiderText.NotificationOffline
                            notificationActionFailed -> RiderText.NotificationActionFailed
                            else -> null
                        }
                        if (feedback != null) {
                            item {
                                Text(appText(feedback), color = if (notificationsLoading) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.error)
                            }
                        }
                        if (feedback == null && visible.isEmpty()) {
                            item { RiderEmptyState(RiderSettingsIcons.Bell, appText(RiderText.NotificationEmpty)) }
                        }
                        items(visible, key = { it.id }) { notification ->
                            NotificationRow(notification, notificationsEnabled, onNotificationRead, onNotificationArchive,
                                onNotificationUnarchive, onNotificationMission)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderProfileCard(
    name: String,
    contact: String?,
    zone: String?,
    provider: String?,
    onOpen: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val openLabel = appText(RiderText.AccountProfile)
    val initials = remember(name) {
        val letters = name.split(' ').mapNotNull { it.firstOrNull(Char::isLetter) }
        buildString {
            letters.firstOrNull()?.let { append(it.uppercase()) }
            if (letters.size > 1) append(letters.last().uppercase())
        }.ifEmpty { "S" }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = SequoDesign.CardShape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(Modifier.clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen)) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(56.dp).background(colors.primaryContainer, RoundedCornerShape(16.dp)).clearAndSetSemantics {},
                    contentAlignment = Alignment.Center,
                ) {
                    Text(initials, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        color = colors.onPrimaryContainer, maxLines = 1)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (contact != null) {
                        Text(contact, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (zone != null) {
                        Text(zone, style = MaterialTheme.typography.labelMedium, color = colors.primary,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Icon(RiderSettingsIcons.Chevron, null, modifier = Modifier.size(18.dp), tint = colors.onSurfaceVariant)
            }
            if (provider != null) {
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant.copy(alpha = 0.55f))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(appText(RiderText.AccountProvider), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                    Surface(shape = CircleShape, color = colors.surfaceContainerLow) {
                        Row(
                            Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (provider == "Google") {
                                Icon(
                                    painterResource(Res.drawable.rider_auth_google_icon),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = Color.Unspecified,
                                )
                            }
                            Text(provider, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RiderSupportDialog(onClose: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    var openFailed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(appText(RiderText.Support)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(appText(RiderText.RiderSupportInstructions))
                if (openFailed) {
                    Text(
                        appText(RiderText.RiderSupportLinkUnavailable),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (runCatching { uriHandler.openUri("https://www.sequoservice.com/aide") }.isSuccess) onClose()
                else openFailed = true
            }) { Text(appText(RiderText.OpenSequoHelp)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(appText(RiderText.Dismiss)) } },
    )
}

@Composable
private fun RiderLanguageDialog(selected: AppLanguage, onClose: () -> Unit, onSelect: (AppLanguage) -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(appText(RiderText.Language)) },
        text = {
            Column(Modifier.fillMaxWidth().selectableGroup()) {
                for ((language, label) in listOf(AppLanguage.English to RiderText.English, AppLanguage.French to RiderText.French)) {
                    Row(Modifier.fillMaxWidth().selectable(selected == language, role = Role.RadioButton, onClick = { onSelect(language) })
                        .heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selected == language, onClick = null)
                        Text(appText(label), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(appText(RiderText.Dismiss)) } },
    )
}

@Composable
private fun NotificationRow(
    notification: RiderNotification,
    enabled: Boolean,
    onMarkRead: (RiderNotification) -> Unit,
    onArchive: (RiderNotification) -> Unit,
    onUnarchive: (RiderNotification) -> Unit,
    onMission: (RiderNotification) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val linkedBody = when (notification.missionTarget?.let { notification.eventType }) {
        RiderNotificationEventType.RIDER_MISSION_OFFERED -> RiderText.NotificationOfferAvailable
        RiderNotificationEventType.RIDER_MISSION_UPDATED -> RiderText.NotificationRouteChanged
        RiderNotificationEventType.DELIVERY_PROBLEM_REPORTED -> RiderText.NotificationIssueReported
        else -> null
    }
    Surface(shape = RoundedCornerShape(18.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.3f))) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(notification.categoryLabel(), modifier = Modifier.weight(1f),
                    style = if (linkedBody == null) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                    color = notification.severityColor())
                if (notification.unread) RiderStatusPill(appText(RiderText.Pending))
            }
            if (linkedBody == null) {
                Text(notification.title, style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (notification.unread) FontWeight.Bold else FontWeight.Medium)
            }
            Text(linkedBody?.let { appText(it) } ?: notification.body, color = colors.onSurfaceVariant)
            Text(notification.createdAt, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            notification.missionTarget?.let { target ->
                TextButton(onClick = { onMission(notification) }, enabled = enabled) {
                    Text(appText(if (target.offerAttempt != null) RiderText.ViewOffer else RiderText.NotificationViewMission))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (notification.unread) {
                    TextButton(onClick = { onMarkRead(notification) }, enabled = enabled) {
                        Text(appText(RiderText.NotificationMarkRead))
                    }
                }
                TextButton(onClick = { if (notification.archived) onUnarchive(notification) else onArchive(notification) },
                    enabled = enabled) {
                    Text(appText(if (notification.archived) RiderText.NotificationUnarchive else RiderText.NotificationArchive))
                }
            }
        }
    }
}

@Composable
private fun RiderNotification.categoryLabel(): String = when (eventType) {
    RiderNotificationEventType.RIDER_MISSION_OFFERED -> appText(RiderText.NotificationNewMission)
    RiderNotificationEventType.RIDER_MISSION_UPDATED,
    RiderNotificationEventType.RIDER_ACCEPTED_MISSION,
    RiderNotificationEventType.RIDER_PICKED_UP,
    RiderNotificationEventType.RIDER_ARRIVED -> appText(RiderText.NotificationRouteUpdate)
    RiderNotificationEventType.DELIVERY_PROBLEM_REPORTED -> appText(RiderText.NotificationDeliveryProblem)
    RiderNotificationEventType.MISSING_DEPOT_BLOCKED_TOUR -> appText(RiderText.NotificationPickupProblem)
    RiderNotificationEventType.PAYOUT_SENT -> appText(RiderText.NotificationPayoutStatus)
    RiderNotificationEventType.OTHER -> appText(RiderText.Notifications)
}

@Composable
private fun RiderNotification.severityColor() = when (severity) {
    RiderNotificationSeverity.URGENT,
    RiderNotificationSeverity.ACTION_REQUIRED -> MaterialTheme.colorScheme.error
    RiderNotificationSeverity.FINANCIAL -> MaterialTheme.colorScheme.primary
    RiderNotificationSeverity.INFO,
    RiderNotificationSeverity.SECURITY -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun RiderAvailability.label(): String = when (this) {
    RiderAvailability.Available -> appText(RiderText.Available)
    RiderAvailability.OnMission -> appText(RiderText.OnMission)
    RiderAvailability.Offline -> appText(RiderText.Offline)
}
