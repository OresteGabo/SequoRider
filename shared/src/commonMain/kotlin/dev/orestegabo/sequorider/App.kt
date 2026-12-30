package dev.orestegabo.sequorider

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import dev.orestegabo.sequorider.core.auth.GoogleSignInFailureReason
import dev.orestegabo.sequorider.core.auth.GoogleSignInResult
import dev.orestegabo.sequorider.feature.settings.LocalRiderAppearance
import dev.orestegabo.sequorider.feature.settings.RiderAppearance
import dev.orestegabo.sequorider.feature.settings.RiderAppearanceState
import dev.orestegabo.sequorider.feature.settings.rememberRiderAppearancePreferences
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
    CompositionLocalProvider(LocalRiderAppearance provides appearance) {
        SequoTheme(darkTheme = darkTheme) {
            SequoRiderShell(
                onGoogleSignIn = onGoogleSignIn,
                onGoogleSignOut = onGoogleSignOut,
            )
        }
    }
}
