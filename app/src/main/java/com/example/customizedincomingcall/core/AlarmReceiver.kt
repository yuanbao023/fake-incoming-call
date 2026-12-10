package com.example.customizedincomingcall.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.customizedincomingcall.data.AppRepository

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ScheduleManager.ACTION_TRIGGER) return
        val scheduleId = intent.getStringExtra(ScheduleManager.EXTRA_SCHEDULE_ID) ?: return

        FakeCallController.init(context)
        val repo = AppRepository(context)
        val target = repo.schedules.firstOrNull { it.id == scheduleId && it.enabled } ?: return
        val profile = repo.profiles.firstOrNull { it.id == target.profileId }
            ?: repo.profiles.firstOrNull()
            ?: return

        // 通过前台服务拉起来电界面，绕过后台启动 Activity 的限制
        FakeCallService.start(context, profile, scheduleId)

        when (target.triggerType) {
            com.example.customizedincomingcall.data.TriggerType.REPEAT -> {
                // 重复日程：计算下一次并重新注册
                val next = ScheduleManager.nextOccurrence(target)
                if (next != Long.MAX_VALUE) {
                    repo.updateSchedule(target.copy(triggerAtMillis = next))
                    ScheduleManager.schedule(context, target.copy(triggerAtMillis = next))
                }
            }
            else -> {
                // 一次性/倒计时：触发后禁用
                repo.updateSchedule(target.copy(enabled = false))
            }
        }
    }
}
