package dev.cluvex.strata.core.task

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.cluvex.strata.MainActivity
import dev.cluvex.strata.R
import java.util.Collections

object TaskNotifier {

    private const val CHANNEL = "strata_tasks"
    const val SUMMARY_ID = 4200
    private const val BASE_ID = 4201
    private const val GROUP = "strata_tasks_group"
    const val ACTION_CANCEL = "dev.cluvex.strata.action.CANCEL_TASK"
    const val EXTRA_TASK_ID = "task_id"

    @Volatile
    var cancelHandler: ((Long) -> Unit)? = null

    @Volatile
    private var running = false

    private val activeIds = Collections.synchronizedSet(LinkedHashSet<Long>())

    private fun notificationId(taskId: Long): Int = BASE_ID + ((taskId - 1).toInt() % 1000)

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.task_channel_name), NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                },
            )
        }
    }

    fun buildSummary(context: Context, count: Int): Notification {
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val summary = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.task_channel_name))
            .setContentText(count.toString())
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(open)
            .setGroup(GROUP)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .build()
        summary.flags = summary.flags or Notification.FLAG_GROUP_SUMMARY
        return summary
    }

    fun buildNotification(
        context: Context,
        taskId: Long,
        title: String,
        detail: String,
        indeterminate: Boolean,
        fraction: Float,
        cancellable: Boolean,
    ): Notification {
        ensureChannel(context)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
            flags,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(detail)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(open)
            .setGroup(GROUP)
        if (cancellable) {
            val cancel = PendingIntent.getBroadcast(
                context,
                notificationId(taskId),
                Intent(context, TaskCancelReceiver::class.java)
                    .setAction(ACTION_CANCEL)
                    .putExtra(EXTRA_TASK_ID, taskId),
                flags,
            )
            builder.addAction(0, context.getString(R.string.explorer_task_cancel), cancel)
        }
        if (indeterminate) {
            builder.setProgress(0, 0, true)
        } else {
            builder.setProgress(100, (fraction.coerceIn(0f, 1f) * 100).toInt(), false)
        }
        return builder.build()
    }

    private fun startService(app: Context) {
        val intent = Intent(app, TaskService::class.java).setAction(TaskService.ACTION_UPDATE)
        if (running) {
            runCatching { app.startService(intent) }
        } else {
            val started = runCatching { ContextCompat.startForegroundService(app, intent) }.isSuccess
            if (started) running = true
        }
    }

    fun show(
        context: Context,
        taskId: Long,
        title: String,
        detail: String,
        indeterminate: Boolean,
        fraction: Float,
        cancellable: Boolean,
    ) {
        ensureChannel(context)
        val app = context.applicationContext
        activeIds.add(taskId)
        startService(app)
        val manager = app.getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            manager.notify(
                notificationId(taskId),
                buildNotification(app, taskId, title, detail, indeterminate, fraction, cancellable),
            )
        }
    }

    fun clear(context: Context, taskId: Long) {
        val app = context.applicationContext
        activeIds.remove(taskId)
        val manager = app.getSystemService(NotificationManager::class.java)
        runCatching { manager?.cancel(notificationId(taskId)) }
        val count = activeIds.size
        if (count <= 0) {
            running = false
            runCatching { app.stopService(Intent(app, TaskService::class.java)) }
            runCatching { manager?.cancel(SUMMARY_ID) }
        } else {
            runCatching { manager?.notify(SUMMARY_ID, buildSummary(app, count)) }
        }
    }

    fun triggerCancel(taskId: Long) {
        cancelHandler?.invoke(taskId)
    }

    fun activeCount(): Int = activeIds.size
}

class TaskService : Service() {

    companion object {
        const val ACTION_UPDATE = "dev.cluvex.strata.action.UPDATE_TASK"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = TaskNotifier.buildSummary(this, TaskNotifier.activeCount().coerceAtLeast(1))
        startForeground(TaskNotifier.SUMMARY_ID, notification)
        return START_NOT_STICKY
    }
}

class TaskCancelReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val id = intent?.getLongExtra(TaskNotifier.EXTRA_TASK_ID, -1L) ?: -1L
        if (id >= 0L) TaskNotifier.triggerCancel(id)
    }
}
