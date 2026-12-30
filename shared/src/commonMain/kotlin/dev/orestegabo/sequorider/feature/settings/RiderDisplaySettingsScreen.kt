package dev.orestegabo.sequorider.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.components.RiderLanguageFlag
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons

@Composable
internal fun RiderDisplaySettingsScreen(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalRiderAppearance.current
    val navigation = LocalRiderNavigation.current
    Surface(modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize()) {
            Surface(color = colors.surface) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp), contentAlignment = Alignment.CenterStart) {
                    Text(
                        appText(RiderText.LanguageAndDisplay),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 50.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    IconButton(onClick = onBack) {
                        Icon(riderChevronBackIcon, contentDescription = appText(RiderText.BackToProfile))
                    }
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(
                    horizontal = SequoDesign.ScreenGutter,
                    vertical = SequoDesign.SectionGap,
                ),
                verticalArrangement = Arrangement.spacedBy(SequoDesign.SectionGap),
            ) {
                item(key = "language") {
                    RiderSettingsGroup(appText(RiderText.AppLanguageHeading)) {
                        Column(Modifier.selectableGroup()) {
                            RiderSettingsChoice(
                                title = "Français",
                                subtitle = appText(RiderText.AppLanguageHeading, AppLanguage.French),
                                selected = language == AppLanguage.French,
                                onSelect = { onLanguageChange(AppLanguage.French) },
                                leading = {
                                    DisplayMark {
                                        RiderLanguageFlag(english = false)
                                    }
                                },
                            )
                            DisplaySettingsDivider()
                            RiderSettingsChoice(
                                title = "English",
                                subtitle = appText(RiderText.AppLanguageHeading, AppLanguage.English),
                                selected = language == AppLanguage.English,
                                onSelect = { onLanguageChange(AppLanguage.English) },
                                leading = {
                                    DisplayMark {
                                        RiderLanguageFlag(english = true)
                                    }
                                },
                            )
                        }
                    }
                }
                item(key = "theme") {
                    RiderSettingsGroup(appText(RiderText.DisplayThemeHeading)) {
                        Column(Modifier.selectableGroup()) {
                            RiderSettingsChoice(
                                title = appText(RiderAppearance.Light.label),
                                subtitle = appText(RiderText.LightModeDetail),
                                selected = appearance.selected == RiderAppearance.Light,
                                onSelect = { appearance.onSelect(RiderAppearance.Light) },
                                leading = {
                                    DisplayIcon(
                                        RiderSettingsIcons.Sun,
                                        fill = colors.tertiaryContainer,
                                        tint = colors.onTertiaryContainer,
                                    )
                                },
                            )
                            DisplaySettingsDivider()
                            RiderSettingsChoice(
                                title = appText(RiderAppearance.Dark.label),
                                subtitle = appText(RiderText.DarkModeDetail),
                                selected = appearance.selected == RiderAppearance.Dark,
                                onSelect = { appearance.onSelect(RiderAppearance.Dark) },
                                leading = {
                                    DisplayIcon(
                                        RiderSettingsIcons.Appearance,
                                        fill = colors.secondaryContainer,
                                        tint = colors.onSecondaryContainer,
                                    )
                                },
                            )
                            DisplaySettingsDivider()
                            RiderSettingsChoice(
                                title = appText(RiderAppearance.System.label),
                                subtitle = appText(RiderText.SystemModeDetail),
                                selected = appearance.selected == RiderAppearance.System,
                                onSelect = { appearance.onSelect(RiderAppearance.System) },
                                leading = { DisplayIcon(RiderSettingsIcons.SystemTheme) },
                            )
                        }
                    }
                }
                item(key = "guidance") {
                    RiderSettingsGroup(appText(RiderText.DrivingAccessibilityHeading)) {
                        RiderSettingsToggle(
                            icon = RiderMissionIcons.Map,
                            title = appText(RiderText.AutomaticNightMap),
                            subtitle = appText(RiderText.AutomaticNightMapDetail),
                            checked = navigation.options.automaticNightMap,
                            enabled = true,
                            onChange = { enabled -> navigation.onChange { it.copy(automaticNightMap = enabled) } },
                        )
                        DisplaySettingsDivider()
                        RiderSettingsToggle(
                            icon = RiderSettingsIcons.TextSize,
                            title = appText(RiderText.LargerGuidanceText),
                            subtitle = appText(RiderText.LargerGuidanceTextDetail),
                            checked = navigation.options.largerGuidanceText,
                            enabled = true,
                            onChange = { enabled -> navigation.onChange { it.copy(largerGuidanceText = enabled) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DisplaySettingsDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f))
}

@Composable
private fun DisplayMark(
    fill: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: @Composable () -> Unit,
) {
    Surface(modifier = Modifier.size(34.dp), color = fill, shape = CircleShape) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun DisplayIcon(
    icon: ImageVector,
    fill: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    DisplayMark(fill) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = tint)
    }
}
