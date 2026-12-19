package com.willow.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.willow.app.ui.record.formatElapsed

/** Live recording state & callbacks bridged into the persistent floating bar. */
data class RecordingPillControls(
    val elapsedMs: Long,
    val amplitude: Float,
    val paused: Boolean,
    val saving: Boolean,
    val onTogglePause: () -> Unit,
    val onStopAndSave: () -> Unit,
    val onDiscard: () -> Unit,
)

/**
 * Consistent frosted-glass floating pill navigation bar across the app:
 * - State 1 (record): transforms smoothly into [RecordingPillBar]
 * - State 2 (library / detail): blue play icon in a white circle
 * - State 3 (settings & subpages): green gear icon in a white circle
 * - State 4 (search): detached search button becomes a white circle with yellow search icon
 */
@Composable
fun FloatingNavBar(
    current: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    recordingControls: RecordingPillControls? = null,
) {
    val showRecordingPill = current == "record"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = showRecordingPill,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(
                    initialScale = 0.88f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                )) togetherWith (fadeOut(tween(150)) + scaleOut(targetScale = 0.92f))
            },
            label = "nav-to-recording-pill",
        ) { isRecording ->
            if (isRecording) {
                RecordingPillBar(
                    controls = recordingControls ?: RecordingPillControls(
                        elapsedMs = 0L,
                        amplitude = 0f,
                        paused = false,
                        saving = false,
                        onTogglePause = {},
                        onStopAndSave = {},
                        onDiscard = {},
                    ),
                )
            } else {
                NavigationPills(current = current, onNavigate = onNavigate)
            }
        }
    }
}

@Composable
private fun SolidGreyPillBackdrop(
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clip(shape)
            .background(Color(0xFF2C2C2E), shape)
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape),
    )
}

@Composable
private fun NavigationPills(
    current: String,
    onNavigate: (String) -> Unit,
) {
    val inactiveTint = Color.White.copy(alpha = 0.52f)
    val pillShape = RoundedCornerShape(50)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Main frosted navigation pill: Record (red burst), Library (blue play), Settings (green gear).
        Box(
            Modifier
                .width(IntrinsicSize.Min)
                .height(IntrinsicSize.Min)
                .clip(pillShape),
        ) {
            SolidGreyPillBackdrop(shape = pillShape, modifier = Modifier.matchParentSize())

            Row(
                Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val recordSelected = current == "record"
                val recordCircleBg by animateColorAsState(
                    if (recordSelected) Color.White else Color.Transparent,
                    tween(200),
                    label = "record-bg",
                )
                val recordTint by animateColorAsState(
                    if (recordSelected) Color(0xFFFF3B30) else inactiveTint,
                    tween(200),
                    label = "record-tint",
                )
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(recordCircleBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onNavigate("record") },
                    contentAlignment = Alignment.Center,
                ) {
                    BurstIcon(
                        color = recordTint,
                        modifier = Modifier.size(26.dp),
                    )
                }

                NavPillIconItem(
                    selected = current == "library" || current.startsWith("detail"),
                    icon = Icons.Filled.PlayArrow,
                    label = "Recordings",
                    activeTint = Color(0xFF3D6BF3),
                    inactiveTint = inactiveTint,
                    iconSize = 24.dp,
                    onClick = { onNavigate("library") },
                )

                NavPillIconItem(
                    selected = current == "settings" || current.startsWith("settings/"),
                    icon = Icons.Filled.Settings,
                    label = "Settings",
                    activeTint = Color(0xFF28CD41),
                    inactiveTint = inactiveTint,
                    iconSize = 22.dp,
                    onClick = { onNavigate("settings") },
                )
            }
        }

        // Detached Global Search button: frosted blurred rounded square -> white circle with yellow search icon.
        val searchSelected = current == "search"
        val searchCorner by animateDpAsState(
            targetValue = if (searchSelected) 28.dp else 18.dp,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "search-corner",
        )
        val searchTint by animateColorAsState(
            targetValue = if (searchSelected) Color(0xFFF5B800) else inactiveTint,
            animationSpec = tween(200),
            label = "search-tint",
        )
        val searchShape = RoundedCornerShape(searchCorner)
        Box(
            Modifier
                .size(56.dp)
                .clip(searchShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onNavigate("search") },
            contentAlignment = Alignment.Center,
        ) {
            if (searchSelected) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(Color.White, searchShape),
                )
            } else {
                SolidGreyPillBackdrop(shape = searchShape, modifier = Modifier.matchParentSize())
            }
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "Global search",
                tint = searchTint,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun NavPillIconItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    activeTint: Color,
    inactiveTint: Color,
    iconSize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) Color.White else Color.Transparent,
        animationSpec = tween(200),
        label = "nav-bg-$label",
    )
    val tint by animateColorAsState(
        targetValue = if (selected) activeTint else inactiveTint,
        animationSpec = tween(200),
        label = "nav-tint-$label",
    )
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Recording pill bar (State 1 transformed & Assistant recording state):
 * Scalloped white Pause/Resume button (blue icon), white TimerPill (0:30 + red burst),
 * and crisp white X discard button.
 */
@Composable
fun RecordingPillBar(
    controls: RecordingPillControls,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
    ) {
        ScallopedControlButton(onClick = controls.onTogglePause) {
            Icon(
                imageVector = if (controls.paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                contentDescription = if (controls.paused) "Resume" else "Pause",
                tint = Color(0xFF3B7BFF),
                modifier = Modifier.size(32.dp),
            )
        }

        if (controls.saving) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(54.dp),
            )
        } else {
            TimerPill(
                elapsedText = formatElapsed(controls.elapsedMs),
                amplitude = controls.amplitude,
                recording = !controls.paused,
                onTap = controls.onStopAndSave,
            )
        }

        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = controls.onDiscard,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Discard recording",
                tint = Color.White,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}
