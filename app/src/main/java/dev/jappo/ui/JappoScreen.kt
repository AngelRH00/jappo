package dev.jappo.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.bringIntoViewRequester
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

@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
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
    var about by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var settings by remember { mutableStateOf(false) }
    var actionsExpanded by remember { mutableStateOf(true) }
    var statusExpanded by remember { mutableStateOf(false) }
    var downloadPrompt by remember { mutableStateOf(false) }
    var deletePrompt by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val scroll = rememberScrollState()
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { rootFocus.requestFocus() }
    LaunchedEffect(state.detail) { if (state.detail) actionsExpanded = false }
    val scope = rememberCoroutineScope()
    LaunchedEffect(state.detail, state.tab, settings) { scroll.scrollTo(0) }
    LaunchedEffect(state.status) {
        val message = state.status
        if (message.contains("text blocks registered")) {
            kotlinx.coroutines.delay(3500)
            if (state.status == message) state.status = ""
        }
    }
    DisposableEffect(state, scroll) {
        val action: (Int) -> Unit = { delta ->
            if (state.detail && !settings) state.movePhrase(delta)
            else
                scope.launch {
                    scroll.animateScrollTo(
                        (scroll.value + delta * 160).coerceIn(0, scroll.maxValue)
                    )
                }
            Unit
        }
        state.scrollAction = action
        onDispose { if (state.scrollAction === action) state.scrollAction = null }
    }
    BackHandler(settings || state.detail) { if (settings) settings = false else state.back() }
    BackHandler(state.calibration != null) { state.calibration = null }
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
                state.calibration?.let { calibration ->
                    Column(Modifier.fillMaxWidth().padding(8.dp)) {
                        Text(
                            "Controls · ${calibration.step+1}/6",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            "${calibration.prompt} relative to the screen. Release between steps.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = { state.calibration = null }) {
                            Text("Cancel calibration")
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { settings = !settings }) {
                        Text(if (settings) "Reader" else "Settings")
                    }
                    if (!settings)
                        TextButton(
                            onClick = {
                                actionsExpanded = !actionsExpanded
                                if (actionsExpanded) scope.launch { scroll.scrollTo(0) }
                            }
                        ) {
                            Text(if (actionsExpanded) "Hide actions" else "Actions")
                        }
                }
                if (state.detail && !settings && !edit) {
                    Box(Modifier.fillMaxWidth().weight(0.35f, fill = false)) {
                        if (state.readingMode == "hidden") SelectableSentence(state)
                        else AnnotatedSentence(state)
                    }
                    InformationTabs(state)
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (settings || actionsExpanded) {
                        if (state.status.isNotBlank())
                            Row(Modifier.fillMaxWidth()) {
                                Text(
                                    state.status,
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = if (statusExpanded) Int.MAX_VALUE else 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                TextButton(onClick = { statusExpanded = !statusExpanded }) {
                                    Text("Details")
                                }
                                TextButton(onClick = { state.status = "" }) { Text("Dismiss") }
                            }
                        if (state.busy || state.downloading)
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!state.capturing)
                                Button(onClick = onStart) { Text("Start capture") }
                            else {
                                Button(onClick = { state.capture() }, enabled = !state.busy) {
                                    Text("Capture · R1")
                                }
                                TextButton(onClick = { state.stopAction?.invoke() }) {
                                    Text("Stop")
                                }
                            }
                            TextButton(onClick = onImport, enabled = !state.busy) {
                                Text("Open image")
                            }
                            if (state.capturing)
                                TextButton(onClick = { state.toggleHighlights() }) {
                                    Text(
                                        if (state.highlights) "Hide highlights · L1"
                                        else "Show highlights · L1"
                                    )
                                }
                            if (state.capturing)
                                TextButton(
                                    onClick = {
                                        if (state.selectingRegion)
                                            state.cancelRegionAction?.invoke()
                                        else state.selectRegionAction?.invoke()
                                    }
                                ) {
                                    Text(if (state.selectingRegion) "Cancel area" else "Area")
                                }
                            if (state.detail)
                                TextButton(onClick = { state.back() }) { Text("Back · B") }
                        }
                        if (state.auto)
                            Text(state.liveStatus, style = MaterialTheme.typography.bodySmall)
                    }
                    if (settings) {
                        SettingToggle("Hide Android navigation", state.immersive) {
                            state.immersive = it
                            state.saveSettings()
                        }
                        Text("Screen", style = MaterialTheme.typography.titleMedium)
                        ChoiceSetting(
                            "Orientation",
                            state.readerOrientation,
                            listOf(
                                "follow" to "Follow upper screen",
                                "sensor" to "Rotate automatically",
                                "portrait" to "Portrait",
                                "reversePortrait" to "Portrait upside down",
                                "landscape" to "Landscape",
                                "reverseLandscape" to "Landscape reversed",
                            ),
                        ) {
                            state.readerOrientation = it
                            state.saveSettings()
                        }
                        Text("Controls", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "No automatic input rotation. Calibrate each position you use.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(
                            onClick = {
                                val rotation =
                                    context
                                        .getSystemService(android.view.WindowManager::class.java)
                                        .defaultDisplay
                                        .rotation
                                state.calibration = dev.jappo.domain.ControlCalibration(rotation)
                            }
                        ) {
                            Text("Calibrate controls in this position")
                        }
                        TextButton(
                            onClick = {
                                state.resetControls(
                                    context
                                        .getSystemService(android.view.WindowManager::class.java)
                                        .defaultDisplay
                                        .rotation
                                )
                            }
                        ) {
                            Text("Use original controls in this position")
                        }
                        ChoiceSetting(
                            "Readings",
                            state.readingMode,
                            listOf("hidden" to "Hidden", "kana" to "Kana", "romaji" to "Romaji"),
                        ) {
                            state.readingMode = it
                            state.saveSettings()
                        }
                        Text("Capture", style = MaterialTheme.typography.titleLarge)
                        SettingToggle("Automatic detection", state.auto) { state.setAutomatic(it) }
                        SettingToggle("Automatically update lower reader", state.followLiveReader) {
                            state.updateFollowLiveReader(it)
                        }
                        SettingToggle("Steady highlights", state.steadyHighlights) {
                            state.steadyHighlights = it
                            state.saveSettings()
                            state.steadyHighlightsAction?.invoke()
                        }
                        if (state.steadyHighlights)
                            Text(
                                "Keeps highlights visible during capture. Turn off to use legacy highlights."
                            )
                        SettingToggle("Manga page reading order", state.mangaPage) {
                            state.mangaPage = it
                            state.saveSettings()
                            state.invalidateDetection()
                        }
                        if (state.mangaPage)
                            Text(
                                "Vertical columns read right to left. Complex panels may need a selected area.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        if (state.mangaPage && state.mangaRefinementAvailable)
                            SettingToggle("Refine manga text on selection", state.mangaRefinement) {
                                state.updateMangaRefinement(it)
                            }
                        SettingToggle("Recognize lower half only", state.lowerRegion) {
                            state.lowerRegion = it
                            state.saveSettings()
                        }
                        Button(onClick = onOverlay) { Text("Allow upper-screen highlights") }

                        if (state.capturing) {
                            if (state.selectingRegion)
                                TextButton(onClick = { state.cancelRegionAction?.invoke() }) {
                                    Text("Cancel region selection")
                                }
                            else
                                OutlinedButton(onClick = { state.selectRegionAction?.invoke() }) {
                                    Text("Select OCR region on upper display")
                                }
                        }
                        if (state.ocrRegion != null) {
                            Text("Custom region active; resets when the source rotates.")
                            TextButton(onClick = { state.setRegion(null) }) {
                                Text("Use full screen / lower half")
                            }
                            SettingToggle("Vertical text · manga", state.verticalRegion) {
                                state.verticalRegion = it
                                state.invalidateDetection()
                            }
                            Text("Select one speech bubble. Read columns from right to left.")
                        }

                        Text("Reader screen", style = MaterialTheme.typography.titleMedium)
                        displays.forEachIndexed { index, (id, _) ->
                            OutlinedButton(onClick = { onMove(id) }) {
                                Text(
                                    if (id == android.view.Display.DEFAULT_DISPLAY)
                                        "Move to main screen"
                                    else
                                        "Move to secondary screen" +
                                            if (displays.size > 2) " ${index + 1}" else ""
                                )
                            }
                        }
                        TextButton(onClick = { about = !about }) { Text("About / Diagnostics") }
                        if (about) {
                            Text(
                                "Japanese OCR and translation: Google ML Kit. Word readings: Kuromoji. Dictionaries: JMdict / KANJIDIC2 (EDRDG, CC BY-SA 4.0). Readings may be ambiguous. Start controls media, not arbitrary games.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(diagnostics, style = MaterialTheme.typography.bodySmall)
                            Text(
                                state.overlayDiagnostics,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            TextButton(
                                onClick = { shareDiagnostics(context, state.diagnostics.report()) }
                            ) {
                                Text("Share diagnostic report")
                            }
                            TextButton(onClick = { state.diagnostics.clear() }) {
                                Text("Reset counters")
                            }
                            Text(
                                "No images or recognized text.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text("Offline translation", style = MaterialTheme.typography.titleLarge)
                        ChoiceSetting(
                            "Translate to",
                            state.target,
                            listOf(
                                "en" to "English",
                                "es" to "Español",
                                "fr" to "Français",
                                "de" to "Deutsch",
                                "it" to "Italiano",
                                "pt" to "Português",
                            ),
                        ) {
                            state.target = it
                            state.saveSettings()
                            if (state.detail) state.analyze()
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
                        if (about) {
                            Text(
                                "OCR and English dictionary are included. Translation models are optional; Google estimates about 30 MB per language model. Actual storage can differ. Non-English pairs translate through English."
                            )
                            Text("Sources & privacy", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "JMdict and KANJIDIC2 © EDRDG / Jim Breen · CC BY-SA 4.0. Dictionary senses are not context-ranked. Readings may be ambiguous.\nhttps://www.edrdg.org/edrdg/licence.html\nhttps://creativecommons.org/licenses/by-sa/4.0/\n\nKuromoji: Apache 2.0; IPADIC has its own notices, included in the application assets.\n\nML Kit processes your images and text locally, but may send usage/performance metrics and contact Google for updates.\nhttps://developers.google.com/ml-kit/terms\n\nNo screenshots or text are uploaded by Jappo. Captures are kept in memory, not saved as history. Translation attribution: Google."
                            )
                        }
                    } else if (state.detail) {
                        if (state.refining)
                            Text("Refining manga text…", style = MaterialTheme.typography.bodySmall)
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
                            Row {
                                TextButton(
                                    onClick = { clipboard.setText(AnnotatedString(state.text)) }
                                ) {
                                    Text("Copy")
                                }
                                TextButton(
                                    onClick = {
                                        state.cancelRefinement()
                                        edit = true
                                    }
                                ) {
                                    Text("Correct OCR")
                                }
                            }
                        }
                        SelectionContainer {
                            Text(
                                when (state.tab) {
                                    1 ->
                                        state.readings.getOrNull(state.wordIndex)?.let {
                                            "${it.surface}【${it.kana}】\nDictionary form: ${it.base}\n\n${state.definition}"
                                        } ?: "Select a word."
                                    2 -> state.kanji
                                    else -> state.translated
                                },
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        if (state.tab == 2)
                            Text(
                                "Dictionary readings; they may differ in this word.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        if (state.tab == 0)
                            Text(
                                "Translation: Google · machine translation",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                    } else {
                        val regions = state.scan?.regions.orEmpty()
                        if (regions.isEmpty())
                            Text(
                                "Capture text or open an image to begin.\nR1: capture · A: open · B: back."
                            )
                        regions.forEachIndexed { index, region ->
                            val requester = remember {
                                androidx.compose.foundation.relocation.BringIntoViewRequester()
                            }
                            LaunchedEffect(state.selected, state.scan?.id) {
                                if (state.selected == index) requester.bringIntoView()
                            }
                            OutlinedCard(
                                onClick = { state.select(index) },
                                modifier =
                                    Modifier.fillMaxWidth().bringIntoViewRequester(requester),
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

@Composable
private fun InformationTabs(state: AppState) {
    TabRow(selectedTabIndex = state.tab) {
        listOf("Translation", "Word", "Kanji").forEachIndexed { index, name ->
            Tab(
                selected = state.tab == index,
                onClick = { state.tab = index },
                text = { Text(name) },
            )
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun SelectableSentence(state: AppState) {
    val ranges =
        remember(state.text, state.readings) {
            dev.jappo.domain.wordRanges(state.text, state.readings.map { it.surface })
        }
    val scroll = rememberScrollState()
    var layout by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    val selectedRange = ranges.firstOrNull { it.index == state.wordIndex }
    val highlight = MaterialTheme.colorScheme.primaryContainer
    val foreground = MaterialTheme.colorScheme.onPrimaryContainer
    val annotated =
        androidx.compose.ui.text.buildAnnotatedString {
            append(state.text)
            ranges.forEach { range ->
                addStyle(
                    androidx.compose.ui.text.SpanStyle(
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                    ),
                    range.start,
                    range.end,
                )
                if (range.index == state.wordIndex)
                    addStyle(
                        androidx.compose.ui.text.SpanStyle(
                            background = highlight,
                            color = foreground,
                        ),
                        range.start,
                        range.end,
                    )
            }
        }
    LaunchedEffect(selectedRange, layout) {
        val result = layout ?: return@LaunchedEffect
        val range = selectedRange ?: return@LaunchedEffect
        if (range.start < result.layoutInput.text.length) {
            val rect = result.getBoundingBox(range.start)
            if (rect.top < scroll.value || rect.bottom > scroll.value + scroll.viewportSize)
                scroll.animateScrollTo(
                    (rect.top.toInt() - scroll.viewportSize / 3).coerceIn(0, scroll.maxValue)
                )
        }
    }
    androidx.compose.foundation.text.ClickableText(
        text = annotated,
        modifier = Modifier.fillMaxWidth().verticalScroll(scroll).padding(vertical = 6.dp),
        style =
            MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        onTextLayout = { layout = it },
        onClick = { offset ->
            ranges
                .firstOrNull { offset >= it.start && offset < it.end }
                ?.let {
                    state.wordIndex = it.index
                    state.lookupWord()
                    state.tab = 1
                }
        },
    )
}

@Composable
private fun ChoiceSetting(
    label: String,
    value: String,
    choices: List<Pair<String, String>>,
    change: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) {
            Text("$label: ${choices.firstOrNull { it.first == value }?.second ?: value}")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { (key, title) ->
                DropdownMenuItem(
                    text = { Text(title) },
                    onClick = {
                        open = false
                        change(key)
                    },
                )
            }
        }
    }
}

private fun shareDiagnostics(context: android.content.Context, report: String) {
    val directory = java.io.File(context.cacheDir, "diagnostics").apply { mkdirs() }
    val file = java.io.File(directory, "jappo-diagnostics.txt").apply { writeText(report) }
    val uri =
        androidx.core.content.FileProvider.getUriForFile(
            context,
            context.packageName + ".diagnostics",
            file,
        )
    val intent =
        android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri("Diagnostic report", uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    context.startActivity(android.content.Intent.createChooser(intent, "Share diagnostic report"))
}
