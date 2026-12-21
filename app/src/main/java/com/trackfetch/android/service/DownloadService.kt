package com.trackfetch.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.trackfetch.android.MainActivity
import com.trackfetch.android.R
import com.trackfetch.android.TrackFetchApplication
import com.trackfetch.android.job.DownloadState
import com.trackfetch.android.job.JobPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground service of type `dataSync` that keeps a download alive while the
 * app is backgrounded and mirrors the run progress into a notification.
 *
 * Android 15 limits `dataSync` foreground services to a few hours per day and
 * pauses them if the limit is reached. The run state lives in the Application,
 * so a paused/stopped service never loses already downloaded files; the user
 * can resume by starting the missing songs again.
 */
class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observeJob: Job? = null
    private var lastState: DownloadState? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            controller().cancel()
            return START_NOT_STICKY
        }
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(controller().state.value),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        observeJob?.cancel()
        observeJob = scope.launch {
            controller().state.collectLatest { state ->
                lastState = state
                if (state.phase == JobPhase.Finished || state.phase == JobPhase.Idle) {
                    ServiceCompat.stopForeground(this@DownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    notificationManager().notify(NOTIFICATION_ID, buildNotification(state))
                }
            }
        }
        return START_NOT_STICKY
    }

    /** Android 15: dataSync quota exhausted. Stop honestly; files stay intact. */
    override fun onTimeout(startId: Int) {
        controller().cancel()
        stopSelf()
    }

    override fun onDestroy() {
        observeJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun controller() = (application as TrackFetchApplication).container.downloads

    private fun notificationManager(): NotificationManager =
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.download_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.download_channel_description)
            setShowBadge(false)
        }
        notificationManager().createNotificationChannel(channel)
    }

    private fun buildNotification(state: DownloadState): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val text = when (state.phase) {
            JobPhase.Preparing -> getString(R.string.notification_preparing)
            JobPhase.Running -> getString(R.string.notification_progress, state.completed, state.total)
            JobPhase.Stopping -> getString(R.string.notification_stopping)
            else -> getString(R.string.notification_finished)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(state.phase != JobPhase.Finished && state.phase != JobPhase.Idle)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)

        if (state.total > 0) {
            builder.setProgress(state.total, state.completed.coerceIn(0, state.total), false)
        }

        if (state.phase == JobPhase.Running) {
            builder.addAction(0, getString(R.string.stop), stopIntent())
        }
        return builder.build()
    }

    private fun stopIntent(): PendingIntent = PendingIntent.getService(
        this,
        1,
        Intent(this, DownloadService::class.java).setAction(ACTION_STOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val CHANNEL_ID = "downloads"
        private const val NOTIFICATION_ID = 101
        const val ACTION_START = "com.trackfetch.android.action.START"
        const val ACTION_STOP = "com.trackfetch.android.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, DownloadService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DownloadService::class.java))
        }
    }
}
