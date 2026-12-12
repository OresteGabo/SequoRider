package dev.orestegabo.sequorider.ui.missions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import sequorider.shared.generated.resources.Res
import sequorider.shared.generated.resources.rider_connection_scooter
import sequorider.shared.generated.resources.rider_empty_offers
import sequorider.shared.generated.resources.rider_unavailable_parcel

@Composable
internal fun EmptyMissionOffers(searching: Boolean) {
    val colors = MaterialTheme.colorScheme
    MissionCardSurface(shadow = true) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 21.dp, vertical = 23.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MissionStateArtwork(Res.drawable.rider_empty_offers, 171.dp)
            Text(
                appText(RiderText.MissionOffersEmpty),
                modifier = Modifier.semantics { heading() },
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineSmall,
            )
            if (searching) {
                Text(
                    appText(RiderText.MissionOffersEmptyDetail),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Surface(
                    shape = CircleShape,
                    color = colors.primaryContainer.copy(alpha = 0.67f),
                    contentColor = colors.onPrimaryContainer,
                ) {
                    Row(
                        Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MissionSearchMark(colors.primary, size = 12.dp)
                        Text(
                            appText(RiderText.MissionOffersSearching),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MissionSearchMark(color: Color, size: Dp) {
    Box(Modifier.size(size).background(color.copy(alpha = 0.15f), CircleShape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size * 0.77f).background(color.copy(alpha = 0.25f), CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(size * 0.53f).background(color, CircleShape))
        }
    }
}

@Composable
internal fun MissionConnectionBanner(isLoading: Boolean, hasCachedActiveWork: Boolean, onRetry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.errorContainer.copy(alpha = 0.40f),
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.24f)),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 296.dp * LocalDensity.current.fontScale) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MissionConnectionExplanation(Modifier.fillMaxWidth())
                        MissionStateArtwork(Res.drawable.rider_connection_scooter, 86.dp, Modifier.align(Alignment.CenterHorizontally))
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MissionConnectionExplanation(Modifier.weight(1f))
                        MissionStateArtwork(Res.drawable.rider_connection_scooter, 94.dp)
                    }
                }
            }
            if (hasCachedActiveWork) {
                Text(
                    appText(RiderText.LastConfirmedMissions),
                    modifier = Modifier.padding(start = 29.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            MissionRetryButton(isLoading, onRetry, Modifier.padding(start = 29.dp))
        }
    }
}

@Composable
private fun MissionConnectionExplanation(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Icon(
            RiderMissionIcons.Warning,
            contentDescription = null,
            modifier = Modifier.padding(top = 2.dp).size(20.dp),
            tint = colors.error,
        )
        Column(
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                appText(RiderText.WorkAvailabilityUnknown),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                appText(RiderText.MissionConnectionDetail),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onErrorContainer,
            )
        }
    }
}

@Composable
internal fun UnavailableMissionsState(isLoading: Boolean, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        MissionStateArtwork(Res.drawable.rider_unavailable_parcel, 103.dp)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                appText(RiderText.MissionsUnavailableTitle),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                appText(RiderText.MissionsUnavailableDetail),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
        MissionRetryButton(isLoading, onRetry)
    }
}

@Composable
private fun MissionStateArtwork(image: DrawableResource, size: Dp, modifier: Modifier = Modifier) {
    Image(painterResource(image), contentDescription = null, modifier = modifier.size(size))
}

@Composable
private fun MissionRetryButton(isLoading: Boolean, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    MissionActionButton(
        RiderText.Retry,
        onClick = onRetry,
        modifier = modifier,
        enabled = !isLoading,
        icon = RiderSettingsIcons.Refresh,
    )
}
