package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EdithEmerald
import com.example.ui.theme.EdithHoloBlue
import com.example.ui.theme.EdithHoloCyan
import com.example.ui.theme.EdithTextSecondary
import com.example.ui.theme.EdithWarningAmber
import com.example.voice.AssistantListeningState
import com.example.voice.VoiceTelemetry
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HolographicOrb(
    telemetry: VoiceTelemetry,
    onToggleMonitoring: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = telemetry.listeningState
    val infiniteTransition = rememberInfiniteTransition(label = "edith_hud_orbit")

    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantListeningState.PROCESSING -> 3600
                    AssistantListeningState.COMMAND_LISTENING,
                    AssistantListeningState.SPEAKING -> 6000
                    AssistantListeningState.PAUSED -> 28000
                    else -> 12000
                },
                easing = LinearEasing
            )
        ),
        label = "outer_rot"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == AssistantListeningState.PAUSED) 24000 else 9000,
                easing = LinearEasing
            )
        ),
        label = "inner_rot"
    )

    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_pulse"
    )

    val rippleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantListeningState.COMMAND_LISTENING -> 1400
                    AssistantListeningState.SPEAKING -> 1100
                    AssistantListeningState.AWAITING_CONFIRMATION -> 1600
                    else -> 2600
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple_wave"
    )

    val animatedRms by animateFloatAsState(
        targetValue = telemetry.rmsNormalized,
        animationSpec = tween(90),
        label = "rms_anim"
    )

    val primaryCoreColor = when (state) {
        AssistantListeningState.PAUSED -> EdithTextSecondary.copy(alpha = 0.45f)
        AssistantListeningState.AWAITING_CONFIRMATION -> EdithWarningAmber
        AssistantListeningState.PROCESSING,
        AssistantListeningState.SPEAKING -> EdithHoloCyan
        else -> EdithEmerald
    }

    val secondaryArcColor = when (state) {
        AssistantListeningState.PAUSED -> EdithHoloBlue.copy(alpha = 0.25f)
        AssistantListeningState.AWAITING_CONFIRMATION -> EdithEmerald
        else -> EdithHoloCyan
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(220.dp)
                .clip(CircleShape)
                .testTag("holographic_orb")
                .semantics {
                    contentDescription = "EDITH holographic core, status ${state.name}. Tap to pause or resume voice monitoring."
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onToggleMonitoring
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxR = size.minDimension / 2f

                // Ambient holographic glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryCoreColor.copy(alpha = 0.24f + animatedRms * 0.22f),
                            secondaryArcColor.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = maxR
                    ),
                    radius = maxR,
                    center = Offset(cx, cy)
                )

                // Expanding state-driven ripple ring when active
                if (state != AssistantListeningState.PAUSED) {
                    val rippleRadius = maxR * (0.45f + rippleProgress * 0.52f)
                    val rippleAlpha = (1f - rippleProgress) * (0.48f + animatedRms * 0.3f)
                    drawCircle(
                        color = primaryCoreColor.copy(alpha = rippleAlpha.coerceIn(0f, 0.75f)),
                        radius = rippleRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                }

                // Outer segmented tactical blue & emerald rings
                val outerRadius = maxR * 0.90f
                val arcRectTopLeft = Offset(cx - outerRadius, cy - outerRadius)
                val arcSize = Size(outerRadius * 2f, outerRadius * 2f)

                for (i in 0 until 4) {
                    drawArc(
                        color = if (i % 2 == 0) secondaryArcColor.copy(alpha = 0.72f) else EdithHoloBlue.copy(alpha = 0.55f),
                        startAngle = outerRotation + i * 90f + 8f,
                        sweepAngle = 62f,
                        useCenter = false,
                        topLeft = arcRectTopLeft,
                        size = arcSize,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Middle rotating emerald HUD ring
                val midRadius = maxR * 0.74f
                val midTopLeft = Offset(cx - midRadius, cy - midRadius)
                val midSize = Size(midRadius * 2f, midRadius * 2f)
                for (i in 0 until 6) {
                    drawArc(
                        color = primaryCoreColor.copy(alpha = if (i % 2 == 0) 0.85f else 0.35f),
                        startAngle = innerRotation + i * 60f + 5f,
                        sweepAngle = 40f,
                        useCenter = false,
                        topLeft = midTopLeft,
                        size = midSize,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Processing sonar sweep arc
                if (state == AssistantListeningState.PROCESSING) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                EdithHoloCyan.copy(alpha = 0.75f),
                                EdithEmerald.copy(alpha = 0.9f)
                            ),
                            center = Offset(cx, cy)
                        ),
                        startAngle = outerRotation * 1.5f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = midTopLeft,
                        size = midSize,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Radial live sound-wave tick bars around inner perimeter
                val tickRadius = maxR * 0.57f
                val bands = telemetry.spectrumBands
                val totalBars = 32
                for (i in 0 until totalBars) {
                    val angleRad = Math.toRadians((i * (360.0 / totalBars)) + innerRotation * 0.25)
                    val bandVal = bands[i % bands.size]
                    val barLen = if (state == AssistantListeningState.PAUSED) {
                        3.dp.toPx()
                    } else {
                        (4.dp.toPx() + bandVal * 17.dp.toPx() * pulse)
                    }
                    val startX = cx + (tickRadius * cos(angleRad)).toFloat()
                    val startY = cy + (tickRadius * sin(angleRad)).toFloat()
                    val endX = cx + ((tickRadius + barLen) * cos(angleRad)).toFloat()
                    val endY = cy + ((tickRadius + barLen) * sin(angleRad)).toFloat()

                    drawLine(
                        color = if (i % 2 == 0) primaryCoreColor.copy(alpha = 0.85f) else EdithHoloCyan.copy(alpha = 0.7f),
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Glowing inner core ring
                val coreR = maxR * 0.44f * (if (state == AssistantListeningState.PAUSED) 0.96f else pulse)
                drawCircle(
                    color = primaryCoreColor.copy(alpha = 0.16f),
                    radius = coreR,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = primaryCoreColor.copy(alpha = 0.85f),
                    radius = coreR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "E.D.I.T.H",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.5.sp
                    ),
                    color = primaryCoreColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when (state) {
                        AssistantListeningState.PAUSED -> "STANDBY OFF"
                        AssistantListeningState.WAKE_STANDBY -> "WAKE ARMED"
                        AssistantListeningState.COMMAND_LISTENING -> "LISTENING"
                        AssistantListeningState.PROCESSING -> "ANALYZING"
                        AssistantListeningState.SPEAKING -> "SPEAKING"
                        AssistantListeningState.AWAITING_CONFIRMATION -> "CONFIRM"
                        AssistantListeningState.ENROLLING_WAKE_WORD -> "ENROLLING"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = EdithHoloCyan
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Horizontal Animated Spectrum Sound Wave Strip
        SpectrumWaveBar(
            bands = telemetry.spectrumBands,
            isActive = state != AssistantListeningState.PAUSED,
            primaryColor = primaryCoreColor,
            secondaryColor = EdithHoloCyan,
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(26.dp)
        )
    }
}

@Composable
fun SpectrumWaveBar(
    bands: List<Float>,
    isActive: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = bands.size.coerceAtLeast(1)
        val slotWidth = size.width / count
        val barWidth = (slotWidth * 0.56f).coerceAtLeast(3.dp.toPx())
        val centerY = size.height / 2f

        for (i in 0 until count) {
            val amplitude = if (isActive) bands[i].coerceIn(0.08f, 1f) else 0.08f
            val barH = (size.height * amplitude).coerceAtLeast(4.dp.toPx())
            val x = i * slotWidth + (slotWidth - barWidth) / 2f
            val y = centerY - barH / 2f
            drawRoundRect(
                color = if (i % 2 == 0) primaryColor else secondaryColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun HudStatusStrip(
    statusDetail: String,
    partialTranscript: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = statusDetail,
            style = MaterialTheme.typography.labelMedium,
            color = EdithEmerald
        )
        if (partialTranscript.isNotBlank()) {
            Text(
                text = "“$partialTranscript”",
                style = MaterialTheme.typography.bodyMedium,
                color = EdithHoloCyan
            )
        }
    }
}
