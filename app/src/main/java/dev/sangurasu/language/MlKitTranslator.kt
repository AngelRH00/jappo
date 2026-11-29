package dev.sangurasu.language

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.atilika.kuromoji.ipadic.Tokenizer
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import dev.sangurasu.domain.Reading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class MlKitTranslator : TranslationProvider {
    override suspend fun modelsReady(target: String): Boolean {
        val installed = RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel::class.java).await().map { it.language }.toSet()
        return TranslateLanguage.JAPANESE in installed && (target == TranslateLanguage.ENGLISH || target in installed)
    }
    override suspend fun download(target: String, wifiOnly: Boolean) {
        val client = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(TranslateLanguage.JAPANESE).setTargetLanguage(target).build())
        try {
            val conditions = DownloadConditions.Builder().apply { if (wifiOnly) requireWifi() }.build()
            client.downloadModelIfNeeded(conditions).await()
        } finally { client.close() }
    }
    override suspend fun deleteModels() {
        val manager = RemoteModelManager.getInstance()
        manager.getDownloadedModels(TranslateRemoteModel::class.java).await().forEach { manager.deleteDownloadedModel(it).await() }
    }
    override suspend fun translate(text: String, target: String): String {
        check(modelsReady(target)) { "Download the translation model first." }
        val client = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(TranslateLanguage.JAPANESE).setTargetLanguage(target).build())
        return try { client.translate(text).await() } finally { client.close() }
    }
}
