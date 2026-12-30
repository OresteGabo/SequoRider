package dev.orestegabo.sequorider.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderPanelShape

@Composable
internal fun RiderSettingsGroup(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) {
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RiderPanelShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(content = content)
        }
    }
}

@Composable
internal fun RiderSettingsDivider() {
    HorizontalDivider(Modifier.padding(start = 62.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
}

@Composable
internal fun RiderSettingsRow(
    icon: ImageVector,
    title: String,
    value: String? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val color = when {
        !enabled -> colors.onSurface.copy(alpha = 0.38f)
        destructive -> colors.error
        else -> colors.onSurface
    }
    val interaction = if (onClick == null) Modifier else Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    Row(
        Modifier.fillMaxWidth().then(interaction).heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsMark(icon, destructive = destructive)
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = color)
        if (value != null) {
            Text(
                text = value,
                modifier = Modifier.widthIn(max = 104.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onClick != null && !destructive) {
            Icon(RiderSettingsIcons.Chevron, contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.65f), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun RiderSettingsChoice(
    title: String,
    subtitle: String,
    selected: Boolean,
    onSelect: () -> Unit,
    leading: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading()
        RiderSettingsLabels(title, subtitle, Modifier.weight(1f))
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
internal fun RiderSettingsToggle(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    enabled: Boolean,
    subtitle: String? = null,
    onChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth().toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
        .heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsMark(icon)
        RiderSettingsLabels(title, subtitle, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun RiderSettingsLabels(title: String, subtitle: String?, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (subtitle != null) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsMark(icon: ImageVector, destructive: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val fill = if (destructive) colors.errorContainer.copy(alpha = 0.45f) else colors.primaryContainer.copy(alpha = 0.4f)
    Surface(modifier = Modifier.size(34.dp), shape = RoundedCornerShape(10.dp), color = fill) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = if (destructive) colors.error else colors.primary)
        }
    }
}

internal object RiderSettingsIcons {
    val Language = settingsIcon("Language") {
        moveTo(21f, 12f); curveTo(21f, 17f, 17f, 21f, 12f, 21f); curveTo(7f, 21f, 3f, 17f, 3f, 12f)
        curveTo(3f, 7f, 7f, 3f, 12f, 3f); curveTo(17f, 3f, 21f, 7f, 21f, 12f); close()
        moveTo(12f, 3f); curveTo(17.2f, 8.5f, 17.2f, 15.5f, 12f, 21f)
        curveTo(6.8f, 15.5f, 6.8f, 8.5f, 12f, 3f)
        moveTo(3f, 12f); lineTo(21f, 12f)
    }
    val Bell = settingsIcon("Notifications") {
        moveTo(5f, 17f); lineTo(6.3f, 15.3f); lineTo(6.3f, 10f)
        curveTo(6.3f, 6.6f, 8.7f, 4f, 12f, 4f); curveTo(15.3f, 4f, 17.7f, 6.6f, 17.7f, 10f)
        lineTo(17.7f, 15.3f); lineTo(19f, 17f); close()
        moveTo(10f, 20f); quadTo(12f, 22f, 14f, 20f)
    }
    val Inbox = settingsIcon("Inbox") {
        moveTo(3.5f, 13f); lineTo(6.1f, 5f); lineTo(17.9f, 5f); lineTo(20.5f, 13f)
        lineTo(20.5f, 19.5f); lineTo(3.5f, 19.5f); close()
        moveTo(3.5f, 13f); lineTo(9f, 13f); lineTo(10.3f, 15.8f)
        lineTo(13.7f, 15.8f); lineTo(15f, 13f); lineTo(20.5f, 13f)
    }
    val Build = settingsIcon("Build information") {
        moveTo(21f, 12f); curveTo(21f, 17f, 17f, 21f, 12f, 21f); curveTo(7f, 21f, 3f, 17f, 3f, 12f)
        curveTo(3f, 7f, 7f, 3f, 12f, 3f); curveTo(17f, 3f, 21f, 7f, 21f, 12f); close()
        moveTo(12f, 11f); lineTo(12f, 16.5f)
        moveTo(12f, 7.5f); lineTo(12f, 7.6f)
    }
    val Support = settingsIcon("Support") {
        moveTo(4f, 13f); lineTo(4f, 11f); curveTo(4f, 6.6f, 7.6f, 3f, 12f, 3f)
        curveTo(16.4f, 3f, 20f, 6.6f, 20f, 11f); lineTo(20f, 16f)
        quadTo(20f, 20f, 16f, 20f); lineTo(12f, 20f)
        moveTo(4f, 11f); lineTo(7f, 11f); lineTo(7f, 16f); lineTo(4f, 16f); close()
        moveTo(20f, 11f); lineTo(17f, 11f); lineTo(17f, 16f); lineTo(20f, 16f)
    }
    val Help = settingsIcon("Help") {
        moveTo(21f, 12f); curveTo(21f, 17f, 17f, 21f, 12f, 21f); curveTo(7f, 21f, 3f, 17f, 3f, 12f)
        curveTo(3f, 7f, 7f, 3f, 12f, 3f); curveTo(17f, 3f, 21f, 7f, 21f, 12f); close()
        moveTo(9f, 9.5f); curveTo(9f, 6.2f, 15f, 6.2f, 15f, 9.5f)
        curveTo(15f, 11.6f, 12f, 11.3f, 12f, 14f)
        moveTo(12f, 17f); lineTo(12f, 17.1f)
    }
    val Sun = settingsIcon("Light mode") {
        moveTo(16f, 12f); curveTo(16f, 14.2f, 14.2f, 16f, 12f, 16f)
        curveTo(9.8f, 16f, 8f, 14.2f, 8f, 12f); curveTo(8f, 9.8f, 9.8f, 8f, 12f, 8f)
        curveTo(14.2f, 8f, 16f, 9.8f, 16f, 12f); close()
        moveTo(12f, 2.5f); lineTo(12f, 5f)
        moveTo(12f, 19f); lineTo(12f, 21.5f)
        moveTo(2.5f, 12f); lineTo(5f, 12f)
        moveTo(19f, 12f); lineTo(21.5f, 12f)
        moveTo(5.3f, 5.3f); lineTo(7f, 7f)
        moveTo(17f, 17f); lineTo(18.7f, 18.7f)
        moveTo(5.3f, 18.7f); lineTo(7f, 17f)
        moveTo(17f, 7f); lineTo(18.7f, 5.3f)
    }
    val SystemTheme = settingsIcon("System theme") {
        moveTo(8f, 3f); lineTo(16f, 3f); quadTo(18f, 3f, 18f, 5f)
        lineTo(18f, 19f); quadTo(18f, 21f, 16f, 21f); lineTo(8f, 21f)
        quadTo(6f, 21f, 6f, 19f); lineTo(6f, 5f); quadTo(6f, 3f, 8f, 3f); close()
        moveTo(10f, 6f); lineTo(14f, 6f)
        moveTo(11f, 18f); lineTo(13f, 18f)
    }
    val TextSize = settingsIcon("Text size") {
        moveTo(3f, 17f); lineTo(7.5f, 6f); lineTo(12f, 17f)
        moveTo(4.5f, 13f); lineTo(10.5f, 13f)
        moveTo(20f, 10.5f); lineTo(20f, 17f)
        moveTo(20f, 14f); curveTo(20f, 9.7f, 14f, 9.7f, 14f, 14f)
        curveTo(14f, 18.3f, 20f, 18.3f, 20f, 14f)
    }
    val Appearance = settingsIcon("Appearance") {
        moveTo(20.8f, 14f); curveTo(19.8f, 18f, 16.3f, 21f, 12f, 21f)
        curveTo(7f, 21f, 3f, 17f, 3f, 12f); curveTo(3f, 7.7f, 6f, 4.2f, 10f, 3.2f)
        curveTo(8f, 10f, 14f, 16f, 20.8f, 14f); close()
    }
    val Shield = settingsIcon("Account security") {
        moveTo(12f, 3f); lineTo(19f, 5.7f); lineTo(19f, 11f)
        quadTo(18.9f, 17.5f, 12f, 21f); quadTo(5.1f, 17.5f, 5f, 11f)
        lineTo(5f, 5.7f); close()
        moveTo(9f, 11.9f); lineTo(11f, 14f); lineTo(15.3f, 9.6f)
    }
    val Exit = settingsIcon("Sign out") {
        moveTo(11f, 4f); lineTo(4f, 4f); lineTo(4f, 20f); lineTo(11f, 20f)
        moveTo(10f, 12f); lineTo(21f, 12f)
        moveTo(17f, 8f); lineTo(21f, 12f); lineTo(17f, 16f)
    }
    val Chevron = settingsIcon("Open section") {
        moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
    }
    val Close = settingsIcon("Close") {
        moveTo(6f, 6f); lineTo(18f, 18f)
        moveTo(18f, 6f); lineTo(6f, 18f)
    }
    val Refresh = settingsIcon("Refresh") {
        moveTo(20f, 8.5f); curveTo(18.4f, 5.7f, 15.7f, 4f, 12.4f, 4f)
        curveTo(7.6f, 4f, 4f, 7.6f, 4f, 12f); curveTo(4f, 16.5f, 7.6f, 20f, 12.2f, 20f)
        curveTo(15.5f, 20f, 18.4f, 18f, 19.8f, 15.1f)
        moveTo(20f, 4f); lineTo(20f, 8.5f); lineTo(15.5f, 8.5f)
    }
}

private fun settingsIcon(name: String, outline: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round, pathBuilder = outline)
    }.build()
