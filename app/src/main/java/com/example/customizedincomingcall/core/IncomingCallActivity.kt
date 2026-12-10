package com.example.customizedincomingcall.core

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.customizedincomingcall.ui.screens.CallScreen
import com.example.customizedincomingcall.ui.theme.CustomizedIncomingCallTheme

class IncomingCallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FakeCallController.init(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        enableEdgeToEdge()
        setContent {
            CustomizedIncomingCallTheme {
                val state by FakeCallController.state.collectAsState()
                LaunchedEffect(state.phase) {
                    if (state.phase == CallPhase.IDLE) finish()
                }
                CallScreen(
                    state = state,
                    onAnswer = { FakeCallController.answer() },
                    onReject = { FakeCallController.endCall(com.example.customizedincomingcall.data.RecordType.REJECTED) },
                    onHangUp = { FakeCallController.endCall(com.example.customizedincomingcall.data.RecordType.ANSWERED) },
                    onMinimize = { moveTaskToBack(true) },
                )
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // 来电时返回键等同拒接，避免误触把界面留在后台
        val phase = FakeCallController.state.value.phase
        when (phase) {
            CallPhase.RINGING -> FakeCallController.endCall(com.example.customizedincomingcall.data.RecordType.REJECTED)
            CallPhase.IN_CALL -> moveTaskToBack(true)
            CallPhase.IDLE -> super.onBackPressed()
        }
    }
}
