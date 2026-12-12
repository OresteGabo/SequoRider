package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.missions.missionAccent

@Composable
internal fun RiderPickupProblemDialog(
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
    canSubmit: Boolean,
    fields: @Composable () -> Unit,
) {
    PickupExceptionDialog(
        title = RiderText.CannotPickup,
        onDismiss = onDismiss,
        prompt = RiderText.PickupProblemReasonPrompt,
        leadingIcon = RiderMissionIcons.AlertCircle,
    ) {
        fields()
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            PickupDialogSubmitButton(
                RiderText.ConfirmProblem,
                onClick = onSubmit,
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().heightIn(min = SequoDesign.ControlHeight),
                colors = ButtonDefaults.textButtonColors(contentColor = missionAccent()),
            ) {
                Text(appText(RiderText.Dismiss), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
internal fun RiderPickupCancellationDialog(
    title: RiderText,
    requiredMessage: RiderText,
    confirmation: RiderText,
    reason: String,
    reasonTouched: Boolean,
    onReasonChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
    placeholder: RiderText? = RiderText.CancelMissionReasonPlaceholder,
    guidance: RiderText? = null,
    maxLength: Int = 100,
) {
    val colors = MaterialTheme.colorScheme
    val needsReason = reasonTouched && reason.isBlank()
    PickupExceptionDialog(title = title, onDismiss = onDismiss, showClose = true) {
        guidance?.let { Text(appText(it), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant) }
        PickupDialogField(
            value = reason,
            onValueChange = onReasonChange,
            label = RiderText.CannotPickupReason,
            placeholder = placeholder,
            supportingText = {
                Text(
                    if (needsReason) appText(requiredMessage) else appText(RiderText.CharacterCount)
                        .replace("%1\$s", reason.length.toString())
                        .replace("%2\$s", maxLength.toString()),
                )
            },
            isError = needsReason,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        )
        PickupCancellationActions(confirmation, reason.isNotBlank(), onDismiss, onSubmit)
    }
}

@Composable
internal fun PickupDialogField(
    value: String,
    onValueChange: (String) -> Unit,
    label: RiderText,
    placeholder: RiderText?,
    isError: Boolean = false,
    supportingText: (@Composable () -> Unit)? = null,
    labelStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = MaterialTheme.colorScheme
    val labelText = appText(label)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            labelText,
            modifier = Modifier.clearAndSetSemantics {},
            style = labelStyle,
            color = if (isError) colors.error else colors.onSurface,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = labelText },
            placeholder = if (placeholder != null) ({
                Text(appText(placeholder), style = MaterialTheme.typography.bodyMedium)
            }) else null,
            supportingText = supportingText,
            isError = isError,
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = if (colors.surface.luminance() > 0.5f) Color(0xFFADB6C2) else colors.outline,
            ),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            minLines = minLines,
            maxLines = 3,
        )
    }
}

@Composable
private fun PickupDialogSubmitButton(
    label: RiderText,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val light = colors.surface.luminance() > 0.5f
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = SequoDesign.ControlHeight),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (destructive) colors.error else missionAccent(),
            contentColor = if (destructive) colors.onError else colors.onPrimary,
            disabledContainerColor = if (light) Color(0xFFE2E8F0) else colors.surfaceContainerHighest,
            disabledContentColor = if (light) Color(0xFF617186) else colors.onSurfaceVariant,
        ),
    ) {
        Text(appText(label), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PickupCancellationActions(
    confirmation: RiderText,
    canSubmit: Boolean,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val accent = missionAccent()
    val shape = RoundedCornerShape(10.dp)
    val dismiss: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedButton(
            onClick = onDismiss,
            modifier = modifier.heightIn(min = SequoDesign.ControlHeight),
            shape = shape,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
            border = BorderStroke(1.dp, accent),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
        ) {
            Text(appText(RiderText.Dismiss), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
    }
    val confirm: @Composable (Modifier) -> Unit = { modifier ->
        PickupDialogSubmitButton(
            confirmation,
            onClick = onSubmit,
            enabled = canSubmit,
            modifier = modifier,
            destructive = true,
        )
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 252.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dismiss(Modifier.fillMaxWidth())
                confirm(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                dismiss(Modifier)
                confirm(Modifier.weight(1f, fill = false))
            }
        }
    }
}

@Composable
private fun PickupExceptionDialog(
    title: RiderText,
    onDismiss: () -> Unit,
    prompt: RiderText? = null,
    leadingIcon: ImageVector? = null,
    showClose: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxWidth().imePadding().padding(horizontal = 22.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                contentColor = colors.onSurface,
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            leadingIcon?.let {
                                Icon(it, contentDescription = null, modifier = Modifier.size(27.dp), tint = colors.error)
                            }
                            Text(
                                appText(title),
                                modifier = Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            if (showClose) {
                                IconButton(onClick = onDismiss) {
                                    Icon(
                                        RiderSettingsIcons.Close,
                                        contentDescription = appText(RiderText.Dismiss),
                                        modifier = Modifier.size(23.dp),
                                        tint = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        prompt?.let {
                            Text(appText(it), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        }
                    }
                    content()
                }
            }
        }
    }
}
