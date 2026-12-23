package com.maabhajan.app.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.maabhajan.app.data.model.Song
import com.maabhajan.app.data.network.YouTubeExtractor
import com.maabhajan.app.data.network.YouTubeLinkParser
import com.maabhajan.app.ui.components.formatDurationSec
import com.maabhajan.app.ui.strings.LocalAppStrings
import com.maabhajan.app.ui.theme.BadgeGoldBg
import com.maabhajan.app.ui.theme.CreamBorder
import com.maabhajan.app.ui.theme.CreamCard
import com.maabhajan.app.ui.theme.LocalFontScale
import com.maabhajan.app.ui.theme.MaroonDeep
import com.maabhajan.app.ui.theme.OfflineGreen
import com.maabhajan.app.ui.theme.SaffronPrimary
import com.maabhajan.app.ui.theme.TextPrimary
import com.maabhajan.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

/**
 * The ONLY screen in Maa Bhajan that uses the internet.
 * Search YouTube, paste a WhatsApp link, or import existing local audio files.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBhajanSheet(
    savedIds: Set<String>,
    activeProgress: Map<String, Int>,
    lastError: String?,
    onDownloadSong: (Song) -> Unit,
    onImportFromPhone: () -> Unit,
    onClearError: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val scale = LocalFontScale.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Song>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var clipboardVideoId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val clipText = clipboard.getText()?.text
        clipboardVideoId = YouTubeLinkParser.extractVideoId(clipText)
    }

    fun runSearch() {
        val q = query.trim()
        if (q.isEmpty()) return
        val pastedId = YouTubeLinkParser.extractVideoId(q)
        if (pastedId != null) {
            onDownloadSong(
                Song(
                    id = pastedId,
                    title = "Bhajan ($pastedId)",
                    artist = "YouTube",
                    durationSeconds = 0L
                )
            )
            return
        }
        onClearError()
        searchError = null
        searching = true
        scope.launch {
            try {
                results = YouTubeExtractor.searchSongs(q)
            } catch (e: Exception) {
                searchError = e.message ?: "Search failed (check internet)"
            } finally {
                searching = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CreamCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = s.addSheetTitle,
                fontSize = (20 * scale).sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            // One-tap clipboard link banner
            clipboardVideoId?.takeIf { it !in savedIds }?.let { vid ->
                Surface(
                    onClick = {
                        onDownloadSong(Song(id = vid, title = "Bhajan ($vid)", artist = "YouTube"))
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = BadgeGoldBg,
                    border = BorderStroke(1.dp, SaffronPrimary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = MaroonDeep)
                        Text(
                            text = s.pasteAndSave,
                            fontSize = (14 * scale).sp,
                            fontWeight = FontWeight.Bold,
                            color = MaroonDeep,
                            modifier = Modifier.weight(1f)
                        )
                        val pct = activeProgress[vid]
                        if (pct != null) {
                            Text("$pct%", fontWeight = FontWeight.Bold, color = SaffronPrimary)
                        } else {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = SaffronPrimary)
                        }
                    }
                }
            }

            // Search bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(s.searchYouTubeHint, fontSize = (14 * scale).sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = SaffronPrimary,
                        unfocusedBorderColor = CreamBorder
                    ),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { runSearch() },
                    enabled = !searching && query.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                    modifier = Modifier.height(54.dp)
                ) {
                    if (searching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    }
                }
            }

            val shownError = searchError ?: lastError
            if (!shownError.isNullOrBlank()) {
                Text(
                    text = shownError,
                    color = Color(0xFFB3261E),
                    fontSize = (13 * scale).sp
                )
            }

            if (results.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(results, key = { it.id }) { song ->
                        val isSaved = song.id in savedIds
                        val pct = activeProgress[song.id]
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CreamBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AsyncImage(
                                    model = song.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(BadgeGoldBg)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        fontSize = (14 * scale).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            if (song.artist.isNotBlank()) append(song.artist)
                                            if (song.durationSeconds > 0L) {
                                                if (isNotEmpty()) append(" • ")
                                                append(formatDurationSec(song.durationSeconds))
                                            }
                                        },
                                        fontSize = (12 * scale).sp,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                when {
                                    isSaved -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = OfflineGreen, modifier = Modifier.size(18.dp))
                                            Text(s.savedOffline, fontSize = (12 * scale).sp, fontWeight = FontWeight.Bold, color = OfflineGreen)
                                        }
                                    }
                                    pct != null -> {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = BadgeGoldBg
                                        ) {
                                            Text(
                                                text = "$pct%",
                                                fontSize = (12 * scale).sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaroonDeep,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    else -> {
                                        Button(
                                            onClick = { onDownloadSong(song) },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary)
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = " ${s.saveOffline}",
                                                fontSize = (12 * scale).sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Offline fallback: Import existing audio files from phone
            OutlinedButton(
                onClick = { onImportFromPhone() },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CreamBorder),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = MaroonDeep, modifier = Modifier.size(18.dp))
                Box(modifier = Modifier.padding(start = 8.dp)) {
                    Text(
                        text = s.importFromPhone,
                        fontSize = (14 * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaroonDeep
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
