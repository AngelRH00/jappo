package dev.jappo.language

import com.atilika.kuromoji.ipadic.Tokenizer
import dev.jappo.domain.ManagedResource
import dev.jappo.domain.Reading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class KuromojiAnalyzer : JapaneseAnalyzer {
    private val tokenizer = ManagedResource({ Tokenizer() }, {})

    override suspend fun readings(text: String): List<Reading> =
        withContext(Dispatchers.Default) {
            tokenizer.use { analyzer ->
                analyzer
                    .tokenize(text)
                    .filter { it.surface.isNotBlank() }
                    .map {
                        Reading(
                            it.surface,
                            it.baseForm.takeUnless { value -> value == "*" } ?: it.surface,
                            it.reading.takeUnless { value -> value == "*" } ?: it.surface,
                        )
                    }
            }
        }

    override suspend fun release() = tokenizer.release()
}
