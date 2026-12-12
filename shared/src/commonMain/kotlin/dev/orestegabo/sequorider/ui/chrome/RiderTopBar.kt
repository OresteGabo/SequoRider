package dev.orestegabo.sequorider.ui.chrome

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.sequoBrandLogoPainter
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText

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
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val emphasizedHeader = onBack == null || missionOffer || activeRoute || history
    val slimBackIcon = missionOffer || history
    val verticalPadding = if (emphasizedHeader) 4.dp else 10.dp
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
                        contentDescription = appText(RiderText.BackToMissions),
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
