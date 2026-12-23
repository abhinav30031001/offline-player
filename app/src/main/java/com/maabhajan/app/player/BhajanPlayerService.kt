package com.maabhajan.app.player

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.maabhajan.app.MaaBhajanApp
import com.maabhajan.app.MainActivity

/**
 * Foreground MediaSessionService so bhajans keep playing cleanly with screen off
 * and lockscreen controls stay synced with Repeat 1 state.
 */
class BhajanPlayerService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var packageValidator: PackageValidator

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

    override fun onCreate() {
        super.onCreate()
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
