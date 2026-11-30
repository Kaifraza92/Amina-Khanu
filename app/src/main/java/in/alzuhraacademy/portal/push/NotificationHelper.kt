package `in`.alzuhraacademy.portal.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.R
import `in`.alzuhraacademy.portal.MainActivity
import `in`.alzuhraacademy.portal.core.config.AppConfig

object NotificationHelper {

    const val EXTRA_PUSH_TYPE = "type"
    const val EXTRA_PUSH_URL = "url"
    const val EXTRA_PUSH_BATCH_ID = "batch_id"
    const val EXTRA_PUSH_MESSAGE_ID = "message_id"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val alertsChannel = NotificationChannel(
            AppConfig.CHANNEL_ALERTS,
            context.getString(R.string.notif_channel_alerts_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_alerts_desc)
            enableLights(true)
            lightColor = Color.WHITE
            enableVibration(true)
        }

        val chatChannel = NotificationChannel(
            AppConfig.CHANNEL_CHAT_MESSAGES,
            context.getString(R.string.notif_channel_chat_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_chat_desc)
            enableLights(true)
            lightColor = Color.WHITE
            enableVibration(true)
        }

        val announcementsChannel = NotificationChannel(
            AppConfig.CHANNEL_ANNOUNCEMENTS,
            context.getString(R.string.notif_channel_announcements_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_announcements_desc)
        }

        nm.createNotificationChannels(listOf(alertsChannel, chatChannel, announcementsChannel))
    }

    fun showChatNotification(
        context: Context,
        batchId: Int,
        circleTitle: String,
        senderName: String,
        body: String,
        targetUrl: String?,
        messageId: String?
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_PUSH_TYPE, "chat_message")
            putExtra(EXTRA_PUSH_BATCH_ID, batchId.toString())
            if (!targetUrl.isNullOrBlank()) putExtra(EXTRA_PUSH_URL, targetUrl)
            if (!messageId.isNullOrBlank()) putExtra(EXTRA_PUSH_MESSAGE_ID, messageId)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            10_000 + batchId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sender = Person.Builder().setName(senderName.ifBlank { circleTitle }).build()
        val style = NotificationCompat.MessagingStyle(Person.Builder().setName("You").build())
            .setConversationTitle(circleTitle)
            .addMessage(body, System.currentTimeMillis(), sender)

        val notification = NotificationCompat.Builder(context, AppConfig.CHANNEL_CHAT_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_alzuhra)
            .setColor(Color.parseColor("#09090B"))
            .setStyle(style)
            .setContentTitle(circleTitle)
            .setContentText("$senderName: $body")
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup("batch_$batchId")
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(10_000 + batchId, notification)
    }

    fun showGeneralNotification(
        context: Context,
        type: String,
        title: String,
        body: String,
        targetUrl: String?,
        batchId: String?
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val channelId = when (type) {
            "announcement", "notice", "leaderboard" -> AppConfig.CHANNEL_ANNOUNCEMENTS
            else -> AppConfig.CHANNEL_ALERTS
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_PUSH_TYPE, type)
            if (!targetUrl.isNullOrBlank()) putExtra(EXTRA_PUSH_URL, targetUrl)
            if (!batchId.isNullOrBlank()) putExtra(EXTRA_PUSH_BATCH_ID, batchId)
        }

        val notifId = (title.hashCode() xor body.hashCode()).and(0x7FFF) + 20_000
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_alzuhra)
            .setColor(Color.parseColor("#09090B"))
            .setContentTitle(title.ifBlank { context.getString(R.string.app_name) })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
