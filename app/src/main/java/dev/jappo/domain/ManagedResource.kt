package dev.jappo.domain

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ManagedResource<T : Any>(private val create: () -> T, private val close: (T) -> Unit) {
    private val mutex = Mutex()
    private var instance: T? = null

    suspend fun <R> use(block: suspend (T) -> R): R =
        mutex.withLock {
            val resource = instance ?: create().also { instance = it }
            block(resource)
        }

    suspend fun release() =
        mutex.withLock {
            val resource = instance
            instance = null
            if (resource != null) close(resource)
        }
}
