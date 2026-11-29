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

class OfflineDictionary(private val context: Context) : DictionaryProvider {
    private val database by lazy {
        val file = context.getDatabasePath("dictionary-v1.sqlite")
        if (!file.exists()) {
            file.parentFile?.mkdirs()
            val staging = java.io.File(file.parentFile, "dictionary.tmp")
            context.assets.open("dictionary.sqlite").use { input -> staging.outputStream().use { input.copyTo(it) } }
            check(staging.renameTo(file)) { "Cannot install dictionary" }
        }
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
    }
    override suspend fun definition(word: Reading): String = withContext(Dispatchers.IO) {
        val senses = linkedSetOf<String>()
        database.rawQuery("SELECT meaning FROM words WHERE term IN (?, ?) LIMIT 12", arrayOf(word.base, word.surface)).use {
            while (it.moveToNext()) senses.add(it.getString(0))
        }
        senses.joinToString("\n\n").ifEmpty { "No dictionary entry found. Try correcting the text or selecting another word." }
    }
    override suspend fun kanji(text: String): String = withContext(Dispatchers.IO) {
        text.toSet().mapNotNull { character ->
            database.rawQuery("SELECT meaning, readings FROM kanji WHERE literal=?", arrayOf(character.toString())).use {
                if (it.moveToFirst()) "$character — ${it.getString(0)}\n${it.getString(1)}" else null
            }
        }.joinToString("\n\n").ifEmpty { "No kanji entry in this selection." }
    }
}
