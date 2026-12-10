package com.example.customizedincomingcall.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.customizedincomingcall.core.CallPhase
import com.example.customizedincomingcall.core.CallUiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CallScreen(
    state: CallUiState,
    onAnswer: () -> Unit,
    onReject: () -> Unit,
    onHangUp: () -> Unit,
    onMinimize: () -> Unit,
) {
    val profile = state.profile ?: return
    val bgColor = Color(0xFF101418)
    val isRinging = state.phase == CallPhase.RINGING

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (isRinging) "来电" else "通话中",
                color = Color(0xFFB9C0C8),
                fontSize = 15.sp,
            )
            Spacer(modifier = Modifier.height(48.dp))

            Avatar(profile.tint, profile.avatarUri, size = 128.dp)

            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = profile.name.ifBlank { "未知来电" },
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = profile.number,
                color = Color(0xFF9AA4AE),
                fontSize = 17.sp,
            )

            Spacer(modifier = Modifier.weight(1f))

            if (isRinging) {
                SwipeToAnswer(onAnswer = onAnswer, onReject = onReject)
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    RoundAction(
                        icon = Icons.Default.CallEnd,
                        label = "拒接",
                        color = Color(0xFFE53935),
                        onClick = onReject,
                    )
                    RoundAction(
                        icon = Icons.Default.Call,
                        label = "接听",
                        color = Color(0xFF2E7D32),
                        onClick = onAnswer,
                    )
                }
            } else {
                val minutes = state.elapsedSeconds / 60
                val seconds = state.elapsedSeconds % 60
                Text(
                    text = String.format("%02d:%02d", minutes, seconds),
                    color = Color.White,
                    fontSize = 22.sp,
                )
                Spacer(modifier = Modifier.height(36.dp))
                IncallControls(onHangUp = onHangUp, onMinimize = onMinimize)
            }
        }
    }
}

@Composable
private fun Avatar(tint: Int, uriString: String?, size: androidx.compose.ui.unit.Dp) {
    val fallbackColor = if (tint != -1) Color(tint) else Color(0xFF3F51B5)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(fallbackColor),
        contentAlignment = Alignment.Center,
    ) {
        val avatarModel = uriString?.let { path ->
            if (path.startsWith("/")) java.io.File(path) else path
        }
        if (avatarModel != null) {
            AsyncImage(
                model = avatarModel,
                contentDescription = "来电头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SwipeToAnswer(onAnswer: () -> Unit, onReject: () -> Unit) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var completed by remember { mutableStateOf(false) }
    val animatedAlpha by animateFloatAsState(if (completed) 0f else 1f, label = "swipe")

    if (completed) {
        LaunchedEffect(Unit) { onAnswer() }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .alpha(animatedAlpha)
            .clip(CircleShape)
            .background(Color(0xFF1E7A36))
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (offsetX > size.width * 0.5f) completed = true
                        offsetX = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount).coerceIn(0f, size.width.toFloat())
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = "向右滑动接听  →",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 16.sp,
            modifier = Modifier.padding(start = 24.dp),
        )
        // 跟手滑块，拖动时给出可见反馈
        Box(
            modifier = Modifier
                .padding(4.dp)
                .offset(x = offsetX.toInt().dp)
                .size(64.dp)
                .clip(CircleShape)
                .background(Color(0xFF2E7D32)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.Call,
                contentDescription = "接听",
                tint = Color.White,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun RoundAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(color),
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(32.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = label, color = Color(0xFFB9C0C8), fontSize = 13.sp)
    }
}

@Composable
private fun IncallControls(onHangUp: () -> Unit, onMinimize: () -> Unit) {
    var muted by remember { mutableStateOf(false) }
    var speaker by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        IncallButton(
            icon = if (muted) Icons.Default.MicOff else Icons.Default.Mic,
            label = if (muted) "已静音" else "静音",
            active = muted,
        ) { muted = !muted }
        IncallButton(
            icon = Icons.Default.VolumeUp,
            label = if (speaker) "免提开" else "免提",
            active = speaker,
        ) { speaker = !speaker }
        IncallButton(
            icon = Icons.Default.CallEnd,
            label = "挂断",
            active = true,
            color = Color(0xFFE53935),
        ) { onHangUp() }
    }
}

@Composable
private fun IncallButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    color: Color = Color(0xFF2A3138),
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(if (active && color != Color(0xFFE53935)) Color(0xFF3A444E) else color),
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = label, color = Color(0xFFB9C0C8), fontSize = 12.sp)
    }
}
