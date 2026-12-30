package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequo.design.sequoBrandSymbolPainter
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderSupportDialog
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.navigation.RiderBackHandler
import org.jetbrains.compose.resources.painterResource
import sequorider.shared.generated.resources.Res
import sequorider.shared.generated.resources.rider_auth_apple_icon
import sequorider.shared.generated.resources.rider_auth_google_icon

@Composable
internal fun RiderReturningAuthScreen(
    lastSignInEmailHint: String?,
    language: AppLanguage,
    isLoading: Boolean,
    showGoogleProgress: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onGoogleLogin: () -> Unit,
    onOpenIntro: () -> Unit,
    authFeedback: @Composable () -> Unit,
    alternateSignIn: @Composable () -> Unit,
    legalLinks: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var supportOpen by remember { mutableStateOf(false) }
    RiderBackHandler(enabled = !supportOpen) { if (!isLoading) onOpenIntro() }
    Column(
        modifier.fillMaxSize().background(colors.background).safeContentPadding().imePadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onOpenIntro, enabled = !isLoading) {
                Icon(riderChevronBackIcon, contentDescription = appText(RiderText.ReturningRiderBack))
            }
            RiderLanguageSwitch(language, onLanguageChange)
        }
        HorizontalDivider(color = colors.outlineVariant)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val viewport = maxHeight
            val wideSpacing = viewport >= 510.dp && LocalDensity.current.fontScale <= 1.15f
            Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .heightIn(min = viewport).padding(
                        horizontal = SequoDesign.ScreenGutter,
                        vertical = if (wideSpacing) 24.dp else 15.dp,
                    ),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Image(
                            painter = sequoBrandSymbolPainter(),
                            contentDescription = null,
                            modifier = Modifier.size(46.dp),
                            contentScale = ContentScale.Fit,
                        )
                        Text(
                            appText(RiderText.AppName),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                        )
                    }
                    Spacer(Modifier.height(if (wideSpacing) 28.dp else 19.dp))
                    Text(
                        appText(RiderText.ReturningRiderTitle),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        appText(RiderText.ReturningRiderDetail),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(if (wideSpacing) 27.dp else 20.dp))
                    Text(
                        appText(RiderText.ReturningRiderSignInWith).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        authFeedback()
                        ReturningGoogleSignIn(lastSignInEmailHint, enabled = !isLoading, showProgress = showGoogleProgress, onClick = onGoogleLogin)
                        ReturningAppleSignIn()
                    }
                    Spacer(Modifier.height(if (wideSpacing) 14.dp else 8.dp))
                    TextButton(onClick = { supportOpen = true }) {
                        Text(appText(RiderText.ReturningRiderGetHelp), textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(if (wideSpacing) 20.dp else 12.dp))
                }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    HorizontalDivider(color = colors.outlineVariant)
                    Spacer(Modifier.height(9.dp))
                    alternateSignIn()
                    TextButton(onClick = onOpenIntro, enabled = !isLoading, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            appText(RiderText.ReturningRiderOpenIntro),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    legalLinks()
                }
            }
        }
    }
    if (supportOpen) RiderSupportDialog(onClose = { supportOpen = false })
}

@Composable
private fun ReturningGoogleSignIn(
    maskedEmail: String?,
    enabled: Boolean,
    showProgress: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val inlineBadge = maxWidth >= 270.dp && LocalDensity.current.fontScale < 1.4f
        val title = appText(RiderText.ContinueWithGoogle)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            if (maskedEmail != null && !inlineBadge) ReturningSignInBadge(Modifier.padding(end = 11.dp, bottom = 4.dp))
            Box(Modifier.fillMaxWidth().padding(top = if (maskedEmail != null && inlineBadge) 7.dp else 0.dp)) {
                Surface(
                    onClick = onClick,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(11.dp),
                    color = colors.surface,
                    contentColor = if (enabled) colors.onSurface else colors.onSurfaceVariant,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showProgress) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        else Image(
                            painter = painterResource(Res.drawable.rider_auth_google_icon),
                            contentDescription = title.takeIf { maskedEmail != null },
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            if (showProgress) appText(RiderText.SigningIn) else maskedEmail ?: title,
                            style = style.bodyMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (maskedEmail != null && inlineBadge) {
                    ReturningSignInBadge(Modifier.align(Alignment.TopEnd).padding(end = 14.dp).offset(y = (-8).dp))
                }
            }
        }
    }
}

@Composable
private fun ReturningSignInBadge(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
        Text(
            appText(RiderText.ReturningRiderLastSignIn),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ReturningAppleSignIn() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics(mergeDescendants = true) {
            role = Role.Button
            disabled()
        },
        shape = RoundedCornerShape(11.dp),
        color = colors.surface,
        contentColor = colors.onSurfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(Res.drawable.rider_auth_apple_icon), contentDescription = null, modifier = Modifier.size(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(appText(RiderText.ContinueWithApple), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Text(appText(RiderText.AuthComingSoon), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
