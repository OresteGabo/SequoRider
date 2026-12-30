package dev.orestegabo.sequorider.ui.chrome

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.sequoBrandLogoPainter
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.RiderSection

@Composable
internal fun RiderHomeTopBar(
    displayName: String?,
    online: Boolean,
    availabilityEnabled: Boolean,
    availabilityLabel: String,
    onAvailabilityChange: (Boolean) -> Unit,
    notificationUnreadCount: Int,
    onNotifications: () -> Unit,
    onAccount: () -> Unit,
    onActiveRoute: () -> Unit,
    onHistory: () -> Unit,
    onOfflinePilot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Surface(modifier = modifier.fillMaxWidth(), color = colors.surface) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RiderWorkspaceMenu(onActiveRoute, onHistory, onOfflinePilot)
                RiderProfileButton(displayName, onAccount)
                Text(
                    text = appText(RiderText.AppName),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                RiderAvailabilityPill(
                    online = online,
                    enabled = availabilityEnabled,
                    label = availabilityLabel,
                    onToggle = onAvailabilityChange,
                )
                RiderTopBarAction(
                    notificationUnreadCount = notificationUnreadCount,
                    onNotifications = onNotifications,
                    onHideKeyboard = null,
                    emphasized = true,
                )
            }
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
        }
    }
}

@Composable
internal fun RiderWorkspaceMenu(
    onActiveRoute: () -> Unit,
    onHistory: () -> Unit,
    onOfflinePilot: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuOpen = true }) {
            Icon(riderMenuIcon, contentDescription = appText(RiderText.NavigationMenu))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(RiderSection.ActiveRoute.label()) },
                leadingIcon = { Icon(RiderSection.ActiveRoute.navigationIcon(), contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onActiveRoute()
                },
            )
            DropdownMenuItem(
                text = { Text(RiderSection.History.label()) },
                leadingIcon = { Icon(RiderSection.History.navigationIcon(), contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onHistory()
                },
            )
            DropdownMenuItem(
                text = { Text(appText(RiderText.OfflineRoutePilot)) },
                onClick = {
                    menuOpen = false
                    onOfflinePilot()
                },
            )
        }
    }
}

@Composable
internal fun RiderWorkspaceTopBar(
    title: RiderText,
    displayName: String?,
    online: Boolean,
    availabilityEnabled: Boolean,
    availabilityLabel: String,
    onAvailabilityChange: (Boolean) -> Unit,
    notificationUnreadCount: Int,
    onNotifications: () -> Unit,
    onAccount: () -> Unit,
    onHideKeyboard: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
    showDivider: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    Surface(modifier = modifier.fillMaxWidth(), color = colors.surface) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stacked = maxWidth < 320.dp * fontScale
            val availability: @Composable () -> Unit = {
                RiderAvailabilityPill(
                    online = online,
                    enabled = availabilityEnabled,
                    label = availabilityLabel,
                    onToggle = onAvailabilityChange,
                    labelMaxWidth = if (stacked) (maxWidth - 90.dp).coerceAtLeast(86.dp) else 86.dp,
                )
            }
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 4.dp, end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (leadingContent != null) leadingContent() else RiderProfileButton(displayName, onAccount)
                    Text(
                        text = appText(title),
                        modifier = Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        color = if (leadingContent != null) colors.onSurface else colors.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!stacked) availability()
                    RiderTopBarAction(
                        notificationUnreadCount = notificationUnreadCount,
                        onNotifications = onNotifications,
                        onHideKeyboard = onHideKeyboard,
                        emphasized = false,
                    )
                }
                if (stacked) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp), contentAlignment = Alignment.CenterEnd) {
                        availability()
                    }
                }
                if (showDivider) {
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
private fun RiderProfileButton(displayName: String?, onAccount: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val profileLabel = appText(RiderText.NavProfile)
    val profileName = displayName.orEmpty().trim()
    val initials = profileName.split(' ')
        .mapNotNull { word -> word.firstOrNull(Char::isLetter) }
        .take(2)
        .joinToString(separator = "")
        .uppercase()
    IconButton(
        onClick = onAccount,
        modifier = Modifier.semantics {
            contentDescription = if (profileName.isEmpty()) profileLabel else "$profileLabel, $profileName"
        },
    ) {
        Surface(
            modifier = Modifier.size(28.dp),
            shape = RoundedCornerShape(8.dp),
            color = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (initials.isEmpty()) {
                    Icon(RiderSection.Account.navigationIcon(), contentDescription = null, modifier = Modifier.size(20.dp))
                } else {
                    Text(
                        text = initials,
                        modifier = Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun RiderAvailabilityPill(
    online: Boolean,
    enabled: Boolean,
    label: String,
    onToggle: (Boolean) -> Unit,
    labelMaxWidth: Dp = 86.dp,
) {
    val colors = MaterialTheme.colorScheme
    val thumbOffset by animateDpAsState(if (online) 12.dp else 0.dp, label = "availability thumb")
    val trackColor = when {
        !enabled -> colors.outlineVariant
        online -> colors.primary
        else -> colors.outline
    }
    val shape = RoundedCornerShape(percent = 50)
    Box(
        modifier = Modifier.heightIn(min = 48.dp)
            .clip(shape)
            .toggleable(value = online, enabled = enabled, role = Role.Switch, onValueChange = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.clip(shape)
                .background(if (online) colors.primaryContainer.copy(alpha = 0.60f) else colors.surfaceContainerHigh)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(if (online) colors.primary else colors.outline, CircleShape))
            Text(
                text = label,
                modifier = Modifier.widthIn(max = labelMaxWidth),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (online) colors.onPrimaryContainer else colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier.size(width = 30.dp, height = 18.dp)
                    .background(trackColor, shape)
                    .padding(horizontal = 2.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    Modifier.offset(x = thumbOffset).size(14.dp).background(
                        if (enabled) colors.onPrimary else colors.surface,
                        CircleShape,
                    ),
                )
            }
        }
    }
}

@Composable
internal fun RiderTopBar(
    sectionTitle: String,
    onBack: (() -> Unit)?,
    notificationUnreadCount: Int,
    onNotifications: () -> Unit,
    onHideKeyboard: (() -> Unit)? = null,
    missionOffer: Boolean = false,
    activeRoute: Boolean = false,
    history: Boolean = false,
    backLabel: RiderText = RiderText.BackToMissions,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val emphasizedHeader = onBack == null || missionOffer || activeRoute || history
    val slimBackIcon = missionOffer || history
    val verticalPadding = if (emphasizedHeader) 4.dp else 10.dp
    Surface(
        color = if (missionOffer) colors.primaryContainer else Color.Transparent,
        contentColor = if (missionOffer) colors.onPrimaryContainer else colors.onBackground,
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = if (emphasizedHeader) 60.dp else 48.dp)
                    .padding(
                        start = 8.dp,
                        end = if (emphasizedHeader) 12.dp else 8.dp,
                        top = verticalPadding,
                        bottom = verticalPadding,
                    ),
                horizontalArrangement = Arrangement.spacedBy(if (slimBackIcon) 8.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack == null) {
                    Box(Modifier.weight(1f).padding(start = 14.dp), contentAlignment = Alignment.CenterStart) {
                        RiderBrand()
                    }
                } else {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = if (slimBackIcon) riderChevronBackIcon else riderBackIcon,
                            contentDescription = appText(backLabel),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Text(
                        text = sectionTitle,
                        modifier = Modifier.weight(1f).semantics { heading() },
                        style = if (emphasizedHeader) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                actions()
                RiderTopBarAction(
                    notificationUnreadCount = notificationUnreadCount,
                    onNotifications = onNotifications,
                    onHideKeyboard = onHideKeyboard,
                    emphasized = emphasizedHeader,
                )
            }
            if (emphasizedHeader) {
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
private fun RiderBrand() {
    val appName = appText(RiderText.AppName)
    val ink = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color.White else Color(0xFF002C1C)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Image(
            painter = sequoBrandLogoPainter(),
            contentDescription = appName,
            modifier = Modifier.size(width = 124.dp, height = 34.dp),
            contentScale = ContentScale.Fit,
        )
        Icon(
            imageVector = riderBrandSuffix,
            contentDescription = null,
            modifier = Modifier.size(width = 75.dp, height = 18.dp),
            tint = ink,
        )
    }
}

@Composable
private fun RiderTopBarAction(
    notificationUnreadCount: Int,
    onNotifications: () -> Unit,
    onHideKeyboard: (() -> Unit)?,
    emphasized: Boolean,
) {
    val iconSize = if (emphasized) 27.dp else 23.dp
    if (onHideKeyboard != null) {
        IconButton(onClick = onHideKeyboard) {
            Icon(riderHideKeyboardIcon, appText(RiderText.HideKeyboard), modifier = Modifier.size(iconSize))
        }
        return
    }
    val label = appText(RiderText.Notifications)
    val count = if (notificationUnreadCount > 99) "99+" else notificationUnreadCount.toString()
    IconButton(onClick = onNotifications) {
        BadgedBox(
            badge = {
                if (notificationUnreadCount > 0) {
                    Badge(Modifier.clearAndSetSemantics {}) { Text(count) }
                }
            },
        ) {
            Icon(
                imageVector = riderNotificationsIcon,
                contentDescription = if (notificationUnreadCount > 0) "$label, $count" else label,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
