package dev.jappo.domain

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class ManagedResourceTest {
    @Test
    fun releaseDoesNotInitializeAndRepeatedReleaseIsSafe() = runBlocking {
        var opened = 0
        var closed = 0
        val resource = ManagedResource({ ++opened }, { closed++ })
        resource.release()
        assertEquals(0, opened)
        resource.use { assertEquals(1, it) }
        resource.use { assertEquals(1, it) }
        resource.release()
        resource.release()
        assertEquals(1, closed)
        resource.use { assertEquals(2, it) }
        resource.release()
        assertEquals(2, closed)
    }

    @Test
    fun waitsForNonCancellableNativeWorkBeforeRelease() = runBlocking {
        val finishNative = CompletableDeferred<Unit>()
        var closed = false
        val resource = ManagedResource({ Any() }, { closed = true })
        val work =
            launch(start = CoroutineStart.UNDISPATCHED) {
                resource.use { withContext(NonCancellable) { finishNative.await() } }
            }
        work.cancel()
        val releasing = launch(start = CoroutineStart.UNDISPATCHED) { resource.release() }
        assertFalse(closed)
        finishNative.complete(Unit)
        work.join()
        releasing.join()
        assertTrue(closed)
    }

    @Test
    fun closesExactlyOncePerCycleAcrossRepeatedSessions() = runBlocking {
        var opened = 0
        var closed = 0
        val resource = ManagedResource({ ++opened }, { closed++ })
        repeat(100) {
            resource.use {}
            resource.release()
        }
        assertEquals(100, opened)
        assertEquals(opened, closed)
    }
}
