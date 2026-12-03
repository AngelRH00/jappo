package dev.jappo.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jappo.AppState
import dev.jappo.domain.readingAnnotation
import dev.jappo.domain.sentenceRows

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun AnnotatedSentence(state: AppState) {
    val rows = remember(state.text, state.readings) { sentenceRows(state.text, state.readings) }
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(vertical = 4.dp)) {
        rows.forEach { row ->
            FlowRow(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (row.isEmpty()) Text(" ", style = MaterialTheme.typography.titleLarge)
                row.forEach { token ->
                    val index = token.readingIndex
                    val reading = index?.let { state.readings.getOrNull(it) }
                    val selected = index != null && index == state.wordIndex
                    val requester = remember { BringIntoViewRequester() }
                    LaunchedEffect(selected, state.text, state.readingMode) {
                        if (selected) requester.bringIntoView()
                    }
                    val annotation =
                        reading?.let { readingAnnotation(it, state.readingMode) }.orEmpty()
                    Column(
                        Modifier.bringIntoViewRequester(requester)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent
                            )
                            .then(
                                if (index != null)
                                    Modifier.clickable {
                                        state.wordIndex = index
                                        state.lookupWord()
                                        state.tab = 1
                                    }
                                else Modifier
                            )
                            .padding(horizontal = 1.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            token.surface,
                            style = MaterialTheme.typography.titleLarge,
                            color =
                                if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            annotation.ifEmpty { " " },
                            fontSize = 11.sp,
                            color =
                                if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
