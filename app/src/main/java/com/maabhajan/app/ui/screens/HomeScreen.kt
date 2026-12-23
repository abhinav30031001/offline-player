package com.maabhajan.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Storage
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.maabhajan.app.R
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
import com.maabhajan.app.ui.theme.CreamSurfaceMuted
import com.maabhajan.app.ui.theme.LocalFontScale
import com.maabhajan.app.ui.theme.MaroonCardEnd
import com.maabhajan.app.ui.theme.MaroonCardMid
import com.maabhajan.app.ui.theme.MaroonCardStart
import com.maabhajan.app.ui.theme.MaroonDeep
import com.maabhajan.app.ui.theme.OfflineDotBright
import com.maabhajan.app.ui.theme.OfflineGreen
import com.maabhajan.app.ui.theme.SaffronBright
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
    onPlayBhajan: (Bhajan, List<Bhajan>) -> Unit,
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
        // ---- Velvet Maroon Header ----
        Surface(
            color = MaroonDeep,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, AmberGlow.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.bhajan_logo_art),
                        contentDescription = s.appTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = s.appTitle,
                        fontSize = (16.5f * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFFBF2),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        letterSpacing = 0.1.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(OfflineDotBright)
                        )
                        Text(
                            text = s.offlineSubtitle,
                            fontSize = (11.5f * scale).sp,
                            color = Color(0xFFEED2B3),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Warm Amber Add Button
                Surface(
                    onClick = onOpenAdd,
                    shape = RoundedCornerShape(14.dp),
                    color = SaffronPrimary,
                    shadowElevation = 3.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = s.addButton,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            s.addButton,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = (13 * scale).sp
                        )
                    }
                }

                HeaderIconPill(onClick = onOpenBell) {
                    Icon(
                        Icons.Rounded.NotificationsNone,
                        contentDescription = "Bell",
                        tint = Color(0xFFFFF5E4),
                        modifier = Modifier.size(20.dp)
                    )
                }
                HeaderIconPill(onClick = onToggleLanguage) {
                    Text(
                        s.languageToggle,
                        color = Color(0xFFFFF5E4),
                        fontWeight = FontWeight.Bold,
                        fontSize = (12.5f * scale).sp
                    )
                }
                HeaderIconPill(onClick = onCycleFontScale) {
                    Text(
                        "A+",
                        color = Color(0xFFFFF5E4),
                        fontWeight = FontWeight.Bold,
                        fontSize = (12.5f * scale).sp
                    )
                }
            }
        }

        // ---- Scrollable Body ----
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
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
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(CreamSurfaceMuted)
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

                        // Clickable Storage Saver Pill
                        Surface(
                            onClick = onOptimizeStorage,
                            shape = RoundedCornerShape(14.dp),
                            color = BadgeGoldBg.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, CreamBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Storage,
                                    contentDescription = "Storage",
                                    tint = MaroonDeep,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = formatSizeMb(totalSizeBytes),
                                    fontSize = (12 * scale).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaroonDeep
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                s.searchHint,
                                fontSize = (14.5f * scale).sp,
                                color = TextSecondary.copy(alpha = 0.8f)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = TextSecondary
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CreamCard,
                            unfocusedContainerColor = CreamCard,
                            focusedBorderColor = SaffronPrimary,
                            unfocusedBorderColor = CreamBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (visibleList.isEmpty()) {
                item(key = "empty") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CreamCard,
                        border = BorderStroke(1.dp, CreamBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 36.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.WbSunny,
                                contentDescription = null,
                                tint = SaffronPrimary.copy(alpha = 0.6f),
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = if (favoritesOnly) s.emptyFavorites else s.emptyLibrary,
                                fontSize = (15 * scale).sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(visibleList, key = { _, item -> item.id }) { index, bhajan ->
                    BhajanRowCard(
                        number = index + 1,
                        bhajan = bhajan,
                        isCurrent = currentBhajan?.id == bhajan.id,
                        isPlayingNow = currentBhajan?.id == bhajan.id && isPlaying,
                        onPlay = { onPlayBhajan(bhajan, if (favoritesOnly) visibleList else bhajans) },
                        onOpenMenu = { onOpenMenu(bhajan) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(28.dp)) }
        }
    }
}

@Composable
private fun HeaderIconPill(onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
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
    var dragPosMs by remember(bhajan?.id) { mutableStateOf<Float?>(null) }
    val effectiveDuration = durationMs.takeIf { it > 0L } ?: ((bhajan?.durationSec ?: 0L) * 1000L)
    val displayPos = dragPosMs?.toLong() ?: positionMs

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(28.dp), ambientColor = MaroonDeep, spotColor = MaroonDeep)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(listOf(MaroonCardStart, MaroonCardMid, MaroonCardEnd))
            )
            .border(1.dp, AmberGlow.copy(alpha = 0.28f), RoundedCornerShape(28.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.bhajan_logo_art),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.20f,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF7A220F).copy(alpha = 0.58f),
                            MaroonCardMid.copy(alpha = 0.72f),
                            MaroonCardEnd.copy(alpha = 0.88f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .size(210.dp)
                .background(
                    Brush.radialGradient(
                        listOf(AmberGlow.copy(alpha = 0.24f), SaffronBright.copy(alpha = 0.12f), Color.Transparent)
                    )
                )
        )

        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .shadow(8.dp, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, AmberGlow.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        .background(MaroonDeep),
                    contentAlignment = Alignment.Center
                ) {
                    val thumbPath = bhajan?.localThumbPath
                    if (!thumbPath.isNullOrBlank()) {
                        AsyncImage(
                            model = File(thumbPath),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            placeholder = painterResource(id = R.drawable.bhajan_logo_art),
                            error = painterResource(id = R.drawable.bhajan_logo_art),
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.bhajan_logo_art),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = if (isPlaying) 0.22f else 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isPlaying) OfflineDotBright else AmberGlow.copy(alpha = 0.8f))
                            )
                            Text(
                                text = if (isPlaying) s.statusPlaying else s.statusPaused,
                                fontSize = (10.5f * scale).sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFEBC8),
                                letterSpacing = 0.4.sp
                            )
                        }
                    }

                    Text(
                        text = bhajan?.title ?: s.appTitle,
                        fontSize = (19.5f * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFFBF2),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = (24 * scale).sp
                    )

                    if (bhajan != null) {
                        Text(
                            text = "${formatDurationSec(bhajan.durationSec)}  •  ${formatSizeMb(bhajan.sizeBytes)}",
                            fontSize = (12.5f * scale).sp,
                            color = Color(0xFFF0C99E)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Slider(
                    value = if (effectiveDuration > 0L) {
                        (displayPos.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
                    } else 0f,
                    onValueChange = { frac -> dragPosMs = frac * effectiveDuration.toFloat() },
                    onValueChangeFinished = {
                        dragPosMs?.let { onSeekTo(it.toLong()) }
                        dragPosMs = null
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = AmberGlow,
                        activeTrackColor = SaffronBright,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        formatDurationMs(displayPos),
                        fontSize = (12 * scale).sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFF0C99E)
                    )
                    Text(
                        formatDurationMs(effectiveDuration),
                        fontSize = (12 * scale).sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFF0C99E)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = { onSeekBy(-10_000L) }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Rounded.Replay10,
                        contentDescription = "-10s",
                        tint = Color(0xFFFFF2DF),
                        modifier = Modifier.size(30.dp)
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
                    Icon(
                        Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(AmberGlow.copy(alpha = if (isPlaying) 0.26f else 0.14f))
                    )
                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = AmberGlow,
                        shadowElevation = 10.dp,
                        modifier = Modifier.size(66.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color(0xFFFFE57F), SaffronBright, SaffronPrimary)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = MaroonDeep,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(onClick = { onSeekBy(10_000L) }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Rounded.Forward10,
                        contentDescription = "+10s",
                        tint = Color(0xFFFFF2DF),
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val repeatBg by animateColorAsState(
                    targetValue = if (repeatOne) SaffronPrimary else Color.White.copy(alpha = 0.12f),
                    animationSpec = tween(220),
                    label = "repeatBg"
                )
                Surface(
                    onClick = onToggleRepeatOne,
                    shape = RoundedCornerShape(16.dp),
                    color = repeatBg,
                    border = BorderStroke(
                        1.dp,
                        if (repeatOne) AmberGlow.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.18f)
                    ),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            Icons.Rounded.RepeatOne,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            s.repeatOne,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (14 * scale).sp
                        )
                    }
                }

                val timerLabel = when {
                    sleepRemainingSec != null -> formatDurationSec(sleepRemainingSec.toLong())
                    sleepAtEndOfTrack -> "1x"
                    else -> s.timer
                }
                val timerActive = sleepRemainingSec != null || sleepAtEndOfTrack
                val timerBg by animateColorAsState(
                    targetValue = if (timerActive) SaffronPrimary else Color.White.copy(alpha = 0.12f),
                    animationSpec = tween(220),
                    label = "timerBg"
                )
                Surface(
                    onClick = onOpenTimer,
                    shape = RoundedCornerShape(16.dp),
                    color = timerBg,
                    border = BorderStroke(
                        1.dp,
                        if (timerActive) AmberGlow.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.18f)
                    ),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            timerLabel,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (14 * scale).sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val scale = LocalFontScale.current
    val bg by animateColorAsState(
        targetValue = if (selected) SaffronPrimary else Color.Transparent,
        animationSpec = tween(180),
        label = "tabBg"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bg
    ) {
        Text(
            text = text,
            fontSize = (13 * scale).sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else TextPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun BhajanRowCard(
    number: Int,
    bhajan: Bhajan,
    isCurrent: Boolean,
    isPlayingNow: Boolean,
    onPlay: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val scale = LocalFontScale.current
    val bg by animateColorAsState(
        targetValue = if (isCurrent) Color(0xFFFFF0D4) else CreamCard,
        animationSpec = tween(200),
        label = "rowBg"
    )
    Surface(
        onClick = onPlay,
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(
            if (isCurrent) 1.5.dp else 1.dp,
            if (isCurrent) SaffronPrimary.copy(alpha = 0.85f) else CreamBorder
        ),
        shadowElevation = if (isCurrent) 4.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        if (isCurrent) Brush.linearGradient(listOf(SaffronBright, SaffronPrimary))
                        else Brush.linearGradient(listOf(BadgeGoldBg, Color(0xFFFAD88A)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isPlayingNow) {
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = "Playing",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Text(
                        text = number.toString(),
                        fontSize = (17 * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isCurrent) Color.White else MaroonDeep
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = bhajan.title,
                    fontSize = (16 * scale).sp,
                    fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = (21 * scale).sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = "Offline",
                        tint = OfflineGreen,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${formatDurationSec(bhajan.durationSec)}  •  ${formatSizeMb(bhajan.sizeBytes)}",
                        fontSize = (12.5f * scale).sp,
                        color = TextSecondary
                    )
                    if (bhajan.isFavorite) {
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            Icons.Rounded.Favorite,
                            contentDescription = "Favorite",
                            tint = Color(0xFFD32F2F),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            IconButton(onClick = onOpenMenu, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "Menu",
                    tint = TextSecondary
                )
            }
        }
    }
}
