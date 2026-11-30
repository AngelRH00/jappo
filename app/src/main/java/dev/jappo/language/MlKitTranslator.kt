package dev.jappo.language

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import dev.jappo.domain.ManagedResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class MlKitTranslator : TranslationProvider {
    private class Session {
        var target: String? = null
        var client: Translator? = null
        val cache =
            object : LinkedHashMap<String, String>(32, 0.75f, true) {
                override fun removeEldestEntry(
                    eldest: MutableMap.MutableEntry<String, String>
                ): Boolean = size > 32
            }

        fun close() {
            client?.close()
            client = null
            target = null
            cache.clear()
        }
    }

    private val session = ManagedResource({ Session() }, { it.close() })

    private fun newClient(target: String): Translator =
        Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.JAPANESE)
                .setTargetLanguage(target)
                .build()
        )

    override suspend fun modelsReady(target: String): Boolean {
        val installed =
            RemoteModelManager.getInstance()
                .getDownloadedModels(TranslateRemoteModel::class.java)
                .await()
                .map { it.language }
                .toSet()
        return TranslateLanguage.JAPANESE in installed &&
            (target == TranslateLanguage.ENGLISH || target in installed)
    }

    override suspend fun download(target: String, wifiOnly: Boolean) {
        val client = newClient(target)
        try {
            val conditions =
                DownloadConditions.Builder().apply { if (wifiOnly) requireWifi() }.build()
            client.downloadModelIfNeeded(conditions).await()
        } finally {
            client.close()
        }
    }

    override suspend fun deleteModels() =
        session.use { active ->
            active.close()
            val manager = RemoteModelManager.getInstance()
            manager.getDownloadedModels(TranslateRemoteModel::class.java).await().forEach {
                manager.deleteDownloadedModel(it).await()
            }
        }

    override suspend fun translate(text: String, target: String): String =
        session.use { active ->
            if (active.target != target) {
                active.close()
                check(modelsReady(target)) {
                    "Download the offline translation model in Settings first."
                }
                active.client = newClient(target)
                active.target = target
            }
            active.cache[text]
                ?: active.client!!.translate(text).awaitNativeCompletion().also { result ->
                    if (text.length <= 2000 && result.length <= 4000) active.cache[text] = result
                }
        }

    override suspend fun release() = withContext(Dispatchers.Default) { session.release() }
}
