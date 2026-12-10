package com.example.customizedincomingcall.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            FakeCallController.init(context)
            ScheduleManager.rescheduleAll(context)
        }
    }
}

class EndCallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AppNotifications.ACTION_END_CALL) {
            FakeCallController.init(context)
            FakeCallController.endByNotification()
        }
    }
}

class AnswerCallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AppNotifications.ACTION_ANSWER_CALL) return
        FakeCallController.init(context)
        if (FakeCallController.state.value.phase != CallPhase.RINGING) return
        FakeCallController.answer()
        // 通知栏点击属于用户主动操作，可合规地把通话界面带到前台
        val ui = Intent(context, IncomingCallActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        context.startActivity(ui)
    }
}
