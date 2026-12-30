package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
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
import sequorider.shared.generated.resources.rider_auth_apple_icon
import sequorider.shared.generated.resources.rider_auth_courier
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
    onOpenOfflinePilot: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current

    Box(
        modifier = modifier.fillMaxSize().background(
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to colors.primaryContainer.copy(alpha = 0.60f),
                    0.48f to colors.background,
                    1f to colors.surfaceContainerLow,
                ),
            ),
        ),
    ) {
        RiderAuthBackgroundIcons()
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().safeContentPadding().imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val viewportHeight = maxHeight
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = viewportHeight)
                    .padding(horizontal = SequoDesign.ScreenGutter, vertical = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = sequoBrandSymbolPainter(),
                            contentDescription = null,
                            modifier = Modifier.size(52.dp),
                            contentScale = ContentScale.Fit,
                        )
                        Text(
                            text = appText(RiderText.AppName),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                        )
                    }
                    RiderLanguageSwitch(language, onLanguageChange)
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    RiderAuthIntro()
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        errorMessage?.let { message ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                                color = colors.errorContainer,
                                contentColor = colors.onErrorContainer,
                            ) {
                                Text(
                                    text = message,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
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
                        RiderAppleComingSoonButton()
                        TestAccountLoginEntry(
                            available = testAccountsAvailable,
                            onSignIn = onTestAccountLogin,
                            french = language == AppLanguage.French,
                            interactionEnabled = !isLoading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (onLocalDemo != null) {
                            TextButton(onClick = onLocalDemo, enabled = !isLoading, modifier = Modifier.fillMaxWidth()) {
                                Icon(
                                    painter = painterResource(Res.drawable.rider_auth_package),
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 8.dp).size(24.dp),
                                )
                                Text(appText(RiderText.ContinueLocalDemo))
                            }
                        }
                        if (onOpenOfflinePilot != null) {
                            TextButton(onClick = onOpenOfflinePilot, modifier = Modifier.fillMaxWidth()) {
                                Text(appText(RiderText.OfflineRoutePilot))
                            }
                        }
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

                RiderAuthLegalLinks(language, Modifier.fillMaxWidth().padding(top = 12.dp))
            }
        }
    }
}

@Composable
private fun RiderAuthIntro() {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(
            painter = painterResource(Res.drawable.rider_auth_courier),
            contentDescription = null,
            modifier = Modifier.align(Alignment.CenterHorizontally)
                .widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1.58f),
            contentScale = ContentScale.Fit,
        )
        Text(
            text = appText(RiderText.AuthTitle),
            modifier = Modifier.semantics { heading() },
            color = colors.onBackground,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = appText(RiderText.AuthDetail),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun RiderAuthLegalLinks(language: AppLanguage, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val french = language == AppLanguage.French
    var linkUnavailable by remember { mutableStateOf(false) }
    fun openPolicy(path: String) {
        linkUnavailable = runCatching { uriHandler.openUri("https://www.sequoservice.com$path") }.isFailure
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { openPolicy(if (french) "/confidentialite" else "/en/privacy") }) {
                Text(appText(RiderText.AuthPrivacy))
            }
            TextButton(onClick = { openPolicy(if (french) "/conditions" else "/en/terms") }) {
                Text(appText(RiderText.AuthTerms))
            }
        }
        if (linkUnavailable) {
            Text(
                text = appText(RiderText.AuthLegalLinkUnavailable),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
internal fun RiderLanguageSwitch(language: AppLanguage, onLanguageChange: (AppLanguage) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val groupLabel = appText(RiderText.Language)
    Surface(
        modifier = Modifier.semantics { contentDescription = groupLabel },
        shape = SequoDesign.NavItem,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(Modifier.selectableGroup().padding(3.dp)) {
            listOf(AppLanguage.French, AppLanguage.English).forEach { option ->
                val selected = option == language
                val english = option == AppLanguage.English
                val label = appText(if (english) RiderText.English else RiderText.French)
                Surface(
                    selected = selected,
                    onClick = { onLanguageChange(option) },
                    modifier = Modifier.size(44.dp).semantics { contentDescription = label },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) colors.surfaceContainerHigh else Color.Transparent,
                    border = if (selected) BorderStroke(1.dp, colors.outline) else null,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        RiderLanguageFlag(english, alpha = if (selected) 1f else 0.48f)
                    }
                }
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
        shape = RoundedCornerShape(12.dp),
        color = colors.surface,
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
private fun RiderAppleComingSoonButton() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                disabled()
            },
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.72f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        ) {
            Icon(
                painter = painterResource(Res.drawable.rider_auth_apple_icon),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = appText(RiderText.ContinueWithApple),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = appText(RiderText.AuthComingSoon),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.RiderAuthBackgroundIcons() {
    val colors = MaterialTheme.colorScheme
    Icon(
        painter = painterResource(Res.drawable.rider_auth_package),
        contentDescription = null,
        tint = colors.primary.copy(alpha = 0.08f),
        modifier = Modifier.align(Alignment.TopEnd).offset(x = 28.dp, y = 88.dp).rotate(14f).size(132.dp),
    )
    Icon(
        painter = painterResource(Res.drawable.rider_auth_scan),
        contentDescription = null,
        tint = colors.tertiary.copy(alpha = 0.10f),
        modifier = Modifier.align(Alignment.CenterStart).offset(x = (-26).dp, y = (-40).dp).rotate(-12f).size(92.dp),
    )
    Icon(
        painter = painterResource(Res.drawable.rider_auth_lock),
        contentDescription = null,
        tint = colors.primary.copy(alpha = 0.08f),
        modifier = Modifier.align(Alignment.BottomEnd).offset(x = 30.dp, y = (-130).dp).rotate(-10f).size(116.dp),
    )
}
