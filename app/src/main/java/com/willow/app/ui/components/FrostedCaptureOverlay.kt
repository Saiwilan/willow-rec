package com.willow.app.ui.components

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.willow.app.capture.ScreenshotTaker
import com.willow.app.ui.theme.AuroraColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val POWER_WAVE_AGSL = """
uniform shader composable;
uniform float2 resolution;
uniform float2 origin;
uniform float progress;
uniform float strength;

half4 main(float2 fragCoord) {
    float2 maxCoord = max(resolution - float2(1.0), float2(1.0));
    float maxDist = length(resolution) * 1.15;
    float waveRadius = progress * maxDist;
    float dist = distance(fragCoord, origin);
    float bandWidth = max(min(resolution.x, resolution.y) * 0.26, 24.0);
    float delta = dist - waveRadius;
    float envelope = exp(-(delta * delta) / (bandWidth * bandWidth * 0.36));
    float fade = (1.0 - progress) * (1.0 - progress * 0.35);
    float2 dir = dist > 0.001 ? (fragCoord - origin) / dist : float2(0.0, 0.0);

    // Physical lens bulge + sinusoidal wave refraction displacement
    float ripple = sin((delta / bandWidth) * 6.28318) * envelope * fade;
    float bulge = envelope * fade * 0.72;
    float2 sampleCoord = clamp(
        fragCoord - dir * (ripple * strength + bulge * strength * 0.65),
        float2(0.0),
        maxCoord
    );

    // Chromatic glass refraction & directional wave-crest blur
    float disp = (abs(ripple) + bulge * 0.55) * 8.5 * fade;
    half4 cR = composable.eval(clamp(sampleCoord + dir * disp, float2(0.0), maxCoord));
    half4 cG = composable.eval(sampleCoord);
    half4 cB = composable.eval(clamp(sampleCoord - dir * disp, float2(0.0), maxCoord));
    half4 b1 = composable.eval(clamp(sampleCoord + float2(disp, -disp) * 0.75, float2(0.0), maxCoord));
    half4 b2 = composable.eval(clamp(sampleCoord + float2(-disp, disp) * 0.75, float2(0.0), maxCoord));

    half4 refracted = half4(cR.r, cG.g, cB.b, cG.a);
    half4 blurred = (refracted + b1 + b2) / 3.0;
    half4 color = mix(refracted, blurred, clamp(envelope * fade * 0.85, 0.0, 0.85));
    color.rgb += half3(0.09, 0.13, 0.19) * max(ripple, 0.0) * fade;
    return color;
}
"""

/**
 * Shared full-bleed frosted recording layout:
 * - Rounded card over black chrome
 * - Real-time AGSL bulge, refraction & progressive blur wave on power-button trigger
 * - Blurred, frosted, grainy screenshot of the current screen (or [GrainyGradient] fallback)
 * - Subtle glowing aurora effect responding to voice amplitude while talking over the screen capture
 * - Live Apple-Music-lyrics transcription flow (or Rambler formatted view)
 * - Bold-italic Rambler Format badge bottom-left & Stop text / Stop screen controls bottom-right
 * - Oversized bottom [RecordingPillBar] centered on the black bar
 */
@Composable
fun FrostedCaptureRecordingScreen(
    screenshotBitmap: Bitmap?,
    lines: List<String>,
    pending: String,
    amplitude: Float,
    elapsedMs: Long,
    paused: Boolean,
    saving: Boolean,
    ramblerEnabled: Boolean,
    rambling: Boolean,
    rambledText: String?,
    showRambled: Boolean,
    onToggleRambler: () -> Unit,
    onTogglePause: () -> Unit,
    onStopAndSave: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
    liveTranscriptionEnabled: Boolean = true,
    onToggleLiveTranscription: (() -> Unit)? = null,
    onStopScreenCapture: (() -> Unit)? = null,
    showPowerRipple: Boolean = false,
    rippleTrigger: Int = 0,
) {
    var blurredBitmap by remember(screenshotBitmap) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(screenshotBitmap) {
        blurredBitmap = if (screenshotBitmap != null) {
            withContext(Dispatchers.Default) {
                ScreenshotTaker.createFrostedBlur(screenshotBitmap)
            }
        } else {
            null
        }
    }

    val voiceEnergy by animateFloatAsState(
        targetValue = if (paused) 0f else amplitude,
        animationSpec = tween(160),
        label = "capture-voice-energy",
    )

    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val waveAnim = remember(rippleTrigger, showPowerRipple) {
        Animatable(if (showPowerRipple && animatorsEnabled) 0.01f else 1f)
    }
    LaunchedEffect(rippleTrigger, showPowerRipple, animatorsEnabled) {
        if (showPowerRipple && animatorsEnabled) {
            waveAnim.snapTo(0.01f)
            waveAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
            )
        }
    }
    val waveProgress = waveAnim.value
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    val waveShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(POWER_WAVE_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .navigationBarsPadding(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(42.dp))
                .onSizeChanged { cardSize = it },
        ) {
            // Backdrop container with real AGSL wave bulge/refraction/blur shader when active.
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            waveShader != null &&
                            showPowerRipple &&
                            waveProgress < 0.999f &&
                            cardSize.width > 0 &&
                            cardSize.height > 0
                        ) {
                            waveShader.setFloatUniform(
                                "resolution",
                                cardSize.width.toFloat(),
                                cardSize.height.toFloat(),
                            )
                            waveShader.setFloatUniform(
                                "origin",
                                cardSize.width * 0.98f,
                                cardSize.height * 0.36f,
                            )
                            waveShader.setFloatUniform("progress", waveProgress)
                            waveShader.setFloatUniform(
                                "strength",
                                minOf(cardSize.width, cardSize.height) * 0.075f,
                            )
                            renderEffect = AndroidRenderEffect
                                .createRuntimeShaderEffect(waveShader, "composable")
                                .asComposeRenderEffect()
                        } else if (showPowerRipple && waveProgress < 0.999f) {
                            // Subtle scale pulse fallback on Android < 13
                            val bump = 1f + sin(waveProgress * Math.PI.toFloat()) * 0.03f
                            scaleX = bump
                            scaleY = bump
                        }
                    },
            ) {
                val rawShot = screenshotBitmap
                val frostedShot = blurredBitmap
                if (rawShot != null) {
                    // Start crisp and progressively blur/frost as the wave sweeps across.
                    val dynamicBlur = if (showPowerRipple) (4f + 22f * waveProgress).dp else 26.dp
                    val frostedAlpha = if (showPowerRipple) waveProgress.coerceIn(0f, 1f) else 1f

                    Image(
                        bitmap = rawShot.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(dynamicBlur),
                    )
                    if (frostedShot != null) {
                        Image(
                            bitmap = frostedShot.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(frostedAlpha)
                                .blur(26.dp),
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.24f),
                                    0.55f to Color.Black.copy(alpha = 0.30f),
                                    0.85f to Color.Black.copy(alpha = 0.20f),
                                    1.0f to Color.White.copy(alpha = 0.16f),
                                ),
                            ),
                    )
                    TalkingAuroraGlow(
                        energy = voiceEnergy,
                        paused = paused,
                        modifier = Modifier.fillMaxSize(),
                    )
                    GrainOverlay(modifier = Modifier.fillMaxSize(), alpha = 0.18f)
                } else {
                    GrainyGradient(
                        modifier = Modifier.fillMaxSize(),
                        energy = voiceEnergy,
                    )
                }
            }

            if (showPowerRipple) {
                PowerButtonWaveCrest(
                    progress = waveProgress,
                    energy = voiceEnergy,
                    paused = paused,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Live transcription / formatted text
            Box(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(start = 26.dp, end = 26.dp, top = 28.dp, bottom = 92.dp),
            ) {
                if (showRambled && rambledText != null) {
                    Text(
                        text = rambledText,
                        style = TextStyle(
                            color = Color.White.copy(alpha = 0.96f),
                            fontSize = 21.sp,
                            lineHeight = 31.sp,
                            fontWeight = FontWeight.SemiBold,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.35f),
                                offset = Offset(0f, 1.5f),
                                blurRadius = 6f,
                            ),
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                    )
                } else {
                    LyricsFlow(
                        committedLines = lines,
                        pending = pending,
                        placeholder = if (liveTranscriptionEnabled) "Start speaking…" else "Live transcription paused",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            RamblerBadge(
                rambling = rambling,
                enabled = ramblerEnabled,
                hasFormatted = rambledText != null,
                showFormatted = showRambled,
                onClick = onToggleRambler,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 22.dp, bottom = 18.dp),
            )

            // Bottom-right capture controls opposite Rambler Format
            if (onToggleLiveTranscription != null || onStopScreenCapture != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 18.dp, bottom = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    onToggleLiveTranscription?.let { toggle ->
                        CaptureQuickPill(
                            icon = if (liveTranscriptionEnabled) Icons.Filled.Subtitles else Icons.Filled.SubtitlesOff,
                            label = if (liveTranscriptionEnabled) "Stop text" else "Text off",
                            active = liveTranscriptionEnabled,
                            onClick = toggle,
                        )
                    }
                    AnimatedVisibility(
                        visible = screenshotBitmap != null && onStopScreenCapture != null,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(180)),
                    ) {
                        onStopScreenCapture?.let { stopShot ->
                            CaptureQuickPill(
                                icon = Icons.Filled.HideImage,
                                label = "Stop screen",
                                active = true,
                                onClick = stopShot,
                            )
                        }
                    }
                }
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            RecordingPillBar(
                controls = RecordingPillControls(
                    elapsedMs = elapsedMs,
                    amplitude = voiceEnergy,
                    paused = paused,
                    saving = saving,
                    onTogglePause = onTogglePause,
                    onStopAndSave = onStopAndSave,
                    onDiscard = onDiscard,
                ),
            )
        }
    }
}

@Composable
private fun CaptureQuickPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (active) Color.Black.copy(alpha = 0.44f) else Color.Black.copy(alpha = 0.62f)
    val fg = if (active) Color.White else Color.White.copy(alpha = 0.60f)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, Color.White.copy(alpha = if (active) 0.24f else 0.12f), RoundedCornerShape(50))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Subtle voice-reactive aurora glow drifting gently across the blurred screen capture
 * whenever the user is speaking.
 */
@Composable
private fun TalkingAuroraGlow(
    energy: Float,
    paused: Boolean,
    modifier: Modifier = Modifier,
) {
    val drift = rememberInfiniteTransition(label = "capture-aurora")
    val phase by drift.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "capture-aurora-phase",
    )

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || paused) return@Canvas

        val intensity = (0.05f + energy * 0.34f).coerceIn(0f, 0.42f)
        val diag = maxOf(w, h)

        val blobs = listOf(
            Triple(
                Offset(w * (0.20f + 0.08f * sin(phase)), h * (0.18f + 0.06f * cos(phase * 1.3f))),
                diag * (0.42f + energy * 0.18f),
                AuroraColors.violet,
            ),
            Triple(
                Offset(w * (0.82f + 0.07f * cos(phase * 1.1f)), h * (0.36f + 0.08f * sin(phase * 1.5f))),
                diag * (0.44f + energy * 0.22f),
                AuroraColors.magenta,
            ),
            Triple(
                Offset(w * (0.35f + 0.09f * sin(phase * 1.7f)), h * (0.78f + 0.06f * cos(phase))),
                diag * (0.46f + energy * 0.20f),
                AuroraColors.peach,
            ),
            Triple(
                Offset(w * (0.78f + 0.06f * cos(phase * 0.9f)), h * (0.82f + 0.07f * sin(phase * 1.2f))),
                diag * (0.38f + energy * 0.16f),
                AuroraColors.slateBlue,
            ),
        )

        blobs.forEach { (center, radius, color) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = intensity),
                        color.copy(alpha = intensity * 0.42f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
    }
}

/**
 * Optical highlight crest paired with the AGSL refraction shader, plus a gentle
 * voice-reactive glow near the power-button edge.
 */
@Composable
private fun PowerButtonWaveCrest(
    progress: Float,
    energy: Float,
    paused: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val origin = Offset(w * 0.98f, h * 0.36f)
        val maxDist = hypot(w.toDouble(), h.toDouble()).toFloat() * 1.15f

        if (progress < 0.999f) {
            val radius = (progress * maxDist).coerceAtLeast(1f)
            val fade = (1f - progress) * (1f - progress * 0.4f)
            drawCircle(
                color = Color.White.copy(alpha = 0.28f * fade),
                radius = radius,
                center = origin,
                style = Stroke(width = (8.dp.toPx() * (1f - progress * 0.5f)).coerceAtLeast(2f)),
            )
        }

        if (!paused && energy > 0.01f) {
            val glowRadius = maxDist * (0.28f + energy * 0.25f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF66A6FF).copy(alpha = 0.18f * energy),
                        Color.Transparent,
                    ),
                    center = origin,
                    radius = glowRadius,
                ),
                radius = glowRadius,
                center = origin,
            )
        }
    }
}
