package com.example.customizedincomingcall.core

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.customizedincomingcall.R
import com.example.customizedincomingcall.util.Permissions

object AppNotifications {
    const val CHANNEL_INCOMING = "fake_call_incoming"
    const val CHANNEL_ONGOING = "fake_call_ongoing"
    private const val NOTIFICATION_ID = 1001
    const val ACTION_END_CALL = "com.example.customizedincomingcall.END_FAKE_CALL"
    const val ACTION_ANSWER_CALL = "com.example.customizedincomingcall.ANSWER_FAKE_CALL"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)

        val incoming = NotificationChannel(
            CHANNEL_INCOMING,
            "模拟来电",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "定时或一键触发的模拟来电提醒"
            enableVibration(true)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val ongoing = NotificationChannel(
            CHANNEL_ONGOING,
            "模拟通话中",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "模拟来电进行中的后台通知"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(incoming)
        manager.createNotificationChannel(ongoing)
    }

    fun showIncoming(
        context: Context,
        name: String,
        number: String,
        fullScreenIntent: PendingIntent,
        contentIntent: PendingIntent,
        endIntent: PendingIntent,
    ) {
        if (!Permissions.hasNotification(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_INCOMING)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle(name)
            .setContentText(number)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(fullScreenIntent, true)
            .setContentIntent(contentIntent)
            .addAction(android.R.drawable.ic_menu_call, "接听", answerBroadcastIntent(context))
            .addAction(R.drawable.ic_stat_call, "结束", endIntent)
            .setOngoing(true)
            .build()
        (context.getSystemService(NotificationManager::class.java))
            .notify(NOTIFICATION_ID, notification)
    }

    fun showOngoing(
        context: Context,
        name: String,
        contentIntent: PendingIntent,
        endIntent: PendingIntent,
    ) {
        if (!Permissions.hasNotification(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle("模拟通话中")
            .setContentText(name)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setContentIntent(contentIntent)
            .addAction(R.drawable.ic_stat_call, "结束", endIntent)
            .setOngoing(true)
            .build()
        (context.getSystemService(NotificationManager::class.java))
            .notify(NOTIFICATION_ID, notification)
    }

    fun cancel(context: Context) {
        (context.getSystemService(NotificationManager::class.java)).cancel(NOTIFICATION_ID)
    }

    fun endBroadcastIntent(context: Context): PendingIntent {
        val intent = Intent(ACTION_END_CALL).setPackage(context.packageName)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, 3, intent, flags)
    }

    fun answerBroadcastIntent(context: Context): PendingIntent {
        val intent = Intent(ACTION_ANSWER_CALL).setPackage(context.packageName)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, 5, intent, flags)
    }
}
