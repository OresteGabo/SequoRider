package dev.orestegabo.sequorider

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.orestegabo.sequorider.core.auth.GoogleSignInFailureReason
import dev.orestegabo.sequorider.core.auth.GoogleSignInResult
import dev.orestegabo.sequorider.feature.settings.LocalRiderAppearance
import dev.orestegabo.sequorider.feature.settings.LocalRiderNavigation
import dev.orestegabo.sequorider.feature.settings.RiderAppearance
import dev.orestegabo.sequorider.feature.settings.RiderAppearanceState
import dev.orestegabo.sequorider.feature.settings.RiderNavigationState
import dev.orestegabo.sequorider.feature.settings.rememberRiderAppearancePreferences
import dev.orestegabo.sequorider.feature.settings.rememberRiderNavigationPreferences
import dev.orestegabo.sequorider.theme.SequoTheme
import dev.orestegabo.sequorider.ui.app.SequoRiderShell

@Composable
@Preview
fun App(
    onGoogleSignIn: suspend () -> GoogleSignInResult = {
        GoogleSignInResult.Failure(GoogleSignInFailureReason.NotConfigured)
    },
    onGoogleSignOut: suspend () -> Unit = {},
    onAppearanceChanged: (RiderAppearance, Boolean) -> Unit = { _, _ -> },
) {
    val preferences = rememberRiderAppearancePreferences()
    var selectedAppearance by remember(preferences) { mutableStateOf(preferences.load()) }
    val darkTheme = when (selectedAppearance) {
        RiderAppearance.System -> isSystemInDarkTheme()
        RiderAppearance.Light -> false
        RiderAppearance.Dark -> true
    }
    LaunchedEffect(selectedAppearance, darkTheme) {
        onAppearanceChanged(selectedAppearance, darkTheme)
    }
    val appearance = RiderAppearanceState(selectedAppearance) { selection ->
        preferences.save(selection)
        selectedAppearance = selection
    }
    val navigationPreferences = rememberRiderNavigationPreferences()
    var navigationOptions by remember(navigationPreferences) { mutableStateOf(navigationPreferences.load()) }
    val navigation = RiderNavigationState(navigationOptions) { update ->
        val options = update(navigationOptions)
        navigationPreferences.save(options)
        navigationOptions = options
    }
    CompositionLocalProvider(
        LocalRiderAppearance provides appearance,
        LocalRiderNavigation provides navigation,
    ) {
        SequoTheme(darkTheme = darkTheme) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                SequoRiderShell(
                    onGoogleSignIn = onGoogleSignIn,
                    onGoogleSignOut = onGoogleSignOut,
                )
            }
        }
    }
}
