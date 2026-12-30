package dev.orestegabo.sequorider.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign

@Composable
internal fun RiderAppearanceDialog(onClose: () -> Unit) {
    val appearance = LocalRiderAppearance.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(appText(RiderText.Appearance)) },
        text = {
            Column(Modifier.fillMaxWidth().selectableGroup()) {
                RiderAppearance.entries.forEach { option ->
                    val selected = appearance.selected == option
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .selectable(selected, role = Role.RadioButton, onClick = {
                                appearance.onSelect(option)
                                onClose()
                            })
                            .heightIn(min = SequoDesign.ControlHeight),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Text(appText(option.label), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(appText(RiderText.Dismiss)) } },
    )
}
