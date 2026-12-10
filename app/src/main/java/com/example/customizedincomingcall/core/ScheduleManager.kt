package com.example.customizedincomingcall.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.customizedincomingcall.data.Schedule
import com.example.customizedincomingcall.data.TriggerType
import java.util.Calendar

object ScheduleManager {

    const val ACTION_TRIGGER = "com.example.customizedincomingcall.TRIGGER_SCHEDULE"
    const val EXTRA_SCHEDULE_ID = "schedule_id"

    fun schedule(context: Context, item: Schedule) {
        cancel(context, item.id)
        if (!item.enabled) return

        // triggerAtMillis 始终表示"下一次触发的绝对时间"，此处直接注册即可，
        // 重复日程的下一次时间在 AlarmReceiver 触发时才推进，避免重复计算跳周。
        val triggerAt = item.triggerAtMillis
        if (triggerAt <= System.currentTimeMillis()) return

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER
            putExtra(EXTRA_SCHEDULE_ID, item.id)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            item.id.hashCode(),
            intent,
            flags,
        )

        val alarmManager = context.getSystemService(AlarmManager::class.java)
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                !alarmManager.canScheduleExactAlarms()
            ) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    fun cancel(context: Context, scheduleId: String) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            scheduleId.hashCode(),
            intent,
            flags,
        )
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent)
    }

    fun rescheduleAll(context: Context) {
        val repo = com.example.customizedincomingcall.data.AppRepository(context)
        val now = System.currentTimeMillis()
        repo.schedules.filter { it.enabled }.forEach { item ->
            // 重复日程若因关机/时间调整错过了触发点，triggerAtMillis 会落在过去；
            // schedule() 对过去时间直接 return，会导致该日程永久失效。这里先重算下一次并持久化。
            if (item.triggerType == com.example.customizedincomingcall.data.TriggerType.REPEAT &&
                item.triggerAtMillis <= now
            ) {
                val next = nextOccurrence(item, now)
                if (next != Long.MAX_VALUE) {
                    val updated = item.copy(triggerAtMillis = next)
                    repo.updateSchedule(updated)
                    schedule(context, updated)
                }
            } else {
                schedule(context, item)
            }
        }
    }

    /** 计算重复日程的下一次触发时间（按星期几，取当天设定时刻）。 */
    fun nextOccurrence(item: Schedule, from: Long = System.currentTimeMillis()): Long {
        if (item.repeatDays.isEmpty()) return item.triggerAtMillis
        val base = Calendar.getInstance().apply { timeInMillis = item.triggerAtMillis }
        val hour = base.get(Calendar.HOUR_OF_DAY)
        val minute = base.get(Calendar.MINUTE)
        val second = base.get(Calendar.SECOND)

        for (offset in 0..7) {
            val cal = Calendar.getInstance().apply { timeInMillis = from }
            cal.add(Calendar.DAY_OF_YEAR, offset)
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, second)
            cal.set(Calendar.MILLISECOND, 0)
            if (cal.timeInMillis <= from) continue
            if (item.repeatDays.contains(cal.get(Calendar.DAY_OF_WEEK))) {
                return cal.timeInMillis
            }
        }
        return Long.MAX_VALUE
    }

    fun describeRepeat(days: Set<Int>): String {
        if (days.isEmpty()) return "不重复"
        val labels = mapOf(
            Calendar.SUNDAY to "日",
            Calendar.MONDAY to "一",
            Calendar.TUESDAY to "二",
            Calendar.WEDNESDAY to "三",
            Calendar.THURSDAY to "四",
            Calendar.FRIDAY to "五",
            Calendar.SATURDAY to "六",
        )
        return "每周 " + days.sorted().joinToString("、") { labels[it] ?: "?" }
    }

    fun formatTime(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(
            "%02d月%02d日 %02d:%02d",
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
        )
    }
}
