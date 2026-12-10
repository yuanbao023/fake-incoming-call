package com.example.customizedincomingcall.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.customizedincomingcall.core.ScheduleManager
import com.example.customizedincomingcall.data.AppRepository
import com.example.customizedincomingcall.data.Schedule
import com.example.customizedincomingcall.data.TriggerType
import java.util.Calendar
import java.util.UUID

@Composable
fun SchedulesScreen(repo: AppRepository) {
    val context = LocalContext.current
    var schedules by remember { mutableStateOf(repo.schedules) }
    var profiles by remember { mutableStateOf(repo.profiles) }

    var tab by remember { mutableStateOf(0) }
    var selectedProfileId by remember {
        mutableStateOf(repo.settings.defaultProfileId.takeIf { id -> repo.profiles.any { it.id == id } }
            ?: repo.profiles.firstOrNull()?.id ?: "")
    }
    var countdownMinutes by remember { mutableIntStateOf(10) }
    var onceMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 30 * 60 * 1000L) }
    var repeatMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var repeatDays by remember { mutableStateOf(setOf<Int>(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY)) }

    fun refresh() {
        schedules = repo.schedules
        profiles = repo.profiles
    }

    fun addSchedule(type: TriggerType, triggerAt: Long, days: Set<Int>) {
        if (selectedProfileId.isBlank()) return
        val schedule = Schedule(
            id = UUID.randomUUID().toString(),
            profileId = selectedProfileId,
            triggerType = type,
            triggerAtMillis = if (type == TriggerType.REPEAT) {
                ScheduleManager.nextOccurrence(Schedule(triggerAtMillis = triggerAt, repeatDays = days))
            } else {
                triggerAt
            },
            repeatDays = days,
            enabled = true,
            label = when (type) {
                TriggerType.COUNTDOWN -> "${countdownMinutes} 分钟后"
                TriggerType.ONCE -> ScheduleManager.formatTime(triggerAt)
                TriggerType.REPEAT -> ScheduleManager.describeRepeat(days)
            },
        )
        repo.addSchedule(schedule)
        ScheduleManager.schedule(context, schedule)
        refresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("定时预约", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        Text("来电身份", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            profiles.forEach { p ->
                FilterChip(
                    selected = selectedProfileId == p.id,
                    onClick = { selectedProfileId = p.id },
                    label = { Text(p.name) },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("倒计时") })
            FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("指定时间") })
            FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("重复") })
        }

        when (tab) {
            0 -> CountdownTab(countdownMinutes, { countdownMinutes = it }) {
                addSchedule(TriggerType.COUNTDOWN, System.currentTimeMillis() + countdownMinutes * 60_000L, emptySet())
            }
            1 -> OnceTab(context, onceMillis, { onceMillis = it }) {
                addSchedule(TriggerType.ONCE, onceMillis, emptySet())
            }
            2 -> RepeatTab(context, repeatMillis, { repeatMillis = it }, repeatDays, { repeatDays = it }) {
                addSchedule(TriggerType.REPEAT, repeatMillis, repeatDays)
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("已设预约", style = MaterialTheme.typography.labelLarge)

        if (schedules.isEmpty()) {
            Text("还没有预约", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            schedules.forEach { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                profiles.firstOrNull { it.id == item.profileId }?.name ?: "未知身份",
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                item.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                if (item.enabled) "待触发" else "已结束",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.enabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = {
                            ScheduleManager.cancel(context, item.id)
                            repo.deleteSchedule(item.id)
                            refresh()
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "删除")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownTab(minutes: Int, onMinutes: (Int) -> Unit, onAdd: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = minutes.toString(),
            onValueChange = { v -> v.toIntOrNull()?.let { onMinutes(it.coerceIn(1, 480)) } },
            label = { Text("多少分钟后来电") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("设置倒计时") }
    }
}

@Composable
private fun OnceTab(
    context: android.content.Context,
    millis: Long,
    onMillis: (Long) -> Unit,
    onAdd: () -> Unit,
) {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("触发时间：${ScheduleManager.formatTime(millis)}")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(modifier = Modifier.weight(1f), onClick = {
                DatePickerDialog(
                    context,
                    { _, year, month, day ->
                        val c = Calendar.getInstance().apply { timeInMillis = millis }
                        c.set(year, month, day)
                        onMillis(c.timeInMillis)
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH),
                ).show()
            }) { Text("选日期") }
            Button(modifier = Modifier.weight(1f), onClick = {
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        val c = Calendar.getInstance().apply { timeInMillis = millis }
                        c.set(Calendar.HOUR_OF_DAY, hour)
                        c.set(Calendar.MINUTE, minute)
                        onMillis(c.timeInMillis)
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    true,
                ).show()
            }) { Text("选时间") }
        }
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("设置一次性预约") }
    }
}

@Composable
private fun RepeatTab(
    context: android.content.Context,
    millis: Long,
    onMillis: (Long) -> Unit,
    days: Set<Int>,
    onDays: (Set<Int>) -> Unit,
    onAdd: () -> Unit,
) {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val labels = listOf(
        Calendar.SUNDAY to "日", Calendar.MONDAY to "一", Calendar.TUESDAY to "二",
        Calendar.WEDNESDAY to "三", Calendar.THURSDAY to "四", Calendar.FRIDAY to "五",
        Calendar.SATURDAY to "六",
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("触发时刻：${ScheduleManager.formatTime(millis)}")
        Button(onClick = {
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    val c = Calendar.getInstance().apply { timeInMillis = millis }
                    c.set(Calendar.HOUR_OF_DAY, hour)
                    c.set(Calendar.MINUTE, minute)
                    onMillis(c.timeInMillis)
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                true,
            ).show()
        }) { Text("选时刻") }

        Text("重复日期", style = MaterialTheme.typography.labelMedium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { (day, label) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Checkbox(
                        checked = days.contains(day),
                        onCheckedChange = { checked ->
                            onDays(if (checked) days + day else days - day)
                        },
                    )
                    Text(label, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("设置重复日程") }
    }
}
