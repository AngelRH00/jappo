package dev.jappo.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.jappo.AppState
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JappoScreen(
    state: AppState,
    onControllerKey: (KeyEvent) -> Boolean,
    onStart: () -> Unit,
    onOverlay: () -> Unit,
    onImport: () -> Unit,
    diagnostics: String,
    displays: List<Pair<Int, String>>,
    onMove: (Int) -> Unit,
) {
    var settings by remember { mutableStateOf(false) }
    var downloadPrompt by remember { mutableStateOf(false) }
    var deletePrompt by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val scroll = rememberScrollState()
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { rootFocus.requestFocus() }
    val scope = rememberCoroutineScope()
    DisposableEffect(state, scroll) {
        val action: (Int) -> Unit = { delta ->
            scope.launch {
                scroll.animateScrollTo((scroll.value + delta * 160).coerceIn(0, scroll.maxValue))
            }
            Unit
        }
        state.scrollAction = action
        onDispose { if (state.scrollAction === action) state.scrollAction = null }
    }
    BackHandler(settings || state.detail) { if (settings) settings = false else state.back() }
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF81D5C6))) {
        Surface(
            Modifier.fillMaxSize()
                .onPreviewKeyEvent { onControllerKey(it.nativeKeyEvent) }
                .focusRequester(rootFocus)
                .focusable()
        ) {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Jappo", style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = { settings = !settings }) {
                        Text(if (settings) "Reader" else "Settings")
                    }
                }
                Text(state.status, style = MaterialTheme.typography.bodySmall)
                if (state.busy || state.downloading)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!state.capturing) Button(onClick = onStart) { Text("Start capture") }
                    else {
                        Button(onClick = { state.capture() }, enabled = !state.busy) {
                            Text("Capture · R1")
                        }
                        TextButton(onClick = { state.stopAction?.invoke() }) { Text("Stop") }
                    }
                    TextButton(onClick = onImport, enabled = !state.busy) { Text("Open image") }
                    if (state.detail) TextButton(onClick = { state.back() }) { Text("Back · B") }
                }
                if (state.pending != null)
                    Button(onClick = { state.acceptPending() }) { Text("Show new capture") }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (settings) {
                        Text("Capture & displays", style = MaterialTheme.typography.titleLarge)
                        SettingToggle("Automatic · pauses while consulting", state.auto) {
                            state.setAutomatic(it)
                        }
                        SettingToggle("Recognize lower half only", state.lowerRegion) {
                            state.lowerRegion = it
                            state.saveSettings()
                        }
                        Button(onClick = onOverlay) { Text("Allow upper-screen highlights") }
                        Text(
                            "Highlights target the default display. Physical alignment and touch behavior must be tested on Thor. Imported images are for OCR testing."
                        )
                        Text(diagnostics)
                        displays.forEach { (id, name) ->
                            OutlinedButton(onClick = { onMove(id) }) {
                                Text("Move reader to $id · $name")
                            }
                        }
                        Text(
                            "Pausing Eden: manual only in this alpha. Jappo does not block inputs to the game."
                        )
                        Text(state.inputStatus)
                        Text("Offline translation", style = MaterialTheme.typography.titleLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                    "en" to "English",
                                    "es" to "Español",
                                    "fr" to "Français",
                                    "de" to "Deutsch",
                                    "it" to "Italiano",
                                    "pt" to "Português",
                                )
                                .forEach { (code, name) ->
                                    FilterChip(
                                        selected = state.target == code,
                                        onClick = {
                                            state.target = code
                                            state.saveSettings()
                                            if (state.detail) state.analyze()
                                        },
                                        label = { Text(name) },
                                    )
                                }
                        }
                        SettingToggle("Download over Wi-Fi only", state.wifiOnly) {
                            state.wifiOnly = it
                            state.saveSettings()
                        }
                        SettingToggle("Skip download confirmation", state.hideDownloadPrompt) {
                            state.hideDownloadPrompt = it
                            state.saveSettings()
                        }
                        Button(
                            onClick = {
                                if (state.hideDownloadPrompt) state.download()
                                else downloadPrompt = true
                            },
                            enabled = !state.downloading,
                        ) {
                            Text("Download translation models")
                        }
                        OutlinedButton(
                            onClick = { deletePrompt = true },
                            enabled = !state.downloading,
                        ) {
                            Text("Remove translation models")
                        }
                        Text(
                            "OCR and English dictionary are included. Translation models are optional; Google estimates about 30 MB per language model. Actual storage can differ. Non-English pairs translate through English."
                        )
                        Text("Sources & privacy", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "JMdict and KANJIDIC2 © EDRDG / Jim Breen · CC BY-SA 4.0. Dictionary senses are not context-ranked. Readings may be ambiguous.\nhttps://www.edrdg.org/edrdg/licence.html\nhttps://creativecommons.org/licenses/by-sa/4.0/\n\nKuromoji: Apache 2.0; IPADIC has its own notices, included in the application assets.\n\nML Kit processes your images and text locally, but may send usage/performance metrics and contact Google for updates.\nhttps://developers.google.com/ml-kit/terms\n\nNo screenshots or text are uploaded by Jappo. Captures are kept in memory, not saved as history. Translation attribution: Google."
                        )
                    } else if (state.detail) {
                        if (edit) {
                            OutlinedTextField(
                                value = state.text,
                                onValueChange = { state.text = it },
                                label = { Text("Correct original text") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    edit = false
                                    state.analyze()
                                }
                            ) {
                                Text("Apply correction")
                            }
                        } else {
                            SelectionContainer {
                                Text(state.text, style = MaterialTheme.typography.titleLarge)
                            }
                            Row {
                                TextButton(
                                    onClick = { clipboard.setText(AnnotatedString(state.text)) }
                                ) {
                                    Text("Copy")
                                }
                                TextButton(onClick = { edit = true }) { Text("Correct OCR") }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.readings.forEachIndexed { index, reading ->
                                FilterChip(
                                    selected = state.wordIndex == index,
                                    onClick = {
                                        state.wordIndex = index
                                        state.lookupWord()
                                        state.tab = 1
                                    },
                                    label = { Text("${reading.surface} · ${reading.kana}") },
                                )
                            }
                        }
                        TabRow(selectedTabIndex = state.tab) {
                            listOf("Translation", "Word", "Kanji").forEachIndexed { index, name ->
                                Tab(
                                    selected = state.tab == index,
                                    onClick = { state.tab = index },
                                    text = { Text(name) },
                                )
                            }
                        }
                        SelectionContainer {
                            Text(
                                when (state.tab) {
                                    1 ->
                                        state.readings.getOrNull(state.wordIndex)?.let {
                                            "${it.surface}【${it.kana}】\nDictionary form: ${it.base}\n\n${state.definition}"
                                        } ?: "Select a word."
                                    2 ->
                                        state.kanji +
                                            "\n\nListed readings are dictionary readings, not a character-by-character contextual inference."
                                    else ->
                                        state.translated +
                                            "\n\nTranslation: Google · machine translation"
                                },
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    } else {
                        val regions = state.scan?.regions.orEmpty()
                        if (regions.isEmpty())
                            Text(
                                "Capture a dialogue or open a screenshot to begin.\n\nLeft stick / D-pad: selection\nA: open · B: back · R1: capture\nRight stick: tabs / scroll\n\nStart with a uniform dialogue box. Cartels, vertical text and pixel fonts are experimental."
                            )
                        regions.forEachIndexed { index, region ->
                            OutlinedCard(
                                onClick = { state.select(index) },
                                modifier = Modifier.fillMaxWidth(),
                                border =
                                    BorderStroke(
                                        if (state.selected == index) 2.dp else 1.dp,
                                        if (state.selected == index)
                                            MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                    ),
                            ) {
                                Text("${index + 1}. ${region.text}", Modifier.padding(12.dp))
                            }
                        }
                    }
                }
            }
        }
        if (downloadPrompt)
            AlertDialog(
                onDismissRequest = { downloadPrompt = false },
                title = { Text("Download offline translation?") },
                text = {
                    Column {
                        Text(
                            "Approximately 30 MB per language model; this is an estimate, not an exact download size. Japanese and the selected target may be needed. Downloads start only when you confirm."
                        )
                        SettingToggle("Do not show again", state.hideDownloadPrompt) {
                            state.hideDownloadPrompt = it
                            state.saveSettings()
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            downloadPrompt = false
                            state.download()
                        }
                    ) {
                        Text("Download")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { downloadPrompt = false }) { Text("Cancel") }
                },
            )
        if (deletePrompt)
            AlertDialog(
                onDismissRequest = { deletePrompt = false },
                title = { Text("Remove translation models?") },
                text = {
                    Text(
                        "Offline translation will need another download. The dictionary and OCR will remain available."
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            deletePrompt = false
                            state.deleteModels()
                        }
                    ) {
                        Text("Remove")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deletePrompt = false }) { Text("Cancel") }
                },
            )
    }
}

@Composable
private fun SettingToggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, Modifier.weight(1f).padding(top = 12.dp))
        Switch(checked = value, onCheckedChange = onChange)
    }
}
