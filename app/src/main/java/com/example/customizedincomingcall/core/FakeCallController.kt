package com.example.customizedincomingcall.core

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.getSystemService
import com.example.customizedincomingcall.data.AppRepository
import com.example.customizedincomingcall.data.CallRecord
import com.example.customizedincomingcall.data.CallerProfile
import com.example.customizedincomingcall.data.RecordType
import com.example.customizedincomingcall.util.Permissions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class CallPhase { IDLE, RINGING, IN_CALL }

data class CallUiState(
    val phase: CallPhase = CallPhase.IDLE,
    val profile: CallerProfile? = null,
    val elapsedSeconds: Long = 0,
    val scheduleId: String? = null,
)

object FakeCallController {

    private val _state = MutableStateFlow(CallUiState())
    val state: StateFlow<CallUiState> = _state.asStateFlow()

    private var appContext: Context? = null
    private val handler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var telephonyManager: TelephonyManager? = null
    private var phoneCallback: PhoneCallback? = null

    private var callStartElapsed = 0L
    private val timeoutRunnable = Runnable {
        if (_state.value.phase == CallPhase.RINGING) {
            endCall(RecordType.MISSED)
        }
    }
    private val tickRunnable = object : Runnable {
        override fun run() {
            if (_state.value.phase == CallPhase.IN_CALL) {
                val seconds = (SystemClock.elapsedRealtime() - callStartElapsed) / 1000
                _state.value = _state.value.copy(elapsedSeconds = seconds)
                handler.postDelayed(this, 1000)
            }
        }
    }

    fun init(context: Context) {
        appContext = context.applicationContext
        AppNotifications.createChannels(appContext!!)
    }

    /** 返回 false 表示本次被跳过（已有模拟来电/真实电话/通话中）。 */
    @Synchronized
    fun startIncoming(profile: CallerProfile, scheduleId: String? = null): Boolean {
        val context = appContext ?: return false

        // Q28：已有模拟来电在进行时，忽略新触发，不叠加不打断
        if (_state.value.phase != CallPhase.IDLE) return false

        if (isRealCallActive(context)) {
            saveRecord(profile, RecordType.SKIPPED, 0)
            return false
        }

        releaseAll()
        _state.value = CallUiState(
            phase = CallPhase.RINGING,
            profile = profile,
            scheduleId = scheduleId,
        )

        acquireWakeLock(context)
        startRinging(context, profile)
        registerPhoneState(context)
        showIncomingNotification(context, profile)

        val duration = AppRepository(context).settings.ringDurationSeconds
        handler.removeCallbacks(timeoutRunnable)
        handler.postDelayed(timeoutRunnable, duration * 1000L)
        return true
    }

    fun answer() {
        if (_state.value.phase != CallPhase.RINGING) return
        val context = appContext ?: return
        stopRinging()
        callStartElapsed = SystemClock.elapsedRealtime()
        _state.value = _state.value.copy(phase = CallPhase.IN_CALL, elapsedSeconds = 0)
        handler.removeCallbacks(timeoutRunnable)
        handler.removeCallbacks(tickRunnable)
        handler.post(tickRunnable)
        showOngoingNotification(context)
    }

    fun endCall(type: RecordType = RecordType.ANSWERED) {
        val context = appContext ?: return
        val current = _state.value
        if (current.phase == CallPhase.IDLE) return

        val duration = if (type == RecordType.ANSWERED && current.phase == CallPhase.IN_CALL) {
            (SystemClock.elapsedRealtime() - callStartElapsed) / 1000
        } else {
            0
        }
        current.profile?.let { saveRecord(it, type, duration) }

        releaseAll()
        AppNotifications.cancel(context)
        _state.value = CallUiState()
        FakeCallService.stop(context)
    }

    fun endByNotification() {
        val phase = _state.value.phase
        if (phase == CallPhase.IDLE) return
        endCall(if (phase == CallPhase.IN_CALL) RecordType.ANSWERED else RecordType.REJECTED)
    }

    private fun showIncomingNotification(context: Context, profile: CallerProfile) {
        val openIntent = Intent(context, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val full = PendingIntent.getActivity(context, 1, openIntent, flags)
        val content = PendingIntent.getActivity(context, 2, openIntent, flags)
        AppNotifications.showIncoming(
            context,
            profile.name,
            profile.number,
            full,
            content,
            AppNotifications.endBroadcastIntent(context),
        )
    }

    private fun showOngoingNotification(context: Context) {
        val name = _state.value.profile?.name ?: "模拟通话"
        val openIntent = Intent(context, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val content = PendingIntent.getActivity(context, 2, openIntent, flags)
        AppNotifications.showOngoing(
            context,
            name,
            content,
            AppNotifications.endBroadcastIntent(context),
        )
    }

    private fun startRinging(context: Context, profile: CallerProfile) {
        val settings = AppRepository(context).settings
        val dnd = Permissions.isDnd(context)

        // Q27=C：勿扰模式下只震动，不响铃；普通静音下用闹钟通道照样响铃
        if (!dnd) {
            try {
                val uri = settings.ringtoneUri?.let { Uri.parse(it) }
                    ?: Settings.System.DEFAULT_RINGTONE_URI
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(context, uri)
                    isLooping = true
                    prepare()
                    start()
                }
            } catch (_: Exception) {
                mediaPlayer?.release()
                mediaPlayer = null
            }
        }

        try {
            vibrator = context.getSystemService<Vibrator>()
            val pattern = longArrayOf(0, 1200, 400, 1200, 400)
            val effect = VibrationEffect.createWaveform(pattern, 0)
            vibrator?.vibrate(effect)
        } catch (_: Exception) {
            vibrator = null
        }
    }

    private fun stopRinging() {
        handler.removeCallbacks(timeoutRunnable)
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        mediaPlayer?.release()
        mediaPlayer = null
        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
        vibrator = null
    }

    @Suppress("DEPRECATION")
    private fun acquireWakeLock(context: Context) {
        try {
            val pm = context.getSystemService<PowerManager>() ?: return
            wakeLock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "FakeCall:ringing",
            ).apply {
                setReferenceCounted(false)
                acquire(10 * 60 * 1000L)
            }
        } catch (_: Exception) {
            wakeLock = null
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.release()
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    private fun releaseAll() {
        handler.removeCallbacks(timeoutRunnable)
        handler.removeCallbacks(tickRunnable)
        stopRinging()
        releaseWakeLock()
        unregisterPhoneState()
    }

    private fun saveRecord(profile: CallerProfile, type: RecordType, duration: Long) {
        appContext?.let { context ->
            AppRepository(context).addRecord(
                CallRecord(
                    id = UUID.randomUUID().toString(),
                    name = profile.name,
                    number = profile.number,
                    timestamp = System.currentTimeMillis(),
                    durationSeconds = duration,
                    type = type,
                )
            )
        }
    }

    // ---- 真实来电检测 ----

    private fun isRealCallActive(context: Context): Boolean {
        if (!Permissions.hasPhoneState(context)) return false
        return try {
            val tm = context.getSystemService<TelephonyManager>() ?: return false
            when (tm.callState) {
                TelephonyManager.CALL_STATE_RINGING,
                TelephonyManager.CALL_STATE_OFFHOOK -> true
                else -> false
            }
        } catch (_: SecurityException) {
            false
        }
    }

    private fun registerPhoneState(context: Context) {
        if (!Permissions.hasPhoneState(context)) return
        telephonyManager = context.getSystemService<TelephonyManager>() ?: return
        phoneCallback = PhoneCallback()
        try {
            telephonyManager?.registerTelephonyCallback(
                context.mainExecutor,
                phoneCallback!!,
            )
        } catch (_: SecurityException) {
        }
    }

    private fun unregisterPhoneState() {
        try {
            phoneCallback?.let { telephonyManager?.unregisterTelephonyCallback(it) }
        } catch (_: Exception) {
        }
        phoneCallback = null
        telephonyManager = null
    }

    private class PhoneCallback : TelephonyCallback(), TelephonyCallback.CallStateListener {
        override fun onCallStateChanged(state: Int) {
            if (state == TelephonyManager.CALL_STATE_IDLE) return
            // 检测到真实来电或正在通话：模拟来电静默让位
            if (_state.value.phase != CallPhase.IDLE) {
                endCall(RecordType.SKIPPED)
            }
        }
    }
}
