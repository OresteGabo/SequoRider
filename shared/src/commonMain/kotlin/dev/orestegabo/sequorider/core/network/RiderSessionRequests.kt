package dev.orestegabo.sequorider.core.network

import dev.orestegabo.sequorider.core.auth.AuthApiException
import dev.orestegabo.sequorider.core.auth.AuthUserMessage
import io.ktor.client.HttpClient
import io.ktor.client.call.HttpClientCall
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.plugin
import io.ktor.client.request.bearerAuth
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

internal class RiderRequestSession(
    val accessToken: suspend () -> String?,
    val refreshAfterUnauthorized: suspend (String) -> String?,
    val isCurrent: suspend () -> Boolean,
)

/** The session was restored, but the rejected write must be explicitly retried. */
internal class RiderActionNeedsRetryException : Exception("The rider session was renewed. Retry the action.")

internal fun HttpClient.withRiderSession(
    session: RiderRequestSession,
    baseUrl: String = NetworkConfig.BaseUrl,
): HttpClient = apply {
    val origin = Url(baseUrl)
    plugin(HttpSend).intercept { request ->
        val target = request.url.build()
        require(target.protocol == origin.protocol && target.host.equals(origin.host, ignoreCase = true) &&
            target.port == origin.port) { "Rider credentials require the configured API origin." }

        val token = session.accessToken() ?: throw AuthApiException(401, AuthUserMessage.SessionRestoreFailed)
        request.headers.remove(HttpHeaders.Authorization)
        request.bearerAuth(token)
        val firstCall = execute(request)
        if (firstCall.response.status != HttpStatusCode.Unauthorized) return@intercept firstCall.inWorkspace(session)

        firstCall.cancel()
        val refreshed = session.refreshAfterUnauthorized(token)
        coroutineContext.ensureActive()
        if (refreshed == null || refreshed == token) throw AuthApiException(401, AuthUserMessage.SessionRestoreFailed)

        if (request.method != HttpMethod.Get) {
            throw RiderActionNeedsRetryException()
        }
        request.headers.remove(HttpHeaders.Authorization)
        request.bearerAuth(refreshed)
        execute(request).inWorkspace(session)
    }
}

private suspend fun HttpClientCall.inWorkspace(session: RiderRequestSession): HttpClientCall {
    if (session.isCurrent()) return this
    cancel()
    throw CancellationException("The rider workspace ended before the request completed.")
}
