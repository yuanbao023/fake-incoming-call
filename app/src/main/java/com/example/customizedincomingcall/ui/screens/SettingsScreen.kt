package com.example.customizedincomingcall.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.customizedincomingcall.data.AppRepository
import com.example.customizedincomingcall.util.Permissions

@Composable
fun SettingsScreen(repo: AppRepository) {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(repo.settings) }
    var duration by remember { mutableIntStateOf(settings.ringDurationSeconds) }
    var refresh by remember { mutableIntStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val r = refresh

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refresh++ }
    val phoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refresh++ }
    val contactsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refresh++ }
    val ringtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.getParcelableExtra<Uri>(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        val newSettings = settings.copy(ringtoneUri = uri?.toString())
        repo.settings = newSettings
        settings = newSettings
    }

    fun openUrl(action: String) {
        try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("设置", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("响铃时长", fontWeight = FontWeight.Medium)
                Text("默认 60 秒后自动转为未接来电，可设置 10–300 秒。", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = duration.toFloat(),
                    onValueChange = { duration = it.toInt() },
                    valueRange = 10f..300f,
                    steps = 28,
                )
                Text("${duration} 秒")
                Button(onClick = {
                    settings = settings.copy(ringDurationSeconds = duration)
                    repo.settings = settings
                }) { Text("保存时长") }

                TextButton(onClick = {
                    val intent = Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, android.media.RingtoneManager.TYPE_RINGTONE)
                        putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TITLE, "选择模拟来电铃声")
                        putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    }
                    ringtoneLauncher.launch(intent)
                }) { Text("选择铃声") }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("权限状态", fontWeight = FontWeight.Medium)
                PermissionRow(
                    label = "通知（锁屏弹出必需）",
                    granted = Permissions.hasNotification(context),
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openUrl(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    }
                }
                PermissionRow(
                    label = "读取电话状态（真实来电让位）",
                    granted = Permissions.hasPhoneState(context),
                ) { phoneLauncher.launch(Manifest.permission.READ_PHONE_STATE) }
                PermissionRow(
                    label = "读取联系人（选择真实联系人头像）",
                    granted = Permissions.hasContacts(context),
                ) { contactsLauncher.launch(Manifest.permission.READ_CONTACTS) }
                PermissionRow(
                    label = "精确闹钟（定时可靠性）",
                    granted = Permissions.canScheduleExactAlarms(context),
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        openUrl(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    }
                }
                PermissionRow(
                    label = "读取勿扰状态（勿扰时只震动）",
                    granted = Permissions.hasDndAccess(context),
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        openUrl(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    }
                }
                PermissionRow(
                    label = "忽略电池优化（定时可靠性）",
                    granted = isIgnoringBatteryOptimization(context),
                ) {
                    try {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                                .setData(Uri.parse("package:${context.packageName}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Exception) {
                        openUrl(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("一键触发", fontWeight = FontWeight.Medium)
                Text(
                    "在桌面长按应用图标可添加「立即来电」快捷方式；也可在下拉快捷设置里编辑并添加「模拟来电」磁贴。触发时使用默认身份。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text(
            "说明：勿扰模式下只震动、不响铃；普通静音下用闹钟通道照样响铃。已有模拟来电进行中时，新的定时或一键触发会被忽略。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onClick) { Text(if (granted) "已授予" else "去设置") }
    }
}

private fun isIgnoringBatteryOptimization(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
