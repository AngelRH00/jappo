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

class KuromojiAnalyzer : JapaneseAnalyzer {
    private val tokenizer by lazy { Tokenizer() }
    override suspend fun readings(text: String): List<Reading> = withContext(Dispatchers.Default) {
        tokenizer.tokenize(text).filter { it.surface.isNotBlank() }.map {
            Reading(it.surface, it.baseForm.takeUnless { value -> value == "*" } ?: it.surface,
                it.reading.takeUnless { value -> value == "*" } ?: it.surface)
        }
    }
}
