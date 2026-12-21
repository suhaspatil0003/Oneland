package com.suhas.dotisland.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhas.dotisland.core.FaceUnlockPhase
import com.suhas.dotisland.core.SecondPillMode
import com.suhas.dotisland.core.TorchState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val CyanFace = Color(0xFF4FC3F7)
private val CyanArc = Color(0xFF29B6F6)
private val EmeraldOk = Color(0xFF22C55E)
private val RedFail = Color(0xFFEF4444)

@Composable
fun FlashlightCapsule(
    torchState: TorchState,
    onToggle: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onBeamFocusChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(52.dp)
    val animatedBrightness by animateFloatAsState(
        targetValue = if (torchState.isEnabled) torchState.brightness else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "torchBrightness"
    )
    val animatedFocus by animateFloatAsState(
        targetValue = torchState.beamFocus,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "torchFocus"
    )

    Box(
        modifier = modifier
            .width(168.dp)
            .height(278.dp)
            .clip(shape)
            .background(Color.Black)
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
            .pointerInput(Unit) {
                detectTapGestures {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggle()
                }
            }
            .pointerInput(torchState.brightness, torchState.beamFocus) {
                detectDragGestures { change, drag ->
                    change.consume()
                    val vDelta = -drag.y / 260f
                    val hDelta = drag.x / 220f
                    if (abs(vDelta) >= abs(hDelta)) {
                        onBrightnessChange((torchState.brightness + vDelta).coerceIn(0.10f, 1.0f))
                    } else {
                        onBeamFocusChange((torchState.beamFocus + hDelta).coerceIn(0f, 1f))
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f

            val arcTop = h * 0.16f
            val arcW = w * 0.56f
            drawArc(
                color = Color.White.copy(alpha = if (torchState.isEnabled) 0.34f else 0.18f),
                startAngle = 210f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = Offset(cx - arcW / 2f, arcTop),
                size = Size(arcW, h * 0.18f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            val sun = Offset(cx + arcW * 0.43f, arcTop + h * 0.08f)
            drawCircle(color = Color.White.copy(alpha = 0.45f), radius = 3.dp.toPx(), center = sun)
            for (i in 0 until 8) {
                val a = Math.toRadians((i * 45).toDouble())
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f),
                    radius = 1.dp.toPx(),
                    center = Offset(sun.x + cos(a).toFloat() * 6.5.dp.toPx(), sun.y + sin(a).toFloat() * 6.5.dp.toPx())
                )
            }

            if (animatedBrightness > 0.01f) {
                val emitterY = h * 0.555f
                val beamH = h * (0.20f + animatedBrightness * 0.31f)
                val halfSpread = w * (0.19f + animatedFocus * 0.25f)
                val topY = emitterY - beamH

                val outer = Path().apply {
                    moveTo(cx - 10.dp.toPx(), emitterY)
                    lineTo(cx - halfSpread * 1.12f, topY)
                    quadraticBezierTo(cx, topY - 26.dp.toPx(), cx + halfSpread * 1.12f, topY)
                    lineTo(cx + 10.dp.toPx(), emitterY)
                    close()
                }
                drawPath(
                    outer,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0xFFC084FC).copy(alpha = 0.20f * animatedBrightness),
                            Color(0xFFF472B6).copy(alpha = 0.28f * animatedBrightness),
                            Color(0xFFFACC15).copy(alpha = 0.24f * animatedBrightness),
                            Color.White.copy(alpha = 0.55f * animatedBrightness)
                        ),
                        startY = topY - 20.dp.toPx(),
                        endY = emitterY
                    )
                )

                val mid = Path().apply {
                    moveTo(cx - 8.dp.toPx(), emitterY)
                    lineTo(cx - halfSpread * 0.90f, topY + 12.dp.toPx())
                    quadraticBezierTo(cx, topY - 10.dp.toPx(), cx + halfSpread * 0.90f, topY + 12.dp.toPx())
                    lineTo(cx + 8.dp.toPx(), emitterY)
                    close()
                }
                drawPath(
                    mid,
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color(0xFFFB923C).copy(alpha = 0.24f * animatedBrightness),
                            Color(0xFF38BDF8).copy(alpha = 0.42f * animatedBrightness),
                            Color.White.copy(alpha = 0.85f * animatedBrightness),
                            Color(0xFF38BDF8).copy(alpha = 0.42f * animatedBrightness),
                            Color(0xFFF472B6).copy(alpha = 0.24f * animatedBrightness)
                        ),
                        startX = cx - halfSpread,
                        endX = cx + halfSpread
                    )
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            Color.White.copy(alpha = 0.92f * animatedBrightness),
                            Color(0xFFBAE6FD).copy(alpha = 0.45f * animatedBrightness),
                            Color.Transparent
                        ),
                        center = Offset(cx, emitterY - 4.dp.toPx()),
                        radius = 30.dp.toPx()
                    ),
                    radius = 30.dp.toPx(),
                    center = Offset(cx, emitterY - 4.dp.toPx())
                )
            }

            val bodyColor = if (torchState.isEnabled) Color.White else Color.White.copy(alpha = 0.42f)
            val headTop = h * 0.57f
            val headBottom = h * 0.655f
            val headHalfW = 16.dp.toPx()
            val neckHalfW = 9.5.dp.toPx()
            val bodyBottom = h * 0.835f

            val head = Path().apply {
                moveTo(cx - headHalfW, headTop)
                lineTo(cx + headHalfW, headTop)
                lineTo(cx + neckHalfW, headBottom)
                lineTo(cx - neckHalfW, headBottom)
                close()
            }
            drawPath(head, color = bodyColor)
            drawRoundRect(
                color = if (torchState.isEnabled) Color(0xFFE0F2FE) else Color.White.copy(alpha = 0.25f),
                topLeft = Offset(cx - headHalfW, headTop - 5.dp.toPx()),
                size = Size(headHalfW * 2f, 3.5.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(cx - neckHalfW, headBottom + 2.dp.toPx()),
                size = Size(neckHalfW * 2f, bodyBottom - headBottom - 2.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }
    }
}

@Composable
fun CyanFaceUnlockGlyph(
    phase: FaceUnlockPhase,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val infinite = rememberInfiniteTransition(label = "faceSpin")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart),
        label = "arcRot"
    )
    val shakeX = remember { Animatable(0f) }

    LaunchedEffect(phase) {
        if (phase == FaceUnlockPhase.FAILED) {
            listOf(-12f, 12f, -8f, 8f, -4f, 0f).forEach { shakeX.animateTo(it, tween(48)) }
        } else {
            shakeX.animateTo(0f, spring())
        }
    }

    val core by animateColorAsState(
        when (phase) {
            FaceUnlockPhase.UNLOCKED -> EmeraldOk
            FaceUnlockPhase.FAILED -> RedFail
            else -> CyanFace
        },
        label = "faceCore"
    )
    val outer by animateColorAsState(
        when (phase) {
            FaceUnlockPhase.UNLOCKED -> EmeraldOk.copy(alpha = 0.72f)
            FaceUnlockPhase.FAILED -> RedFail.copy(alpha = 0.65f)
            else -> CyanArc.copy(alpha = 0.58f)
        },
        label = "faceOuter"
    )

    Canvas(modifier = modifier.size(size).graphicsLayer { translationX = shakeX.value }) {
        val w = this.size.width
        val sm = w * 0.082f
        val so = w * 0.062f
        val oi = w * 0.03f
        val ii = w * 0.165f

        rotate(if (phase == FaceUnlockPhase.SCANNING) spin else 0f) {
            listOf(238f, 328f, 58f, 148f).forEach { s ->
                drawArc(
                    color = outer,
                    startAngle = s,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = Offset(oi, oi),
                    size = Size(w - oi * 2f, w - oi * 2f),
                    style = Stroke(width = so, cap = StrokeCap.Round)
                )
            }
        }
        drawCircle(color = core.copy(alpha = 0.24f), radius = w * 0.36f, style = Stroke(width = sm * 1.9f))
        drawArc(
            color = core,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(ii, ii),
            size = Size(w - ii * 2f, w - ii * 2f),
            style = Stroke(width = sm, cap = StrokeCap.Round)
        )
        if (phase == FaceUnlockPhase.UNLOCKED) {
            val check = Path().apply {
                moveTo(w * 0.33f, w * 0.51f)
                lineTo(w * 0.45f, w * 0.63f)
                lineTo(w * 0.68f, w * 0.39f)
            }
            drawPath(check, color = core, style = Stroke(width = sm, cap = StrokeCap.Round))
        } else {
            drawLine(core, Offset(w * 0.36f, w * 0.37f), Offset(w * 0.36f, w * 0.46f), strokeWidth = sm * 0.92f, cap = StrokeCap.Round)
            drawLine(core, Offset(w * 0.64f, w * 0.37f), Offset(w * 0.64f, w * 0.46f), strokeWidth = sm * 0.92f, cap = StrokeCap.Round)
            val nose = Path().apply {
                moveTo(w * 0.51f, w * 0.36f)
                lineTo(w * 0.51f, w * 0.51f)
                quadraticBezierTo(w * 0.51f, w * 0.55f, w * 0.46f, w * 0.55f)
            }
            drawPath(nose, color = core, style = Stroke(width = sm * 0.85f, cap = StrokeCap.Round))
            val mt = if (phase == FaceUnlockPhase.FAILED) w * 0.61f else w * 0.49f
            val sa = if (phase == FaceUnlockPhase.FAILED) 215f else 28f
            val sw = if (phase == FaceUnlockPhase.FAILED) 110f else 124f
            drawArc(core, sa, sw, false, Offset(w * 0.34f, mt), Size(w * 0.32f, w * 0.21f), style = Stroke(width = sm * 0.85f, cap = StrokeCap.Round))
        }
    }
}

@Composable
fun FaceUnlockExpandedCapsule(phase: FaceUnlockPhase, statusLabel: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(42.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color.Black)
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CyanFaceUnlockGlyph(phase = phase, size = 56.dp)
        Column {
            Text("FACE UNLOCK", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                statusLabel,
                fontSize = 12.sp,
                color = when (phase) {
                    FaceUnlockPhase.UNLOCKED -> EmeraldOk
                    FaceUnlockPhase.FAILED -> RedFail
                    else -> CyanFace
                }
            )
        }
        Spacer(Modifier.width(6.dp))
    }
}

@Composable
fun DualPillCapsuleRow(
    mode: SecondPillMode,
    primaryLabel: String,
    secondaryLabel: String,
    onPrimaryTap: () -> Unit,
    onSecondaryTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.animateContentSize(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (mode == SecondPillMode.LIQUID_BRIDGE) Arrangement.spacedBy(0.dp) else Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.Black)
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                .clickable(onClick = onPrimaryTap)
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(primaryLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }

        if (mode != SecondPillMode.SINGLE) {
            if (mode == SecondPillMode.LIQUID_BRIDGE) {
                Canvas(modifier = Modifier.width(12.dp).height(22.dp)) {
                    val w = size.width
                    val h = size.height
                    val bridge = Path().apply {
                        moveTo(0f, 0f)
                        quadraticBezierTo(w * 0.5f, h * 0.34f, w, 0f)
                        lineTo(w, h)
                        quadraticBezierTo(w * 0.5f, h * 0.66f, 0f, h)
                        close()
                    }
                    drawPath(bridge, color = Color.Black)
                }
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                    .clickable(onClick = onSecondaryTap),
                contentAlignment = Alignment.Center
            ) {
                Text(secondaryLabel, color = CyanFace, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}
