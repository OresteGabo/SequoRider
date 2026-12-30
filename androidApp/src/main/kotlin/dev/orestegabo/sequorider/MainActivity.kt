package dev.orestegabo.sequorider

import android.app.Activity
import android.os.Bundle
import android.util.Base64
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.core.view.WindowCompat
import androidx.compose.ui.tooling.preview.Preview
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import dev.orestegabo.sequorider.core.auth.GoogleSignInFailureReason
import dev.orestegabo.sequorider.core.auth.GoogleSignInResult
import dev.orestegabo.sequorider.core.network.NetworkConfig
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.SecureRandom
import kotlin.coroutines.resume

private const val GoogleSignInTag = "SequoRiderGoogleSignIn"

class MainActivity : ComponentActivity() {
    private val credentialManager by lazy { CredentialManager.create(this) }
    private val secureRandom = SecureRandom()
    private var legacyGoogleSignInContinuation: CancellableContinuation<GoogleSignInResult>? = null
    private val legacyGoogleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        completeLegacyGoogleSignIn(result)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            App(
                onGoogleSignIn = ::signInWithGoogle,
                onGoogleSignOut = {
                    try {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        Log.w(GoogleSignInTag, "Could not clear Google credential state.")
                    }
                },
                onAppearanceChanged = { _, darkTheme ->
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !darkTheme
                        isAppearanceLightNavigationBars = !darkTheme
                    }
                },
            )
        }
    }

    private suspend fun signInWithGoogle(): GoogleSignInResult {
        val clientResource = if (NetworkConfig.Environment == "STAGING") {
            R.string.google_staging_server_client_id
        } else {
            R.string.google_server_client_id
        }
        val serverClientId = getString(clientResource)
        if (serverClientId.isBlank()) {
            return GoogleSignInResult.Failure(GoogleSignInFailureReason.NotConfigured)
        }

        val googleIdOption = GetSignInWithGoogleOption.Builder(serverClientId)
            .setNonce(generateGoogleSignInNonce())
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val result = credentialManager.getCredential(
                context = this,
                request = request,
            )
            val credential = result.credential

            if (
                credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                if (googleCredential.idToken.isBlank()) {
                    Log.w(GoogleSignInTag, "Google credential did not include an ID token.")
                    return GoogleSignInResult.Failure(GoogleSignInFailureReason.Unavailable)
                }
                GoogleSignInResult.Success(
                    idToken = googleCredential.idToken,
                    displayName = googleCredential.displayName,
                    email = googleCredential.id,
                )
            } else {
                Log.w(GoogleSignInTag, "Google returned an unsupported credential type.")
                GoogleSignInResult.Failure(GoogleSignInFailureReason.Failed)
            }
        } catch (error: GetCredentialCancellationException) {
            if (error.message?.contains("Account reauth failed", ignoreCase = true) == true) {
                Log.w(GoogleSignInTag, "Retrying Google sign-in with Play Services fallback.")
                signInWithLegacyGoogleClient(serverClientId)
            } else {
                GoogleSignInResult.Cancelled
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: GoogleIdTokenParsingException) {
            Log.e(GoogleSignInTag, "Google returned an invalid ID token credential.")
            GoogleSignInResult.Failure(GoogleSignInFailureReason.Failed)
        } catch (_: GetCredentialException) {
            Log.e(GoogleSignInTag, "Credential Manager failed.")
            GoogleSignInResult.Failure(GoogleSignInFailureReason.Failed)
        } catch (_: IllegalArgumentException) {
            Log.e(GoogleSignInTag, "Google sign-in response was invalid.")
            GoogleSignInResult.Failure(GoogleSignInFailureReason.Failed)
        } catch (_: Exception) {
            Log.e(GoogleSignInTag, "Unexpected Google sign-in failure.")
            GoogleSignInResult.Failure(GoogleSignInFailureReason.Failed)
        }
    }

    private suspend fun signInWithLegacyGoogleClient(serverClientId: String): GoogleSignInResult =
        suspendCancellableCoroutine { continuation ->
            if (legacyGoogleSignInContinuation != null) {
                continuation.resume(GoogleSignInResult.Failure(GoogleSignInFailureReason.InProgress))
                return@suspendCancellableCoroutine
            }

            val googleSignInOptions = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(serverClientId)
                .requestEmail()
                .requestProfile()
                .build()
            val googleSignInClient = GoogleSignIn.getClient(this, googleSignInOptions)

            continuation.invokeOnCancellation {
                if (legacyGoogleSignInContinuation === continuation) {
                    legacyGoogleSignInContinuation = null
                }
            }

            googleSignInClient.signOut().addOnCompleteListener {
                if (!continuation.isActive) return@addOnCompleteListener
                legacyGoogleSignInContinuation = continuation
                try {
                    legacyGoogleSignInLauncher.launch(googleSignInClient.signInIntent)
                } catch (cancelled: CancellationException) {
                    continuation.cancel(cancelled)
                } catch (_: Exception) {
                    if (legacyGoogleSignInContinuation === continuation) {
                        legacyGoogleSignInContinuation = null
                    }
                    Log.e(GoogleSignInTag, "Could not launch Play Services Google sign-in fallback.")
                    continuation.resume(GoogleSignInResult.Failure(GoogleSignInFailureReason.Failed))
                }
            }
        }

    private fun completeLegacyGoogleSignIn(result: ActivityResult) {
        val continuation = legacyGoogleSignInContinuation ?: return
        legacyGoogleSignInContinuation = null
        if (!continuation.isActive) return
        if (result.resultCode == Activity.RESULT_CANCELED && result.data == null) {
            continuation.resume(GoogleSignInResult.Cancelled)
            return
        }

        val account = try {
            GoogleSignIn.getSignedInAccountFromIntent(result.data).getResult(ApiException::class.java)
        } catch (error: ApiException) {
            if (error.statusCode == GoogleSignInStatusCodes.SIGN_IN_CANCELLED) {
                continuation.resume(GoogleSignInResult.Cancelled)
            } else {
                Log.e(GoogleSignInTag, "Play Services Google sign-in failed.")
                continuation.resume(GoogleSignInResult.Failure(GoogleSignInFailureReason.Failed))
            }
            return
        } catch (cancelled: CancellationException) {
            continuation.cancel(cancelled)
            return
        } catch (_: Exception) {
            Log.e(GoogleSignInTag, "Play Services Google sign-in failed.")
            continuation.resume(GoogleSignInResult.Failure(GoogleSignInFailureReason.Failed))
            return
        }

        val idToken = account.idToken
        if (idToken.isNullOrBlank()) {
            Log.w(GoogleSignInTag, "Play Services Google sign-in did not return an ID token.")
            continuation.resume(GoogleSignInResult.Failure(GoogleSignInFailureReason.Unavailable))
            return
        }

        continuation.resume(
            GoogleSignInResult.Success(
                idToken = idToken,
                displayName = account.displayName,
                email = account.email,
            ),
        )
    }

    private fun generateGoogleSignInNonce(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
