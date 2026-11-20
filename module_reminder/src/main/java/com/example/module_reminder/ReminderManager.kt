package com.example.module_reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/**
 * 通知中心的底层能力：渠道创建 + 发送/取消通知。
 */
class ReminderManager(private val context: Context) {

    private val manager: NotificationManager? =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    init {
        createChannel()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "食材过期提醒",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "提醒冰箱里有食材即将过期或已经过期"
                enableVibration(true)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    fun showReminderNotification(title: String, content: String, notificationId: Int = NOTIFY_ID) {
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_expiry_notify)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(launchIntent())

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // 用户拒绝通知权限时静默失败，不影响主流程
        }
    }

    fun cancel(notificationId: Int = NOTIFY_ID) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    private fun launchIntent(): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: return null
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        return PendingIntent.getActivity(
            context,
            1001,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    companion object {
        const val CHANNEL_ID = "fridge_expiry_channel"
        const val NOTIFY_ID = 2001
    }
}
