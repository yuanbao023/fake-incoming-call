package com.example.customizedincomingcall

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.customizedincomingcall.core.FakeCallController
import com.example.customizedincomingcall.core.ScheduleManager
import com.example.customizedincomingcall.data.AppRepository
import com.example.customizedincomingcall.ui.screens.ProfilesScreen
import com.example.customizedincomingcall.ui.screens.RecordsScreen
import com.example.customizedincomingcall.ui.screens.SchedulesScreen
import com.example.customizedincomingcall.ui.screens.SettingsScreen
import com.example.customizedincomingcall.ui.theme.CustomizedIncomingCallTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FakeCallController.init(this)
        enableEdgeToEdge()

        setContent {
            CustomizedIncomingCallTheme {
                MainApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 一方权限/设置可能在系统页改变，回到 App 时重建调度
        ScheduleManager.rescheduleAll(this)
    }
}

@Composable
private fun MainApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selected by remember { mutableIntStateOf(0) }
    var permissionPromptShown by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}
    val phoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    androidx.compose.runtime.LaunchedEffect(Unit) {
        permissionPromptShown = true
    }

    if (permissionPromptShown) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !com.example.customizedincomingcall.util.Permissions.hasNotification(context)
            ) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (!com.example.customizedincomingcall.util.Permissions.hasPhoneState(context)) {
                phoneLauncher.launch(Manifest.permission.READ_PHONE_STATE)
            }
        }
    }

    val tabs = listOf(
        Tab("身份", Icons.Default.Person),
        Tab("预约", Icons.Default.Schedule),
        Tab("记录", Icons.Default.History),
        Tab("设置", Icons.Default.Settings),
    )
    val repo = remember { AppRepository(context) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        }
    ) { padding ->
        androidx.compose.foundation.layout.Box(modifier = Modifier.padding(padding)) {
            when (selected) {
                0 -> ProfilesScreen(repo)
                1 -> SchedulesScreen(repo)
                2 -> RecordsScreen(repo)
                3 -> SettingsScreen(repo)
            }
        }
    }
}

private data class Tab(val label: String, val icon: ImageVector)
