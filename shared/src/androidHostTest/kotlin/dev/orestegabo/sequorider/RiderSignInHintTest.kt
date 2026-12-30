package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.feature.auth.ReturningRider
import dev.orestegabo.sequorider.feature.auth.RiderSignInHint
import dev.orestegabo.sequorider.feature.auth.RiderSignInHintStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class RiderSignInHintTest {
    @Test
    fun keepsOnlyTheLatestAlreadyMaskedHintAcrossReads() = runBlocking<Unit> {
        val storage = HintStorage()
        val hint = RiderSignInHint(storage)
        assertNull(hint.read())
        assertEquals(ReturningRider("sa•••@gmail.com"), hint.rememberGoogle("sample.member+work@Gmail.com"))
        assertEquals("sa•••@gmail.com", storage.value)
        assertEquals(ReturningRider("sa•••@gmail.com"), RiderSignInHint(storage).read())
        assertEquals(ReturningRider("pr•••"), hint.rememberGoogle("private.employee@example.com"))
        assertEquals("pr•••", storage.value)
        assertEquals(ReturningRider("pr•••"), hint.read())
    }

    @Test
    fun masksAtLeastOneLocalCharacterAndDistinguishesMissingVerifiedEmailFromNoRecord() = runBlocking<Unit> {
        val storage = HintStorage()
        val hint = RiderSignInHint(storage)
        assertEquals(ReturningRider("•••@googlemail.com"), hint.rememberGoogle("q@googlemail.com"))
        assertEquals(ReturningRider("q•••@gmail.com"), hint.rememberGoogle("qr@gmail.com"))
        assertEquals(ReturningRider("q•••@gmail.com"), hint.rememberGoogle("q+private@gmail.com"))
        assertEquals(ReturningRider(null), hint.rememberGoogle(null))
        assertEquals(ReturningRider(null), RiderSignInHint(storage).read())
        for (invalid in listOf("sample", "sample@@gmail.com", "red..acted@gmail.com", "sample@gmail.com.evil-", "\u202esample@gmail.com")) {
            assertEquals(ReturningRider(null), hint.rememberGoogle(invalid))
        }
        assertEquals("google", storage.value)
    }

    @Test
    fun rejectsFullEmailsAndUnexpectedStoredShapes() = runBlocking<Unit> {
        val storage = HintStorage()
        val hint = RiderSignInHint(storage)
        for (stored in listOf("sample@gmail.com", "sam•••@gmail.com", "sa•••@example.com", "sa•••@gmail.com\n", "provider=google")) {
            storage.value = stored
            assertNull(hint.read())
        }
    }

    @Test
    fun optionalStorageFailureDoesNotBreakAuthAndCancellationStillPropagates() = runBlocking<Unit> {
        val failure = RiderSignInHint(object : RiderSignInHintStorage {
            override suspend fun read(): String? = error("Unavailable")
            override suspend fun write(value: String) = error("Unavailable")
        })
        assertNull(failure.read())
        assertEquals(ReturningRider("sa•••@gmail.com"), failure.rememberGoogle("sample@gmail.com"))

        val cancelled = RiderSignInHint(object : RiderSignInHintStorage {
            override suspend fun read(): String? = throw CancellationException()
            override suspend fun write(value: String) = throw CancellationException()
        })
        assertFailsWith<CancellationException> { cancelled.read() }
        assertFailsWith<CancellationException> { cancelled.rememberGoogle(null) }
    }

    private class HintStorage(var value: String? = null) : RiderSignInHintStorage {
        override suspend fun read(): String? = value
        override suspend fun write(value: String) {
            this.value = value
        }
    }
}
