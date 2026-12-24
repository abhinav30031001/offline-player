package com.maabhajan.app.ui.sheets

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.maabhajan.app.data.model.Song
import com.maabhajan.app.data.network.AppUpdater
import com.maabhajan.app.data.network.YouTubeExtractor
import com.maabhajan.app.data.network.YouTubeLinkParser
import com.maabhajan.app.ui.components.formatDurationSec
import com.maabhajan.app.ui.strings.LocalAppStrings
import com.maabhajan.app.ui.theme.BadgeGoldBg
import com.maabhajan.app.ui.theme.CreamBackground
import com.maabhajan.app.ui.theme.CreamBorder
import com.maabhajan.app.ui.theme.LocalFontScale
import com.maabhajan.app.ui.theme.MaroonDeep
import com.maabhajan.app.ui.theme.OfflineGreen
import com.maabhajan.app.ui.theme.SaffronPrimary
import com.maabhajan.app.ui.theme.TextPrimary
import com.maabhajan.app.ui.theme.TextSecondary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private data class BhajanCategory(
    val id: String,
    val labelHi: String,
    val labelEn: String,
    val searchQuery: String
)

private val DISCOVER_CATEGORIES = listOf(
    BhajanCategory("popular", "लोकप्रिय", "Popular", "popular hindi bhajan"),
    BhajanCategory("aarti", "आरती", "Aarti", "hindi aarti sangrah"),
    BhajanCategory("hanuman", "हनुमान चालीसा", "Hanuman Chalisa", "hanuman chalisa"),
    BhajanCategory("shiv", "शिव भजन", "Shiv", "shiv bhajan hindi"),
    BhajanCategory("krishna", "कृष्ण भजन", "Krishna", "krishna bhajan hindi"),
    BhajanCategory("mata", "माता रानी", "Mata Rani", "mata rani bhajan"),
    BhajanCategory("mantra", "मंत्र", "Mantra", "morning mantra jaap 108"),
    BhajanCategory("katha", "कथा", "Katha", "bhagwat katha pravachan")
)

/**
 * Full-screen YouTube-style Discover & Download screen.
 * The ONLY screen in Maa Bhajan that uses the internet.
 * - Auto-loads popular bhajans on open so Mom never sees a blank screen.
 * - 1-tap category chips, voice search (Hindi/English), big 16:9 thumbnail cards,
 *   and a single clear Save button with live % progress on every video.
 * - Still supports pasting YouTube link(s) and importing audio from the phone.
 */
@Composable
fun AddBhajanSheet(
    savedIds: Set<String>,
    activeProgress: Map<String, Int>,
    lastError: String?,
    onFetchMetadata: suspend (String) -> Song,
    onDownloadSong: (Song) -> Unit,
    onDownloadMany: (List<Song>) -> Unit,
    onImportFromPhone: () -> Unit,
    availableUpdate: AppUpdater.UpdateInfo? = null,
    isUpdating: Boolean = false,
    updateProgress: Int = 0,
    updateStatusError: String? = null,
    onStartUpdate: (AppUpdater.UpdateInfo) -> Unit = {},
    onClearError: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val scale = LocalFontScale.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    var query by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(DISCOVER_CATEGORIES.first().id) }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Song>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var clipboardIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var searchToken by remember { mutableIntStateOf(0) }
    var lastRequestedAction by remember { mutableStateOf<Pair<String, String?>?>(null) }
    val categoryCache = remember { mutableStateMapOf<String, List<Song>>() }

    fun friendlyErrorMessage(raw: String?): String {
        val msg = raw.orEmpty()
        val lower = msg.lowercase()
        return if (lower.contains("bot") || lower.contains("login_required") || lower.contains("sign in")) {
            s.botCheckHint
        } else if (msg.isBlank()) {
            s.noResultsHint
        } else {
            msg
        }
    }

    fun fetchPreviewsForIds(ids: List<String>) {
        searchJob?.cancel()
        val token = ++searchToken
        onClearError()
        searchError = null
        results = emptyList()
        searching = true
        selectedCategoryId = null
        lastRequestedAction = "ids" to ids.joinToString(",")
        searchJob = scope.launch {
            try {
                val fetched = ids.map { id -> async { onFetchMetadata(id) } }.awaitAll()
                if (token != searchToken) return@launch
                results = fetched
                if (fetched.isEmpty()) {
                    searchError = s.noResultsHint
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (token != searchToken) return@launch
                searchError = friendlyErrorMessage(e.message)
            } finally {
                if (token == searchToken) {
                    searching = false
                }
            }
        }
    }

    fun runSearch(rawQuery: String, categoryId: String? = null, useCache: Boolean = true) {
        val q = rawQuery.trim()
        if (q.isEmpty()) return

        val pastedIds = YouTubeLinkParser.extractAllVideoIds(q)
        if (pastedIds.isNotEmpty()) {
            fetchPreviewsForIds(pastedIds)
            return
        }

        keyboard?.hide()
        searchJob?.cancel()
        onClearError()
        searchError = null
        selectedCategoryId = categoryId
        lastRequestedAction = q to categoryId

        if (categoryId != null && useCache) {
            val cached = categoryCache[categoryId]
            if (!cached.isNullOrEmpty()) {
                searchToken++
                results = cached
                searching = false
                return
            }
        }

        val token = ++searchToken
        results = emptyList()
        searching = true
        searchJob = scope.launch {
            try {
                val found = YouTubeExtractor.searchSongs(q)
                if (token != searchToken) return@launch
                results = found
                if (categoryId != null && found.isNotEmpty()) {
                    categoryCache[categoryId] = found
                }
                if (found.isEmpty()) {
                    searchError = s.noResultsHint
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (token != searchToken) return@launch
                searchError = friendlyErrorMessage(e.message)
            } finally {
                if (token == searchToken) {
                    searching = false
                }
            }
        }
    }

    fun retryLast() {
        val last = lastRequestedAction
        if (last == null) {
            val first = DISCOVER_CATEGORIES.first()
            runSearch(first.searchQuery, categoryId = first.id, useCache = false)
        } else if (last.first == "ids" && !last.second.isNullOrBlank()) {
            fetchPreviewsForIds(last.second!!.split(",").filter { it.isNotBlank() })
        } else {
            runSearch(last.first, categoryId = last.second, useCache = false)
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                query = spoken
                runSearch(spoken, categoryId = null, useCache = false)
            }
        }
    }

    fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (s.isHindi) "hi-IN" else "en-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, s.voiceSearchPrompt)
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            searchError = if (s.isHindi) {
                "इस फ़ोन पर वॉयस सर्च उपलब्ध नहीं है"
            } else {
                "Voice search is not available on this phone"
            }
        }
    }

    LaunchedEffect(Unit) {
        val clipText = clipboard.getText()?.text
        clipboardIds = YouTubeLinkParser.extractAllVideoIds(clipText)
        val first = DISCOVER_CATEGORIES.first()
        runSearch(first.searchQuery, categoryId = first.id, useCache = true)
    }

    val downloadableResults = remember(results, savedIds, activeProgress) {
        results.filter { it.id !in savedIds && !activeProgress.containsKey(it.id) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = CreamBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // YouTube-style top bar: Back | Pill search with Mic | Import from phone
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(start = 4.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = s.cancel,
                            tint = TextPrimary
                        )
                    }

                    // Rounded search pill (familiar YouTube shape)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFF2ECE1),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 14.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (query.isEmpty()) {
                                    Text(
                                        text = s.searchYouTubeHint,
                                        color = TextSecondary,
                                        fontSize = (14.5f * scale).sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = TextPrimary,
                                        fontSize = (14.5f * scale).sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    cursorBrush = SolidColor(SaffronPrimary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = { runSearch(query, categoryId = null, useCache = false) }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (query.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        query = ""
                                        val first = DISCOVER_CATEGORIES.first()
                                        runSearch(first.searchQuery, categoryId = first.id, useCache = true)
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = { launchVoiceSearch() },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(SaffronPrimary.copy(alpha = 0.14f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = s.voiceSearchPrompt,
                                        tint = MaroonDeep,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Local audio import icon button (compact, keeps feed uncluttered)
                    IconButton(onClick = onImportFromPhone) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = s.importFromPhone,
                            tint = MaroonDeep
                        )
                    }
                }

                // YouTube-style category chips row
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(bottom = 10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DISCOVER_CATEGORIES, key = { it.id }) { cat ->
                        val isSelected = selectedCategoryId == cat.id
                        Surface(
                            onClick = {
                                query = ""
                                runSearch(cat.searchQuery, categoryId = cat.id, useCache = true)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) MaroonDeep else Color(0xFFF2ECE1)
                        ) {
                            Text(
                                text = if (s.isHindi) cat.labelHi else cat.labelEn,
                                color = if (isSelected) Color.White else TextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = (13.5f * scale).sp,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = CreamBorder, thickness = 1.dp)

                // Active downloads pill indicator
                if (activeProgress.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BadgeGoldBg)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaroonDeep
                            )
                            Text(
                                text = if (s.isHindi) {
                                    "${activeProgress.size} भजन डाउनलोड हो रहे हैं..."
                                } else {
                                    "Downloading ${activeProgress.size} bhajan${if (activeProgress.size > 1) "s" else ""}..."
                                },
                                fontSize = (12.5f * scale).sp,
                                fontWeight = FontWeight.Bold,
                                color = MaroonDeep
                            )
                        }
                    }
                }

                // Scrollable YouTube-style feed
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    // In-sheet Update banner (only when available)
                    if (availableUpdate != null) {
                        item(key = "update_banner") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = BadgeGoldBg,
                                border = BorderStroke(1.dp, SaffronPrimary.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.SystemUpdate,
                                            contentDescription = null,
                                            tint = SaffronPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = if (isUpdating) "Updating v${availableUpdate.versionName}… $updateProgress%"
                                            else "Update v${availableUpdate.versionName} available",
                                            fontSize = (13 * scale).sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaroonDeep,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (!isUpdating) {
                                            Button(
                                                onClick = { onStartUpdate(availableUpdate) },
                                                shape = RoundedCornerShape(50),
                                                colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary)
                                            ) {
                                                Text("Update", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                    if (isUpdating) {
                                        LinearProgressIndicator(
                                            progress = { updateProgress / 100f },
                                            color = SaffronPrimary,
                                            trackColor = CreamBorder,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    } else if (!updateStatusError.isNullOrBlank()) {
                        item(key = "update_error") {
                            Text(
                                text = "Update check: $updateStatusError",
                                color = TextSecondary,
                                fontSize = (11.5f * scale).sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Clipboard link banner (only if user copied a YouTube link)
                    val newClipIds = clipboardIds.filter { it !in savedIds }
                    if (newClipIds.isNotEmpty()) {
                        item(key = "clipboard_banner") {
                            Surface(
                                onClick = { fetchPreviewsForIds(newClipIds) },
                                shape = RoundedCornerShape(14.dp),
                                color = BadgeGoldBg,
                                border = BorderStroke(1.dp, SaffronPrimary.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Link, contentDescription = null, tint = MaroonDeep)
                                    Text(
                                        text = if (newClipIds.size == 1) s.pasteAndSave else "Load ${newClipIds.size} copied links",
                                        fontSize = (14 * scale).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaroonDeep,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(Icons.Rounded.Search, contentDescription = null, tint = SaffronPrimary)
                                }
                            }
                        }
                    }

                    // Download error banner (from download manager)
                    if (!lastError.isNullOrBlank() && !searching) {
                        item(key = "download_error") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFFFEDE8),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = friendlyErrorMessage(lastError),
                                        color = Color(0xFF9C2218),
                                        fontSize = (12.5f * scale).sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = onClearError, modifier = Modifier.size(28.dp)) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Dismiss",
                                            tint = Color(0xFF9C2218),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Loading state
                    if (searching) {
                        items(3, key = { "shimmer_$it" }) {
                            ShimmerBhajanCard()
                        }
                    } else if (results.isEmpty() && !searchError.isNullOrBlank()) {
                        // Friendly error / offline state with big Retry button
                        item(key = "error_state") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 56.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = searchError!!,
                                    color = TextPrimary,
                                    fontSize = (15 * scale).sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = (22 * scale).sp
                                )
                                Button(
                                    onClick = { retryLast() },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                                    modifier = Modifier.height(46.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.retry, fontWeight = FontWeight.Bold, fontSize = (14 * scale).sp)
                                }
                            }
                        }
                    } else {
                        // Compact "Save All" strip when 2+ unsaved results are loaded from a link/search
                        if (selectedCategoryId == null && downloadableResults.size >= 2) {
                            item(key = "save_all_strip") {
                                Button(
                                    onClick = { onDownloadMany(downloadableResults) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaroonDeep),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .height(46.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${s.downloadAll} (${downloadableResults.size})",
                                        fontSize = (14 * scale).sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // YouTube-style large 16:9 feed cards
                        items(results, key = { it.id }) { song ->
                            val isSaved = song.id in savedIds
                            val pct = activeProgress[song.id]
                            YouTubeStyleBhajanCard(
                                song = song,
                                isSaved = isSaved,
                                progressPct = pct,
                                scale = scale,
                                saveLabel = s.saveOffline,
                                savedLabel = s.savedOffline,
                                onSaveClick = {
                                    if (!isSaved && pct == null) {
                                        onDownloadSong(song)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YouTubeStyleBhajanCard(
    song: Song,
    isSaved: Boolean,
    progressPct: Int?,
    scale: Float,
    saveLabel: String,
    savedLabel: String,
    onSaveClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .clickable(enabled = !isSaved && progressPct == null, onClick = onSaveClick)
    ) {
        // Full-width 16:9 thumbnail with dark duration badge in bottom-right (classic YouTube look)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(BadgeGoldBg)
        ) {
            AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (song.durationSeconds > 0L) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xCC000000),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        text = formatDurationSec(song.durationSeconds),
                        color = Color.White,
                        fontSize = (12 * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            if (isSaved) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = OfflineGreen,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = savedLabel,
                            color = Color.White,
                            fontSize = (11.5f * scale).sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Metadata + big Save button row (mirrors YouTube title/channel layout)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // YouTube-style channel initial badge (ported from MeTube VideoCard)
            ChannelInitialBadge(channelName = song.artist)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    fontSize = (15.5f * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = (20 * scale).sp
                )
                if (song.artist.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = song.artist,
                        fontSize = (13 * scale).sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            when {
                isSaved -> {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = OfflineGreen.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = OfflineGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = savedLabel,
                                fontSize = (12.5f * scale).sp,
                                fontWeight = FontWeight.Bold,
                                color = OfflineGreen
                            )
                        }
                    }
                }
                progressPct != null -> {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = BadgeGoldBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaroonDeep
                            )
                            Text(
                                text = "$progressPct%",
                                fontSize = (12.5f * scale).sp,
                                fontWeight = FontWeight.Bold,
                                color = MaroonDeep
                            )
                        }
                    }
                }
                else -> {
                    Button(
                        onClick = onSaveClick,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary)
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = saveLabel,
                            fontSize = (13 * scale).sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (progressPct != null) {
            LinearProgressIndicator(
                progress = { (progressPct.coerceIn(0, 100)) / 100f },
                color = SaffronPrimary,
                trackColor = CreamBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = CreamBorder.copy(alpha = 0.6f), thickness = 6.dp)
    }
}

private val channelBadgePalette = listOf(
    Color(0xFF9C2218),
    Color(0xFF1976D2),
    Color(0xFF2E7D32),
    Color(0xFF6A1B9A),
    Color(0xFFD84315),
    Color(0xFF00695C),
    Color(0xFF5D4037),
    Color(0xFF455A64)
)

@Composable
private fun ChannelInitialBadge(
    channelName: String,
    sizeDp: Int = 38
) {
    val initial = channelName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "भ"
    val bgColor = channelBadgePalette[(channelName.hashCode().absoluteValue) % channelBadgePalette.size]
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            color = Color.White,
            fontSize = (sizeDp * 0.42f).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ShimmerBhajanCard() {
    val base = Color(0xFFEDE4D5)
    val highlight = Color(0xFFFFFBF4)
    val transition = rememberInfiniteTransition(label = "bhajan_shimmer")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bhajan_shimmer_x"
    )
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translate - 300f, 0f),
        end = Offset(translate, 220f)
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(brush)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(brush)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(brush)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.52f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(brush)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .width(74.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(brush)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = CreamBorder.copy(alpha = 0.6f), thickness = 6.dp)
    }
}
