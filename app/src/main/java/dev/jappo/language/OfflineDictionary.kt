package dev.jappo.language

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import dev.jappo.domain.ManagedResource
import dev.jappo.domain.Reading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OfflineDictionary(private val context: Context) : DictionaryProvider {
    private val database =
        ManagedResource(
            create = {
                val file = context.getDatabasePath("dictionary-v1.sqlite")
                if (!file.exists()) {
                    file.parentFile?.mkdirs()
                    val staging = java.io.File(file.parentFile, "dictionary.tmp")
                    context.assets.open("dictionary.sqlite").use { input ->
                        staging.outputStream().use { input.copyTo(it) }
                    }
                    check(staging.renameTo(file)) { "Cannot install dictionary" }
                }
                SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
            },
            close = { it.close() },
        )

    override suspend fun definition(word: Reading): String =
        withContext(Dispatchers.IO) {
            database.use { connection ->
                val senses = linkedSetOf<String>()
                connection
                    .rawQuery(
                        "SELECT meaning FROM words WHERE term IN (?, ?) LIMIT 12",
                        arrayOf(word.base, word.surface),
                    )
                    .use { while (it.moveToNext()) senses.add(it.getString(0)) }
                senses.joinToString("\n\n").ifEmpty {
                    "No dictionary entry found. Try correcting the text or selecting another word."
                }
            }
        }

    override suspend fun kanji(text: String): String =
        withContext(Dispatchers.IO) {
            database.use { connection ->
                text
                    .toSet()
                    .mapNotNull { character ->
                        connection
                            .rawQuery(
                                "SELECT meaning, readings FROM kanji WHERE literal=?",
                                arrayOf(character.toString()),
                            )
                            .use {
                                if (it.moveToFirst())
                                    "$character — ${it.getString(0)}\n${it.getString(1)}"
                                else null
                            }
                    }
                    .joinToString("\n\n")
                    .ifEmpty { "No kanji entry in this selection." }
            }
        }

    override suspend fun release() = withContext(Dispatchers.IO) { database.release() }
}
