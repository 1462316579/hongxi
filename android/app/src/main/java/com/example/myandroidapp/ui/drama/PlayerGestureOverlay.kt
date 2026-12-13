package com.example.myandroidapp.ui.drama

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.abs

/**
 * 播放器手势层：
 * - 侧边长按：临时倍速（默认 2x）
 * - 侧边长按后上滑：锁定倍速
 * - 锁定状态下再次长按上滑：解锁并恢复
 * - 中间长按：弹出更多设置
 */
@Composable
fun PlayerGestureOverlay(
    exoPlayer: ExoPlayer,
    modifier: Modifier = Modifier,
    boostSpeed: Float = 2.0f,
    onLongPressCenter: () -> Unit,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var isBoosting by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var showHint by remember { mutableStateOf(false) }
    var hintText by remember { mutableStateOf("") }
    var normalSpeed by remember { mutableFloatStateOf(1.0f) }
    var startOffset by remember { mutableStateOf(Offset.Zero) }
    var lockedByGesture by remember { mutableStateOf(false) }

    fun setSpeed(speed: Float) {
        runCatching { exoPlayer.setPlaybackSpeed(speed) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(exoPlayer, isLocked, boostSpeed) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        startOffset = offset
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val middleStart = w * 0.33f
                        val middleEnd = w * 0.67f
                        val inMiddle = offset.x in middleStart..middleEnd

                        if (inMiddle && !isLocked && !isBoosting) {
                            // 中间长按：更多设置
                            showHint = false
                            onLongPressCenter()
                            return@detectDragGesturesAfterLongPress
                        }

                        // 侧边长按：倍速（或锁定态下准备解锁）
                        if (!isLocked) {
                            normalSpeed = exoPlayer.playbackParameters.speed.takeIf { it > 0f } ?: 1.0f
                            isBoosting = true
                            lockedByGesture = false
                            setSpeed(boostSpeed)
                            hintText = "${boostSpeed.toString().removeSuffix(".0")}x 倍速中，上滑锁定"
                            showHint = true
                        } else {
                            // 已锁定：等待上滑解锁
                            isBoosting = true
                            lockedByGesture = false
                            hintText = "上滑解锁倍速"
                            showHint = true
                        }
                    },
                    onDragEnd = {
                        if (isBoosting && !isLocked) {
                            // 未锁定则松手恢复
                            setSpeed(normalSpeed)
                            isBoosting = false
                            showHint = false
                        } else if (isBoosting && isLocked && !lockedByGesture) {
                            // 锁定状态下没触发解锁手势，保持锁定
                            isBoosting = false
                            hintText = "${boostSpeed.toString().removeSuffix(".0")}x 倍速播放中（已锁定）"
                            showHint = true
                        } else {
                            isBoosting = false
                        }
                    },
                    onDragCancel = {
                        if (isBoosting && !isLocked) {
                            setSpeed(normalSpeed)
                        }
                        isBoosting = false
                        if (!isLocked) showHint = false
                    },
                    onDrag = { change, dragAmount ->
                        val dy = change.position.y - startOffset.y
                        // 上滑阈值
                        if (dy < -120f) {
                            if (!isLocked && isBoosting) {
                                // 上滑锁定倍速
                                isLocked = true
                                lockedByGesture = true
                                setSpeed(boostSpeed)
                                hintText = "${boostSpeed.toString().removeSuffix(".0")}x 倍速播放中（已锁定）"
                                showHint = true
                            } else if (isLocked && isBoosting) {
                                // 锁定状态下再次上滑解锁
                                isLocked = false
                                lockedByGesture = true
                                setSpeed(normalSpeed)
                                isBoosting = false
                                hintText = "已恢复正常速度"
                                showHint = true
                            }
                        }
                    }
                )
            }
    ) {
        if (showHint) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppIcon(
                    name = if (isLocked) "lock_rounded" else "fast_forward_rounded",
                    contentDescription = null,
                    tint = Color.White,
                    size = 16.sp
                )
                Text(
                    text = hintText,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
