package dev.orestegabo.sequorider.ui.missions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import org.jetbrains.compose.resources.painterResource
import sequorider.shared.generated.resources.Res
import sequorider.shared.generated.resources.rider_declined_parcel

@Composable
internal fun DeclinedOfferCard(missionType: String?, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    MissionCardSurface(shadow = true) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(
                painter = painterResource(Res.drawable.rider_declined_parcel),
                contentDescription = null,
                modifier = Modifier.widthIn(max = 170.dp).fillMaxWidth().height(136.dp),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    appText(RiderText.OfferDeclinedTitle),
                    modifier = Modifier.semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    appText(RiderText.OfferDeclinedDetail),
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(11.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.75f)),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeclinedOfferFact(RiderText.Status, RiderMissionIcons.Check) {
                        Surface(
                            shape = CircleShape,
                            color = colors.errorContainer,
                            contentColor = colors.onErrorContainer,
                        ) {
                            Text(
                                appText(RiderText.OfferDeclinedStatus),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    if (missionType != null) {
                        DeclinedOfferFact(RiderText.MissionType, RiderMissionIcons.Bolt) {
                            Text(missionType, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.End)
                        }
                    }
                }
            }
            MissionActionButton(
                RiderText.BackToMissions,
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = RiderMissionIcons.Forward,
            )
        }
    }
}

@Composable
private fun DeclinedOfferFact(label: RiderText, icon: ImageVector, value: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val factLabel: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.onSurfaceVariant)
            Text(appText(label), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        if (maxWidth < 224.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                factLabel()
                value()
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                factLabel()
                value()
            }
        }
    }
}
