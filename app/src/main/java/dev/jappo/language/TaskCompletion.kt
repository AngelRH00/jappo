package dev.jappo.language

import com.google.android.gms.tasks.Task
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

suspend fun <T> Task<T>.awaitNativeCompletion(): T {
    val result = withContext(NonCancellable) { await() }
    currentCoroutineContext().ensureActive()
    return result
}
