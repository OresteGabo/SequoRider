package dev.orestegabo.sequorider.feature.auth

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class ReturningRider(val maskedGoogleEmail: String?)

/** A device-local display hint. The caller must still perform ordinary Google sign-in. */
internal class RiderSignInHint(private val storage: RiderSignInHintStorage) {
    suspend fun read(): ReturningRider? = signInHintStorageLock.withLock {
        when (val encoded = trySignInHintStorage { storage.read() }) {
            null -> null
            ReturningWithoutEmail -> ReturningRider(null)
            else -> encoded.takeIf(MaskedEmail::matches)?.let(::ReturningRider)
        }
    }

    /** Call only after an authenticated Google sign-in has been confirmed. */
    suspend fun rememberGoogle(email: String?): ReturningRider {
        val next = ReturningRider(maskRiderGoogleEmail(email))
        signInHintStorageLock.withLock {
            trySignInHintStorage { storage.write(next.maskedGoogleEmail ?: ReturningWithoutEmail) }
        }
        return next
    }
}

@Composable
internal expect fun rememberRiderSignInHint(): RiderSignInHint

internal interface RiderSignInHintStorage {
    suspend fun read(): String?
    suspend fun write(value: String)
}

internal object PreviewRiderSignInHintStorage : RiderSignInHintStorage {
    override suspend fun read(): String? = null
    override suspend fun write(value: String) = Unit
}

private fun maskRiderGoogleEmail(email: String?): String? {
    val address = email?.trim()?.takeIf { value ->
        value.length in 3..254 && value.all { it.code in 33..126 }
    } ?: return null
    val parts = address.split('@', limit = 3)
    if (parts.size != 2) return null
    val local = parts[0]
    val domain = parts[1].lowercase()
    if (!EmailLocal.matches(local) || local.endsWith('.') || ".." in local || !EmailDomain.matches(domain)) return null

    val prefix = local.take(minOf(2, local.length - 1)).takeWhile { it.isLetterOrDigit() }
    val sharedDomain = if (domain == "gmail.com" || domain == "googlemail.com") "@$domain" else ""
    return "$prefix$EmailMask$sharedDomain"
}

private suspend inline fun <T> trySignInHintStorage(block: () -> T): T? = try {
    block()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    // Remembering an optional display hint must never block sign-in.
    null
}

private const val ReturningWithoutEmail = "google"
private const val EmailMask = "•••"
private val signInHintStorageLock = Mutex()
private val EmailLocal = Regex("[A-Za-z0-9][A-Za-z0-9._+\\-]{0,63}")
private val EmailDomain = Regex("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}")
private val MaskedEmail = Regex("[A-Za-z0-9]{0,2}$EmailMask(?:@(?:gmail|googlemail)\\.com)?")
