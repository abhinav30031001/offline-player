package com.maabhajan.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.maabhajan.app.data.model.Bhajan
import com.maabhajan.app.ui.components.formatDurationMs
import com.maabhajan.app.ui.components.formatDurationSec
import com.maabhajan.app.ui.components.formatSizeMb
import com.maabhajan.app.ui.strings.LocalAppStrings
import com.maabhajan.app.ui.theme.AmberGlow
import com.maabhajan.app.ui.theme.BadgeGoldBg
import com.maabhajan.app.ui.theme.CreamBackground
import com.maabhajan.app.ui.theme.CreamBorder
import com.maabhajan.app.ui.theme.CreamCard
import com.maabhajan.app.ui.theme.LocalFontScale
import com.maabhajan.app.ui.theme.MaroonCardEnd
import com.maabhajan.app.ui.theme.MaroonCardStart
import com.maabhajan.app.ui.theme.MaroonDeep
import com.maabhajan.app.ui.theme.OfflineGreen
import com.maabhajan.app.ui.theme.SaffronPrimary
import com.maabhajan.app.ui.theme.TextPrimary
import com.maabhajan.app.ui.theme.TextSecondary
import java.io.File

@Composable
fun HomeScreen(
    bhajans: List<Bhajan>,
    totalSizeBytes: Long,
    currentBhajan: Bhajan?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    repeatOne: Boolean,
    sleepRemainingSec: Int?,
    sleepAtEndOfTrack: Boolean,
    onPlayBhajan: (Bhajan) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleRepeatOne: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenAdd: () -> Unit,
    onOpenBell: () -> Unit,
    onToggleLanguage: () -> Unit,
    onCycleFontScale: () -> Unit,
    onOpenMenu: (Bhajan) -> Unit,
    onOptimizeStorage: () -> Unit = {}
) {
    val s = LocalAppStrings.current
    val scale = LocalFontScale.current
    var favoritesOnly by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val favoriteCount = remember(bhajans) { bhajans.count { it.isFavorite } }
    val visibleList = remember(bhajans, favoritesOnly, searchQuery) {
        val base = if (favoritesOnly) bhajans.filter { it.isFavorite } else bhajans
        val q = searchQuery.trim()
        if (q.isEmpty()) base else base.filter { it.title.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
    ) {
        // ---- Top Maroon Header ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaroonDeep)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(AmberGlow, SaffronPrimary, MaroonCardStart))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = s.appTitle,
                    fontSize = (16 * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF4ADE80))
                    )
                    Text(
                        text = s.offlineSubtitle,
                        fontSize = (11 * scale).sp,
                        color = Color(0xFFF3D5B5),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Bright Amber "+ Add" Pill (only place internet is used)
            Surface(
                onClick = onOpenAdd,
                shape = RoundedCornerShape(14.dp),
                color = SaffronPrimary
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = s.addButton, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(s.addButton, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (13 * scale).sp)
                }
            }

            HeaderIconPill(onClick = onOpenBell) {
                Icon(Icons.Rounded.NotificationsNone, contentDescription = "Bell", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            HeaderIconPill(onClick = onToggleLanguage) {
                Text(s.languageToggle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (13 * scale).sp)
            }
            HeaderIconPill(onClick = onCycleFontScale) {
                Text("A+", color = Color.White, fontWeight = FontWeight.Bold, fontSize = (13 * scale).sp)
            }
        }

        // ---- Scrollable Body ----
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "player_card") {
                NowPlayingCard(
                    bhajan = currentBhajan,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    repeatOne = repeatOne,
                    sleepRemainingSec = sleepRemainingSec,
                    sleepAtEndOfTrack = sleepAtEndOfTrack,
                    onTogglePlayPause = onTogglePlayPause,
                    onSeekBy = onSeekBy,
                    onSeekTo = onSeekTo,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onToggleRepeatOne = onToggleRepeatOne,
                    onOpenTimer = onOpenTimer
                )
            }

            item(key = "tabs_and_search") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Segmented Tabs
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFFF6E7CC))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TabPill(
                            text = "${s.allBhajans} (${bhajans.size})",
                            selected = !favoritesOnly,
                            onClick = { favoritesOnly = false }
                        )
                        TabPill(
                            text = "${s.favorites} ($favoriteCount)",
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = true }
                        )
                    }

                    // Search + Storage Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(s.searchHint, fontSize = (14 * scale).sp) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = CreamCard,
                                unfocusedContainerColor = CreamCard,
                                focusedBorderColor = SaffronPrimary,
                                unfocusedBorderColor = CreamBorder
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            onClick = onOptimizeStorage,
                            shape = RoundedCornerShape(14.dp),
                            color = BadgeGoldBg.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, CreamBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = MaroonDeep, modifier = Modifier.size(16.dp))
                                Text(
                                    text = formatSizeMb(totalSizeBytes),
                                    fontSize = (12 * scale).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaroonDeep
                                )
                            }
                        }
                    }
                }
            }

            if (visibleList.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = if (favoritesOnly) s.emptyFavorites else s.emptyLibrary,
                        fontSize = (15 * scale).sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 28.dp, horizontal = 8.dp)
                    )
                }
            } else {
                itemsIndexed(visibleList, key = { _, item -> item.id }) { index, bhajan ->
                    BhajanRowCard(
                        number = index + 1,
                        bhajan = bhajan,
                        isCurrent = currentBhajan?.id == bhajan.id,
                        onPlay = { onPlayBhajan(bhajan) },
                        onOpenMenu = { onOpenMenu(bhajan) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun HeaderIconPill(onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun NowPlayingCard(
    bhajan: Bhajan?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    repeatOne: Boolean,
    sleepRemainingSec: Int?,
    sleepAtEndOfTrack: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleRepeatOne: () -> Unit,
    onOpenTimer: () -> Unit
) {
    val s = LocalAppStrings.current
    val scale = LocalFontScale.current
    var dragPosMs by remember { mutableStateOf<Float?>(null) }
    val effectiveDuration = durationMs.takeIf { it > 0L } ?: ((bhajan?.durationSec ?: 0L) * 1000L)
    val displayPos = dragPosMs?.toLong() ?: positionMs

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(MaroonCardStart, MaroonCardEnd)))
            .border(1.dp, AmberGlow.copy(alpha = 0.25f), RoundedCornerShape(24.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.radialGradient(listOf(AmberGlow, SaffronPrimary, MaroonDeep))),
                contentAlignment = Alignment.Center
            ) {
                val thumbPath = bhajan?.localThumbPath
                if (!thumbPath.isNullOrBlank()) {
                    AsyncImage(
                        model = File(thumbPath),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (isPlaying) s.statusPlaying else s.statusPaused,
                        fontSize = (10 * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFE5B8),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = bhajan?.title ?: s.appTitle,
                    fontSize = (18 * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (bhajan != null) {
                    Text(
                        text = "${formatDurationSec(bhajan.durationSec)} • ${formatSizeMb(bhajan.sizeBytes)}",
                        fontSize = (13 * scale).sp,
                        color = Color(0xFFF3CFA5)
                    )
                }
            }
        }

        Column {
            Slider(
                value = if (effectiveDuration > 0L) (displayPos.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f) else 0f,
                onValueChange = { frac -> dragPosMs = frac * effectiveDuration.toFloat() },
                onValueChangeFinished = {
                    dragPosMs?.let { onSeekTo(it.toLong()) }
                    dragPosMs = null
                },
                colors = SliderDefaults.colors(
                    thumbColor = AmberGlow,
                    activeTrackColor = SaffronPrimary,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                )
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDurationMs(displayPos), fontSize = (12 * scale).sp, color = Color(0xFFF3CFA5))
                Text(formatDurationMs(effectiveDuration), fontSize = (12 * scale).sp, color = Color(0xFFF3CFA5))
            }
        }

        // Main Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = { onSeekBy(-10_000L) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            IconButton(onClick = onPrevious, modifier = Modifier.size(50.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
            }
            Surface(
                onClick = onTogglePlayPause,
                shape = CircleShape,
                color = AmberGlow,
                shadowElevation = 8.dp,
                modifier = Modifier.size(72.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.radialGradient(listOf(Color(0xFFFFDE6A), SaffronPrimary))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = MaroonDeep,
                        modifier = Modifier.size(42.dp)
                    )
                }
            }
            IconButton(onClick = onNext, modifier = Modifier.size(50.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = { onSeekBy(10_000L) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }

        // Repeat 1 & Timer Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = onToggleRepeatOne,
                shape = RoundedCornerShape(14.dp),
                color = if (repeatOne) SaffronPrimary else Color.White.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = if (repeatOne) 0.45f else 0.2f)),
                modifier = Modifier.weight(1f).height(46.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Rounded.RepeatOne, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text(s.repeatOne, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = (14 * scale).sp)
                }
            }

            val timerLabel = when {
                sleepRemainingSec != null -> formatDurationSec(sleepRemainingSec.toLong())
                sleepAtEndOfTrack -> "1x"
                else -> s.timer
            }
            val timerActive = sleepRemainingSec != null || sleepAtEndOfTrack
            Surface(
                onClick = onOpenTimer,
                shape = RoundedCornerShape(14.dp),
                color = if (timerActive) SaffronPrimary else Color.White.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = if (timerActive) 0.45f else 0.2f)),
                modifier = Modifier.weight(1f).height(46.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text(timerLabel, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = (14 * scale).sp)
                }
            }
        }
    }
}

@Composable
private fun TabPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val scale = LocalFontScale.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) SaffronPrimary else Color.Transparent
    ) {
        Text(
            text = text,
            fontSize = (13 * scale).sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else TextPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun BhajanRowCard(
    number: Int,
    bhajan: Bhajan,
    isCurrent: Boolean,
    onPlay: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val scale = LocalFontScale.current
    Surface(
        onClick = onPlay,
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrent) Color(0xFFFFF1D6) else CreamCard,
        border = BorderStroke(if (isCurrent) 1.5.dp else 1.dp, if (isCurrent) SaffronPrimary else CreamBorder),
        shadowElevation = if (isCurrent) 3.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BadgeGoldBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = number.toString(),
                    fontSize = (17 * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = MaroonDeep
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = bhajan.title,
                    fontSize = (16 * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.CheckCircleOutline,
                        contentDescription = "Offline",
                        tint = OfflineGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${formatDurationSec(bhajan.durationSec)} • ${formatSizeMb(bhajan.sizeBytes)}",
                        fontSize = (12 * scale).sp,
                        color = TextSecondary
                    )
                    if (bhajan.isFavorite) {
                        Icon(
                            Icons.Rounded.Favorite,
                            contentDescription = "Favorite",
                            tint = Color(0xFFD32F2F),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            IconButton(onClick = onOpenMenu, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Menu", tint = TextSecondary)
            }
        }
    }
}
