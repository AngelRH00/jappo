package dev.jappo.language

import android.content.Context
import dev.jappo.domain.Reading

interface Releasable {
    suspend fun release()
}

interface JapaneseAnalyzer : Releasable {
    suspend fun readings(text: String): List<Reading>
}

interface DictionaryProvider : Releasable {
    suspend fun definition(word: Reading): String

    suspend fun kanji(text: String): String
}

interface TranslationProvider : Releasable {
    suspend fun modelsReady(target: String): Boolean

    suspend fun download(target: String, wifiOnly: Boolean)

    suspend fun deleteModels()

    suspend fun translate(text: String, target: String): String
}

class LanguageEngine(
    context: Context,
    private val analyzer: JapaneseAnalyzer = KuromojiAnalyzer(),
    private val dictionary: DictionaryProvider = OfflineDictionary(context),
    private val translator: TranslationProvider = MlKitTranslator(),
) :
    JapaneseAnalyzer by analyzer,
    DictionaryProvider by dictionary,
    TranslationProvider by translator {
    override suspend fun release() {
        try {
            analyzer.release()
        } finally {
            try {
                dictionary.release()
            } finally {
                translator.release()
            }
        }
    }
}
