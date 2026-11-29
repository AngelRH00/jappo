package dev.sangurasu.language

import android.content.Context
import dev.sangurasu.domain.Reading

interface JapaneseAnalyzer { suspend fun readings(text: String): List<Reading> }
interface DictionaryProvider {
    suspend fun definition(word: Reading): String
    suspend fun kanji(text: String): String
}
interface TranslationProvider {
    suspend fun modelsReady(target: String): Boolean
    suspend fun download(target: String, wifiOnly: Boolean)
    suspend fun deleteModels()
    suspend fun translate(text: String, target: String): String
}

class LanguageEngine(
    context: Context,
    analyzer: JapaneseAnalyzer = KuromojiAnalyzer(),
    dictionary: DictionaryProvider = OfflineDictionary(context),
    translator: TranslationProvider = MlKitTranslator()
) : JapaneseAnalyzer by analyzer, DictionaryProvider by dictionary, TranslationProvider by translator
