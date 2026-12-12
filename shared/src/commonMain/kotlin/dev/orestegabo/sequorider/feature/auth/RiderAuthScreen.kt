package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequo.design.SequoOutlineButton
import dev.orestegabo.sequo.design.sequoBrandSymbolPainter
import dev.orestegabo.sequorider.core.auth.DevelopmentRiderAccount
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import org.jetbrains.compose.resources.painterResource
import sequorider.shared.generated.resources.Res
import sequorider.shared.generated.resources.onboarding_rider_icon_large
import sequorider.shared.generated.resources.rider_auth_clock
import sequorider.shared.generated.resources.rider_auth_google_icon
import sequorider.shared.generated.resources.rider_auth_lock
import sequorider.shared.generated.resources.rider_auth_package
import sequorider.shared.generated.resources.rider_auth_scan

@Composable
fun RiderAuthScreen(
    isLoading: Boolean,
    errorMessage: String?,
    onLanguageChange: (AppLanguage) -> Unit,
    onGoogleLogin: () -> Unit,
    onLocalDemo: (() -> Unit)?,
    testAccountsAvailable: suspend () -> Boolean = { false },
    onTestAccountLogin: suspend (String, String) -> Unit = { _, _ -> },
    fixtureAccounts: List<DevelopmentRiderAccount> = emptyList(),
    onFixtureLogin: (String) -> Unit = {},
    onRetrySavedSession: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current

    Box(
        modifier = modifier.fillMaxSize().background(
            Brush.verticalGradient(
                colors = listOf(colors.primaryContainer.copy(alpha = 0.86f), colors.background, colors.surfaceContainerLow),
            ),
        ),
    ) {
        RiderAuthBackgroundIcons()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeContentPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SequoDesign.ScreenGutter, vertical = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = sequoBrandSymbolPainter(),
                    contentDescription = appText(RiderText.AppName),
                    modifier = Modifier.size(82.dp),
                    contentScale = ContentScale.Fit,
                )
                RiderLanguageSwitch(language, onLanguageChange)
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(top = SequoDesign.SectionGap),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RiderAuthIllustration()
                    Text(
                        text = appText(RiderText.AuthTitle),
                        modifier = Modifier.semantics { heading() },
                        color = colors.onBackground,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = appText(RiderText.AuthDetail),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    errorMessage?.let {
                        Text(it, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            color = colors.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    onRetrySavedSession?.let { retry ->
                        SequoActionButton(onClick = retry, enabled = !isLoading, modifier = Modifier.fillMaxWidth()) {
                            Text(appText(if (isLoading) RiderText.SigningIn else RiderText.RetrySavedSession))
                        }
                    }
                    RiderGoogleButton(
                        enabled = !isLoading,
                        showProgress = isLoading && onRetrySavedSession == null,
                        onClick = onGoogleLogin,
                    )
                    if (onLocalDemo != null) {
                        TextButton(onClick = onLocalDemo, enabled = !isLoading, modifier = Modifier.fillMaxWidth()) {
                            Text(appText(RiderText.ContinueLocalDemo))
                        }
                    }
                    TestAccountLoginEntry(
                        available = testAccountsAvailable,
                        onSignIn = onTestAccountLogin,
                        french = language == AppLanguage.French,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (fixtureAccounts.isNotEmpty()) {
                        Text(
                            text = appText(RiderText.LocalFixtureAccounts),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = appText(RiderText.LocalFixtureDetail),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        fixtureAccounts.forEach { account ->
                            SequoOutlineButton(
                                onClick = { onFixtureLogin(account.key) },
                                enabled = !isLoading,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(account.label) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderLanguageSwitch(language: AppLanguage, onLanguageChange: (AppLanguage) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val english = language == AppLanguage.English
    val next = if (english) AppLanguage.French else AppLanguage.English
    val nextLabel = appText(if (english) RiderText.French else RiderText.English)
    Surface(
        onClick = { onLanguageChange(next) },
        modifier = Modifier.width(82.dp).height(44.dp).semantics { contentDescription = nextLabel },
        shape = SequoDesign.NavItem,
        color = colors.surface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.68f)),
        tonalElevation = 2.dp,
    ) {
        Box(Modifier.padding(4.dp), contentAlignment = if (english) Alignment.CenterEnd else Alignment.CenterStart) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    RiderLanguageFlag(english = false, alpha = if (english) 0.36f else 1f)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    RiderLanguageFlag(english = true, alpha = if (english) 1f else 0.36f)
                }
            }
            Surface(
                modifier = Modifier.size(36.dp), shape = RoundedCornerShape(12.dp), color = colors.surface,
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.34f)), shadowElevation = 2.dp,
            ) {
                Box(contentAlignment = Alignment.Center) { RiderLanguageFlag(english, alpha = 1f) }
            }
        }
    }
}

@Composable
private fun RiderLanguageFlag(english: Boolean, alpha: Float) {
    Canvas(Modifier.size(width = 22.dp, height = 16.dp).clip(RoundedCornerShape(8.dp))) {
        if (english) {
            val white = Color.White.copy(alpha = alpha)
            val red = Color(0xFFC8102E).copy(alpha = alpha)
            val topRight = Offset(size.width, 0f)
            val bottomLeft = Offset(0f, size.height)
            val bottomRight = Offset(size.width, size.height)
            drawRect(Color(0xFF163B7A).copy(alpha = alpha))
            drawLine(white, Offset.Zero, bottomRight, strokeWidth = 5.dp.toPx())
            drawLine(white, topRight, bottomLeft, strokeWidth = 5.dp.toPx())
            drawLine(red, Offset.Zero, bottomRight, strokeWidth = 2.dp.toPx())
            drawLine(red, topRight, bottomLeft, strokeWidth = 2.dp.toPx())
            val whiteWidth = 5.dp.toPx()
            val redWidth = 2.8.dp.toPx()
            drawRect(white, Offset(center.x - whiteWidth / 2f, 0f), Size(whiteWidth, size.height))
            drawRect(white, Offset(0f, center.y - whiteWidth / 2f), Size(size.width, whiteWidth))
            drawRect(red, Offset(center.x - redWidth / 2f, 0f), Size(redWidth, size.height))
            drawRect(red, Offset(0f, center.y - redWidth / 2f), Size(size.width, redWidth))
        } else {
            val stripe = Size(size.width / 3f, size.height)
            drawRect(Color(0xFF1B3F8B).copy(alpha = alpha), size = stripe)
            drawRect(Color.White.copy(alpha = alpha), Offset(stripe.width, 0f), stripe)
            drawRect(Color(0xFFE23D3D).copy(alpha = alpha), Offset(stripe.width * 2f, 0f), stripe)
        }
    }
}

@Composable
private fun RiderGoogleButton(enabled: Boolean, showProgress: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(8.dp),
        color = colors.surface.copy(alpha = 0.92f),
        contentColor = if (enabled) colors.onSurface else colors.onSurfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.72f)),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        ) {
            if (showProgress) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                Image(
                    painter = painterResource(Res.drawable.rider_auth_google_icon),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = appText(if (showProgress) RiderText.SigningIn else RiderText.ContinueWithGoogle),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun RiderAuthIllustration() {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxWidth().height(166.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(0.74f).height(126.dp).rotate(-8f)
                .background(colors.primary.copy(alpha = 0.09f), RoundedCornerShape(percent = 46)),
        )
        Icon(
            painter = painterResource(Res.drawable.rider_auth_package),
            contentDescription = null,
            tint = colors.tertiary.copy(alpha = 0.58f),
            modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 14.dp).size(28.dp).rotate(-10f),
        )
        Icon(
            painter = painterResource(Res.drawable.rider_auth_clock),
            contentDescription = null,
            tint = colors.primary.copy(alpha = 0.22f),
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 22.dp, top = 12.dp).size(28.dp),
        )
        Image(
            painter = painterResource(Res.drawable.onboarding_rider_icon_large),
            contentDescription = null,
            modifier = Modifier.size(width = 300.dp, height = 166.dp),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun BoxScope.RiderAuthBackgroundIcons() {
    val colors = MaterialTheme.colorScheme
    Icon(
        painter = painterResource(Res.drawable.rider_auth_package),
        contentDescription = null,
        tint = colors.primary.copy(alpha = 0.11f),
        modifier = Modifier.align(Alignment.TopEnd).offset(x = 28.dp, y = 88.dp).rotate(14f).size(132.dp),
    )
    Icon(
        painter = painterResource(Res.drawable.rider_auth_scan),
        contentDescription = null,
        tint = colors.tertiary.copy(alpha = 0.13f),
        modifier = Modifier.align(Alignment.CenterStart).offset(x = (-26).dp, y = (-40).dp).rotate(-12f).size(92.dp),
    )
    Icon(
        painter = painterResource(Res.drawable.rider_auth_lock),
        contentDescription = null,
        tint = colors.primary.copy(alpha = 0.08f),
        modifier = Modifier.align(Alignment.BottomEnd).offset(x = 30.dp, y = (-130).dp).rotate(-10f).size(116.dp),
    )
}
