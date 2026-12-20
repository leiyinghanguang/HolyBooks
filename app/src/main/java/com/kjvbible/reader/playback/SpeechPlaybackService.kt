package com.kjvbible.reader.playback

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.kjvbible.reader.MainActivity
import com.kjvbible.reader.R
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

internal enum class SpeechMediaCommand {
    PLAY,
    PAUSE,
    PREVIOUS,
    NEXT,
    STOP,
}

internal object SpeechMediaCommandBus {
    private val channel = Channel<SpeechMediaCommand>(Channel.BUFFERED)
    val commands = channel.receiveAsFlow()

    fun dispatch(command: SpeechMediaCommand) {
        channel.trySend(command)
    }
}

internal data class SpeechMediaInfo(
    val playing: Boolean,
    val loading: Boolean,
    val title: String,
    val subtitle: String,
)

/** Keeps narration alive in the background with a media session and system media controls. */
class SpeechPlaybackService : Service() {
    private lateinit var mediaSession: MediaSession
    private var currentInfo = SpeechMediaInfo(false, false, "", "")
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        currentInfo = SpeechMediaInfo(
            playing = false,
            loading = false,
            title = getString(R.string.app_name),
            subtitle = getString(R.string.app_name),
        )
        createNotificationChannel()
        mediaSession = MediaSession(this, MEDIA_SESSION_TAG).apply {
            setSessionActivity(openAppPendingIntent())
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    SpeechMediaCommandBus.dispatch(SpeechMediaCommand.PLAY)
                }

                override fun onPause() {
                    SpeechMediaCommandBus.dispatch(SpeechMediaCommand.PAUSE)
                }

                override fun onSkipToPrevious() {
                    SpeechMediaCommandBus.dispatch(SpeechMediaCommand.PREVIOUS)
                }

                override fun onSkipToNext() {
                    SpeechMediaCommandBus.dispatch(SpeechMediaCommand.NEXT)
                }

                override fun onStop() {
                    SpeechMediaCommandBus.dispatch(SpeechMediaCommand.STOP)
                    stopPlayback()
                }
            })
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SYNC -> {
                currentInfo = SpeechMediaInfo(
                    playing = intent.getBooleanExtra(EXTRA_PLAYING, false),
                    loading = intent.getBooleanExtra(EXTRA_LOADING, false),
                    title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.app_name),
                    subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: getString(R.string.app_name),
                )
                publish(currentInfo)
            }

            ACTION_PLAY -> dispatchMediaCommand(SpeechMediaCommand.PLAY)
            ACTION_PAUSE -> dispatchMediaCommand(SpeechMediaCommand.PAUSE)
            ACTION_PREVIOUS -> dispatchMediaCommand(SpeechMediaCommand.PREVIOUS)
            ACTION_NEXT -> dispatchMediaCommand(SpeechMediaCommand.NEXT)
            ACTION_STOP -> {
                SpeechMediaCommandBus.dispatch(SpeechMediaCommand.STOP)
                stopPlayback()
            }
        }
        return START_NOT_STICKY
    }

    private fun dispatchMediaCommand(command: SpeechMediaCommand) {
        publish(currentInfo)
        SpeechMediaCommandBus.dispatch(command)
    }

    private fun publish(info: SpeechMediaInfo) {
        currentInfo = info
        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, info.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, info.subtitle)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, getString(R.string.app_name))
            .build()
        mediaSession.setMetadata(metadata)

        val state = when {
            info.loading -> PlaybackState.STATE_BUFFERING
            info.playing -> PlaybackState.STATE_PLAYING
            else -> PlaybackState.STATE_PAUSED
        }
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_STOP or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_SKIP_TO_NEXT
        mediaSession.setPlaybackState(
            PlaybackState.Builder()
                .setActions(actions)
                .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build(),
        )
        if (!mediaSession.isActive) mediaSession.isActive = true

        updateWakeLock(info.playing || info.loading)
        val notification = buildNotification(info)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(info: SpeechMediaInfo): Notification {
        val playingOrLoading = info.playing || info.loading
        val toggleAction = if (playingOrLoading) ACTION_PAUSE else ACTION_PLAY
        val toggleIcon = if (playingOrLoading) R.drawable.ic_media_pause else R.drawable.ic_media_play
        val toggleLabel = getString(if (playingOrLoading) R.string.pause_speech else R.string.resume_speech)

        val previous = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_media_previous),
            getString(R.string.previous_chapter),
            servicePendingIntent(ACTION_PREVIOUS, REQUEST_PREVIOUS),
        ).build()
        val toggle = Notification.Action.Builder(
            Icon.createWithResource(this, toggleIcon),
            toggleLabel,
            servicePendingIntent(toggleAction, REQUEST_TOGGLE),
        ).build()
        val next = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_media_next),
            getString(R.string.next_chapter),
            servicePendingIntent(ACTION_NEXT, REQUEST_NEXT),
        ).build()
        val stop = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_media_stop),
            getString(R.string.stop_speech),
            servicePendingIntent(ACTION_STOP, REQUEST_STOP),
        ).build()

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_scripture)
            .setContentTitle(info.title.ifBlank { getString(R.string.app_name) })
            .setContentText(info.subtitle)
            .setContentIntent(openAppPendingIntent())
            .setDeleteIntent(servicePendingIntent(ACTION_STOP, REQUEST_STOP))
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setOngoing(playingOrLoading)
            .setAutoCancel(false)
            .addAction(previous)
            .addAction(toggle)
            .addAction(next)
            .addAction(stop)
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return builder.build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.playback_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.playback_channel_description)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, SpeechPlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            REQUEST_OPEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    @SuppressLint("WakelockTimeout")
    private fun updateWakeLock(keepAwake: Boolean) {
        if (keepAwake) {
            val lock = wakeLock ?: (getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
                .apply { setReferenceCounted(false) })
            wakeLock = lock
            if (!lock.isHeld) lock.acquire()
        } else {
            wakeLock?.takeIf { it.isHeld }?.release()
        }
    }

    private fun stopPlayback() {
        updateWakeLock(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        updateWakeLock(false)
        if (::mediaSession.isInitialized) {
            mediaSession.isActive = false
            mediaSession.release()
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "scripture_narration"
        private const val NOTIFICATION_ID = 7105
        private const val MEDIA_SESSION_TAG = "HolyBooksNarration"
        private const val WAKE_LOCK_TAG = "HolyBooks:Narration"
        private const val ACTION_SYNC = "com.kjvbible.reader.action.SYNC_PLAYBACK"
        private const val ACTION_PLAY = "com.kjvbible.reader.action.PLAY"
        private const val ACTION_PAUSE = "com.kjvbible.reader.action.PAUSE"
        private const val ACTION_PREVIOUS = "com.kjvbible.reader.action.PREVIOUS"
        private const val ACTION_NEXT = "com.kjvbible.reader.action.NEXT"
        private const val ACTION_STOP = "com.kjvbible.reader.action.STOP"
        private const val EXTRA_PLAYING = "playing"
        private const val EXTRA_LOADING = "loading"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        private const val REQUEST_OPEN = 7101
        private const val REQUEST_PREVIOUS = 7102
        private const val REQUEST_TOGGLE = 7103
        private const val REQUEST_NEXT = 7104
        private const val REQUEST_STOP = 7105

        internal fun update(context: Context, info: SpeechMediaInfo) {
            val intent = Intent(context, SpeechPlaybackService::class.java).apply {
                action = ACTION_SYNC
                putExtra(EXTRA_PLAYING, info.playing)
                putExtra(EXTRA_LOADING, info.loading)
                putExtra(EXTRA_TITLE, info.title)
                putExtra(EXTRA_SUBTITLE, info.subtitle)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        internal fun stop(context: Context) {
            context.stopService(Intent(context, SpeechPlaybackService::class.java))
        }
    }
}
