package dev.orestegabo.sequorider.ui.chrome

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign

@Composable
internal fun RiderUnderlinedTabs(
    labels: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (labels.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    Surface(modifier = modifier.fillMaxWidth(), color = colors.surface) {
        Column {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val tabWidth = maxWidth / labels.size
                Row(Modifier.fillMaxWidth().selectableGroup()) {
                    labels.forEachIndexed { index, label ->
                        val selected = selectedIndex == index
                        Box(
                            modifier = Modifier.weight(1f)
                                .selectable(selected, role = Role.Tab, onClick = { onTabSelected(index) })
                                .heightIn(min = SequoDesign.ControlHeight)
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.primary else colors.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                if (selectedIndex in labels.indices) {
                    val indicatorOffset by animateDpAsState(tabWidth * selectedIndex, label = "Selected workspace tab")
                    Box(
                        Modifier.align(Alignment.BottomStart).offset(x = indicatorOffset)
                            .width(tabWidth).height(2.dp).background(colors.primary),
                    )
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
        }
    }
}
