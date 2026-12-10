package com.example.customizedincomingcall.core

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.example.customizedincomingcall.R
import com.example.customizedincomingcall.data.AppRepository
import com.example.customizedincomingcall.data.CallerProfile

/**
 * 前台服务：在收到定时闹钟时启动，借前台服务的可见性把来电 Activity 拉到前台，
 * 绕过 Android 10+ 对后台启动 Activity 的限制。来电结束后自行停止。
 */
class FakeCallService : LifecycleService() {

    companion object {
        const val ACTION_START = "com.example.customizedincomingcall.FGS_START"
        const val ACTION_STOP = "com.example.customizedincomingcall.FGS_STOP"
        const val EXTRA_PROFILE_ID = "profile_id"
        const val EXTRA_SCHEDULE_ID = "schedule_id"
        private const val FG_NOTIFICATION_ID = 2002

        fun start(context: Context, profile: CallerProfile, scheduleId: String?) {
            val intent = Intent(context, FakeCallService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PROFILE_ID, profile.id)
                putExtra(EXTRA_SCHEDULE_ID, scheduleId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            // 服务会自行观察 FakeCallController.state，来电结束进入 IDLE 后自动 stopSelf。
            // 这里仅作为兜底：服务仍在运行时直接 stopService 是安全的（不需新建服务）。
            try {
                context.stopService(Intent(context, FakeCallService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_STOP -> stopSelf()
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        FakeCallController.init(this)
        val profileId = intent.getStringExtra(EXTRA_PROFILE_ID)
        val scheduleId = intent.getStringExtra(EXTRA_SCHEDULE_ID)
        val repo = AppRepository(this)
        val profile = repo.profiles.firstOrNull { it.id == profileId }
            ?: repo.profiles.firstOrNull()
            ?: run { stopSelf(); return }

        // 先把自己提升为前台服务，获得启动 Activity 的豁免
        startForeground(FG_NOTIFICATION_ID, buildNotification(profile))

        // 真正开始响铃/震动（若已被真实来电占用则不弹界面）
        val started = FakeCallController.startIncoming(profile, scheduleId)
        if (!started) {
            stopSelf()
            return
        }

        // 前台服务处于可见状态，此时启动 Activity 是被允许的
        bringUiToFront()

        // 来电结束（接听/拒接/超时/让位）后自动停止服务，避免残留前台通知。
        lifecycleScope.launch {
            FakeCallController.state
                .filter { it.phase == CallPhase.IDLE }
                .first()
            stopSelf()
        }
    }

    private fun bringUiToFront() {
        val intent = Intent(this, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            // 极端情况下仍被拦截：全屏意图通知作为兜底（锁屏可弹）
        }
    }

    private fun buildNotification(profile: CallerProfile): Notification {
        val openIntent = Intent(this, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val content = PendingIntent.getActivity(this, 4, openIntent, flags)
        // 这条只是前台服务的保活通知，不显示来电者信息，避免锁屏上出现两条重复通知而露馅。
        return NotificationCompat.Builder(this, AppNotifications.CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle("来电服务运行中")
            .setContentText("")
            .setContentIntent(content)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }
}
