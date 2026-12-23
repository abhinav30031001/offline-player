package com.maabhajan.app.player

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.maabhajan.app.MaaBhajanApp
import com.maabhajan.app.MainActivity
import java.util.concurrent.ConcurrentHashMap

/**
 * Foreground MediaSessionService so bhajans keep playing cleanly with screen off,
 * lockscreen controls stay synced with Repeat 1 state, and notification cards get
 * a dynamic per-bhajan dominant color tint on Android 8–12 / ColorOS / Realme UI
 * (while preserving Android 13+ blurred artwork cards untouched).
 */
class BhajanPlayerService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var packageValidator: PackageValidator

    @UnstableApi
    private class ColoredMediaNotificationProvider(
        context: Context
    ) : MediaNotification.Provider {
        private val delegate = DefaultMediaNotificationProvider.Builder(context)
            .setChannelId(MaaBhajanApp.PLAYBACK_CHANNEL_ID)
            .build()
        private val colorCache = ConcurrentHashMap<String, Int>()

        override fun createNotification(
            mediaSession: MediaSession,
            customLayout: ImmutableList<CommandButton>,
            actionFactory: MediaNotification.ActionFactory,
            onNotificationChangedCallback: MediaNotification.Provider.Callback
        ): MediaNotification {
            val mediaNotif = delegate.createNotification(
                mediaSession,
                customLayout,
                actionFactory,
                onNotificationChangedCallback
            )
            val currentItem = mediaSession.player.currentMediaItem
            val cacheKey = currentItem?.mediaId ?: "default"
            val artBytes = currentItem?.mediaMetadata?.artworkData
            val tint = if (artBytes != null && artBytes.isNotEmpty()) {
                colorCache.getOrPut("$cacheKey:${artBytes.size}") {
                    extractNotificationTint(artBytes)
                }
            } else {
                DEFAULT_MAROON
            }
            val notification = mediaNotif.notification
            notification.color = tint
            notification.extras.putBoolean(Notification.EXTRA_COLORIZED, true)
            return mediaNotif
        }

        override fun handleCustomCommand(
            session: MediaSession,
            action: String,
            extras: Bundle
        ): Boolean = delegate.handleCustomCommand(session, action, extras)

        private fun extractNotificationTint(bytes: ByteArray): Int {
            return runCatching {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = 8
                    inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    ?: return@runCatching DEFAULT_MAROON
                val hsv = FloatArray(3)
                var rSum = 0.0
                var gSum = 0.0
                var bSum = 0.0
                var wSum = 0.0
                val w = bmp.width
                val h = bmp.height
                val step = maxOf(1, minOf(w, h) / 24)
                for (y in 0 until h step step) {
                    for (x in 0 until w step step) {
                        val px = bmp.getPixel(x, y)
                        Color.colorToHSV(px, hsv)
                        val sat = hsv[1]
                        val valB = hsv[2]
                        if (valB < 0.12f || (sat < 0.12f && valB > 0.85f)) continue
                        val weight = 0.25 + sat * 0.75
                        rSum += Color.red(px) * weight
                        gSum += Color.green(px) * weight
                        bSum += Color.blue(px) * weight
                        wSum += weight
                    }
                }
                bmp.recycle()
                if (wSum <= 0.0) return@runCatching DEFAULT_MAROON

                val avgR = (rSum / wSum).toInt().coerceIn(0, 255)
                val avgG = (gSum / wSum).toInt().coerceIn(0, 255)
                val avgB = (bSum / wSum).toInt().coerceIn(0, 255)
                Color.RGBToHSV(avgR, avgG, avgB, hsv)
                // Keep text crisp white on Android 11 while letting the artwork hue shine through
                hsv[1] = hsv[1].coerceIn(0.35f, 0.82f)
                hsv[2] = hsv[2].coerceIn(0.24f, 0.48f)
                Color.HSVToColor(hsv)
            }.getOrDefault(DEFAULT_MAROON)
        }

        companion object {
            private const val DEFAULT_MAROON = 0xFF5D1810.toInt()
        }
    }

    private fun buildRepeatButton(repeatOne: Boolean): CommandButton {
        return CommandButton.Builder()
            .setDisplayName(if (repeatOne) "Repeat 1: ON" else "Repeat: All")
            .setSessionCommand(CUSTOM_TOGGLE_REPEAT)
            .setIconResId(
                if (repeatOne) android.R.drawable.ic_media_rew
                else android.R.drawable.ic_menu_rotate
            )
            .setEnabled(true)
            .build()
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        setMediaNotificationProvider(ColoredMediaNotificationProvider(this))
        packageValidator = PackageValidator(this)
        val app = application as MaaBhajanApp
        val playerManager = app.playerManager

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, playerManager.player)
            .setSessionActivity(openAppIntent)
            .setCustomLayout(listOf(buildRepeatButton(playerManager.repeatOne.value)))
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    val isTrusted = controller.packageName == packageName ||
                        packageValidator.isTrusted(controller)
                    if (!isTrusted) {
                        return MediaSession.ConnectionResult.reject()
                    }
                    val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                        .buildUpon()
                        .add(CUSTOM_TOGGLE_REPEAT)
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(commands)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle
                ): ListenableFuture<SessionResult> {
                    if (customCommand.customAction == ACTION_TOGGLE_REPEAT) {
                        playerManager.toggleRepeatOne()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
                }
            })
            .build()

        playerManager.onRepeatModeChanged = { isRepeatOne ->
            mediaSession?.setCustomLayout(listOf(buildRepeatButton(isRepeatOne)))
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        val app = application as? MaaBhajanApp
        app?.playerManager?.onRepeatModeChanged = null
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_TOGGLE_REPEAT = "com.maabhajan.app.ACTION_TOGGLE_REPEAT"
        val CUSTOM_TOGGLE_REPEAT = SessionCommand(ACTION_TOGGLE_REPEAT, Bundle.EMPTY)
    }
}
