package dev.orestegabo.sequorider.ui.chrome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.RiderSection

internal enum class RiderBottomBarAppearance {
    Standard,
    Offers,
    ActiveMissions,
    OfferDetail,
    SectionPill,
    RelayDeposit,
}

@Composable
internal fun RiderBottomBar(
    currentSection: RiderSection,
    onSectionSelected: (RiderSection) -> Unit,
    modifier: Modifier = Modifier,
    appearance: RiderBottomBarAppearance = RiderBottomBarAppearance.Standard,
) {
    val colors = MaterialTheme.colorScheme
    val standard = appearance == RiderBottomBarAppearance.Standard
    val hasIndicator = appearance == RiderBottomBarAppearance.ActiveMissions
    val usesPill = standard || appearance == RiderBottomBarAppearance.Offers || appearance == RiderBottomBarAppearance.SectionPill
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = if (standard) RoundedCornerShape(24.dp) else RectangleShape,
        color = colors.surface,
        tonalElevation = 0.dp,
    ) {
        Column {
            if (!standard) {
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val sections = RiderSection.entries
                val navPadding = 6.dp
                val tabPadding = 2.dp
                val standardLabels = sections.map { it.navigationLabel(compact = false) }
                val labelStyle = if (standard) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
                val textMeasurer = rememberTextMeasurer()
                val labelWidthPx = with(LocalDensity.current) {
                    ((maxWidth - navPadding * 2) / sections.size - tabPadding * 2).roundToPx()
                }
                val compactLabels = standardLabels.any { label ->
                    textMeasurer.measure(
                        text = label,
                        style = labelStyle.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        softWrap = false,
                    ).size.width > labelWidthPx
                }
                Row(
                    Modifier.fillMaxWidth().selectableGroup()
                        .padding(horizontal = navPadding, vertical = if (standard) 8.dp else 0.dp),
                ) {
                    sections.forEachIndexed { index, section ->
                        val selected = section == currentSection
                        val ink = if (selected) colors.primary else colors.onSurfaceVariant
                        val title = section.label()
                        val label = if (compactLabels) section.navigationLabel(compact = true) else standardLabels[index]
                        val spokenLabel = if (compactLabels && label != title) "$label, $title" else title
                        Column(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                .selectable(selected, role = Role.Tab, onClick = { onSectionSelected(section) })
                                .heightIn(min = SequoDesign.ControlHeight)
                                .padding(horizontal = tabPadding, vertical = if (standard) 4.dp else 0.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (hasIndicator) {
                                Spacer(
                                    Modifier.fillMaxWidth(0.7f).height(3.dp)
                                        .background(if (selected) colors.primary else Color.Transparent, RoundedCornerShape(2.dp)),
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .padding(top = if (standard || hasIndicator) 0.dp else 10.dp)
                                    .size(width = if (standard) 52.dp else 56.dp, height = if (standard) 30.dp else 32.dp),
                                shape = RoundedCornerShape(if (standard) 12.dp else 14.dp),
                                color = if (selected && usesPill) colors.primaryContainer else colors.surface,
                                contentColor = ink,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    val icon = if (selected && !usesPill && section == RiderSection.Missions) {
                                        riderSolidParcelIcon
                                    } else {
                                        section.navigationIcon()
                                    }
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(if (standard) 22.dp else 24.dp))
                                }
                            }
                            Text(
                                text = label,
                                modifier = Modifier.padding(bottom = if (standard) 0.dp else 8.dp)
                                    .clearAndSetSemantics { contentDescription = spokenLabel },
                                style = labelStyle,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = ink,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RiderSection.label(): String = when (this) {
    RiderSection.Missions -> appText(RiderText.Missions)
    RiderSection.ActiveRoute -> appText(RiderText.ActiveRoute)
    RiderSection.History -> appText(RiderText.History)
    RiderSection.Payout -> appText(RiderText.PayoutVisibility)
    RiderSection.Account -> appText(RiderText.Account)
}

@Composable
private fun RiderSection.navigationLabel(compact: Boolean): String = when (this) {
    RiderSection.Missions -> if (compact) appText(RiderText.NavWork) else label()
    RiderSection.ActiveRoute -> appText(RiderText.NavRoute)
    RiderSection.History -> appText(if (compact) RiderText.NavLog else RiderText.NavHistory)
    RiderSection.Payout -> if (compact) appText(RiderText.NavPay) else label()
    RiderSection.Account -> if (compact) appText(RiderText.NavMe) else label()
}
