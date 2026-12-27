package com.example.service

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.data.ScheduledTask

private const val CHANNEL_ID = "humu_scheduled_tasks"
const val ACTION_FIRE_TASK = "com.aistudio.humu.kxrqvn.FIRE_SCHEDULED_TASK"

class ScheduledTaskReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE_TASK) return
        val title = intent.getStringExtra("title").orEmpty().ifBlank { "Raisa Reminder" }
        val detail = intent.getStringExtra("detail").orEmpty().ifBlank { "নির্ধারিত সময় হয়েছে!" }
        val taskId = intent.getStringExtra("task_id").orEmpty().hashCode()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Raisa Scheduled Tasks",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(channel)
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(detail)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        nm.notify(taskId, notif)
    }
}

object TaskScheduler {
    fun schedule(context: Context, task: ScheduledTask) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ScheduledTaskReceiver::class.java).apply {
            action = ACTION_FIRE_TASK
            putExtra("task_id", task.id)
            putExtra("title", task.title)
            putExtra("detail", task.detail)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            task.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, task.triggerAtMillis, pi)
        }
    }

    fun cancel(context: Context, taskId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ScheduledTaskReceiver::class.java).apply {
            action = ACTION_FIRE_TASK
        }
        val pi = PendingIntent.getBroadcast(
            context,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am.cancel(pi)
        }
    }
}
