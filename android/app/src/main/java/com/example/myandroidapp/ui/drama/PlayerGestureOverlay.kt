package com.example.myandroidapp.ui.drama

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.withTimeoutOrNull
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
    onTap: () -> Unit = {},
    onDoubleTap: () -> Unit = {},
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
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    startOffset = down.position
                    val longPressTimeout = viewConfiguration.longPressTimeoutMillis
                    var longPressed = false
                    var lastPos = down.position

                    // wait for long press or release/move
                    val longPressHit = withTimeoutOrNull(longPressTimeout) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed()) return@withTimeoutOrNull false
                            val moved = (change.position - down.position).getDistance()
                            if (moved > viewConfiguration.touchSlop) return@withTimeoutOrNull false
                            lastPos = change.position
                        }
                        false
                    }

                    if (longPressHit == null) {
                        // long press triggered
                        longPressed = true
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val middleStart = w * 0.33f
                        val middleEnd = w * 0.67f
                        val inMiddle = startOffset.x in middleStart..middleEnd

                        if (inMiddle && !isLocked && !isBoosting) {
                            showHint = false
                            onLongPressCenter()
                            // consume until up
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.changedToUpIgnoreConsumed()) break
                            }
                        } else {
                            if (!isLocked) {
                                normalSpeed = exoPlayer.playbackParameters.speed.takeIf { it > 0f } ?: 1.0f
                                isBoosting = true
                                lockedByGesture = false
                                setSpeed(boostSpeed)
                                hintText = "${boostSpeed.toString().removeSuffix(".0")}x 倍速中，上滑锁定"
                                showHint = true
                            } else {
                                isBoosting = true
                                lockedByGesture = false
                                hintText = "上滑解锁倍速"
                                showHint = true
                            }

                            // drag loop after long press
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                val pos = change.position
                                val dy = pos.y - startOffset.y
                                if (dy < -120f) {
                                    if (!isLocked && isBoosting) {
                                        isLocked = true
                                        lockedByGesture = true
                                        setSpeed(boostSpeed)
                                        hintText = "${boostSpeed.toString().removeSuffix(".0")}x 倍速播放中（已锁定）"
                                        showHint = true
                                    } else if (isLocked && isBoosting && !lockedByGesture) {
                                        isLocked = false
                                        lockedByGesture = true
                                        setSpeed(normalSpeed)
                                        isBoosting = false
                                        hintText = "已恢复正常速度"
                                        showHint = true
                                    }
                                }
                                if (change.changedToUpIgnoreConsumed()) {
                                    if (isBoosting && !isLocked) {
                                        setSpeed(normalSpeed)
                                        isBoosting = false
                                        showHint = false
                                    } else if (isBoosting && isLocked && !lockedByGesture) {
                                        isBoosting = false
                                        hintText = "${boostSpeed.toString().removeSuffix(".0")}x 倍速播放中（已锁定）"
                                        showHint = true
                                    } else {
                                        isBoosting = false
                                    }
                                    break
                                }
                                change.consume()
                            }
                        }
                    } else {
                        // tap / double-tap: wait briefly for a second tap (pointer-scope friendly)
                        val secondDown = withTimeoutOrNull(280L) {
                            awaitFirstDown(requireUnconsumed = false)
                        }
                        if (secondDown != null) {
                            val secondPos = secondDown.position
                            val moved = (secondPos - startOffset).getDistance()
                            val secondReleased = withTimeoutOrNull(350L) {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == secondDown.id } ?: break
                                    if (change.changedToUpIgnoreConsumed()) {
                                        change.consume()
                                        return@withTimeoutOrNull true
                                    }
                                    if (!change.pressed) return@withTimeoutOrNull true
                                    if ((change.position - secondPos).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull false
                                }
                                false
                            }
                            if (secondReleased == true && moved < 140f) {
                                onDoubleTap()
                            } else {
                                onTap()
                            }
                        } else {
                            onTap()
                        }
                    }
                }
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
