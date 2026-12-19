package com.willow.app.ui.settings

import android.animation.ValueAnimator
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.willow.app.BuildConfig
import com.willow.app.ai.ProviderPreset
import com.willow.app.ai.RambellerSettings
import com.willow.app.assistant.WillowAssistantService
import com.willow.app.ui.theme.GoogleSansFlex
import com.willow.app.ui.theme.WillowCard
import com.willow.app.ui.theme.WillowCardBright
import com.willow.app.ui.theme.WillowRed
import com.willow.app.ui.theme.WillowTextDim
import com.willow.app.whisper.SpeechModel
import com.willow.app.whisper.SpeechModels
import kotlinx.coroutines.delay

private val LANGUAGE_LABELS = mapOf(
    "auto" to "Auto",
    "en" to "English",
    "de" to "German",
    "fr" to "French",
    "es" to "Spanish",
    "it" to "Italian",
    "nl" to "Dutch",
    "pl" to "Polish",
    "hi" to "Hindi हिन्दी",
    "te" to "Telugu తెలుగు",
)

private val ConnectedGreen = Color(0xFF7BE07B)
private val AssistantBlue = Color(0xFF66A6FF)

object SettingsRoutes {
    const val HUB = "settings"
    const val ASSISTANT = "settings/assistant"
    const val ENGINE = "settings/engine"
    const val RAMBLER = "settings/rambler"
    const val ABOUT = "settings/about"
}

/** M3 Expressive segmented list item corner geometry: 24dp outer corners, 6dp inner seams. */
private fun expressiveSegmentShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 24.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

/** Staggered fade + gentle upward slide entrance for Material 3 Expressive items. */
@Composable
private fun Modifier.staggeredEntrance(index: Int): Modifier {
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val progress = remember { Animatable(if (animatorsEnabled) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (animatorsEnabled) {
            delay(index * 45L)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            )
        }
    }
    val p = progress.value
    return graphicsLayer {
        alpha = p
        translationY = (1f - p) * 20.dp.toPx()
    }
}

/**
 * Top-level Settings Hub using Material 3 Expressive segmented category lists,
 * where each category navigates to its own dedicated sub-page.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCategory: (String) -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val state by viewModel.state.collectAsState()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshAssistantStatus() }

    val activeModelName = SpeechModels.ALL.firstOrNull { it.key == state.activeModelKey }?.displayName ?: "Whistle"
    val activeLangLabel = LANGUAGE_LABELS[state.language] ?: state.language

    SettingsPageScaffold(
        title = "Settings",
        onBack = onBack,
        notice = state.notice,
        onConsumeNotice = viewModel::consumeNotice,
    ) {
        // Primary group: Capture, Speech, and AI categories
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SegmentedCategoryRow(
                shape = expressiveSegmentShape(0, 3),
                icon = Icons.Filled.PowerSettingsNew,
                iconTint = if (state.assistantEnabled) ConnectedGreen else WillowRed,
                containerColor = if (state.assistantEnabled) Color(0xFF142118) else WillowCard,
                title = "Power button assistant",
                summary = "Capture screen & transcribe on hold",
                trailing = {
                    StatusBadge(
                        label = if (state.assistantEnabled) "Connected" else "Set up",
                        active = state.assistantEnabled,
                    )
                },
                onClick = { onOpenCategory(SettingsRoutes.ASSISTANT) },
                modifier = Modifier.staggeredEntrance(0),
            )
            SegmentedCategoryRow(
                shape = expressiveSegmentShape(1, 3),
                icon = Icons.Filled.RecordVoiceOver,
                iconTint = AssistantBlue,
                title = "Voice engine & language",
                summary = "$activeModelName · $activeLangLabel",
                onClick = { onOpenCategory(SettingsRoutes.ENGINE) },
                modifier = Modifier.staggeredEntrance(1),
            )
            SegmentedCategoryRow(
                shape = expressiveSegmentShape(2, 3),
                icon = Icons.Filled.AutoAwesome,
                iconTint = MaterialTheme.colorScheme.secondary,
                title = "Rambeller AI format",
                summary = if (state.config.isConfigured) state.config.model else "Optional transcript cleanup",
                trailing = {
                    StatusBadge(
                        label = if (state.config.isConfigured) "Ready" else "Optional",
                        active = state.config.isConfigured,
                    )
                },
                onClick = { onOpenCategory(SettingsRoutes.RAMBLER) },
                modifier = Modifier.staggeredEntrance(2),
            )
        }

        // Secondary standalone group: About Willow
        SegmentedCategoryRow(
            shape = expressiveSegmentShape(0, 1),
            icon = Icons.Filled.SdStorage,
            iconTint = WillowTextDim,
            title = "About Willow",
            summary = "v${BuildConfig.VERSION_NAME} · On-device privacy & models",
            onClick = { onOpenCategory(SettingsRoutes.ABOUT) },
            modifier = Modifier.staggeredEntrance(3),
        )
    }
}

@Composable
fun AssistantSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshAssistantStatus()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshAssistantStatus() }

    val containerColor by animateColorAsState(
        targetValue = if (state.assistantEnabled) Color(0xFF142118) else WillowCard,
        animationSpec = tween(250),
        label = "assistant-page-container",
    )

    SettingsPageScaffold(
        title = "Power assistant",
        onBack = onBack,
        notice = state.notice,
        onConsumeNotice = viewModel::consumeNotice,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = containerColor,
            modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(0)
                .border(
                    1.dp,
                    if (state.assistantEnabled) ConnectedGreen.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.08f),
                    RoundedCornerShape(24.dp),
                ),
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "System role status",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    StatusBadge(
                        label = if (state.assistantEnabled) "Connected" else "Not enabled",
                        active = state.assistantEnabled,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Set Willow as your Default digital assistant app and toggle on \"Use screenshot\" in system settings.",
                    color = WillowTextDim,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(16.dp))
                FilledTonalButton(
                    onClick = {
                        try {
                            settingsLauncher.launch(WillowAssistantService.createAssistantSettingsIntent(context))
                        } catch (_: Exception) {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (state.assistantEnabled) ConnectedGreen.copy(alpha = 0.18f) else WillowRed,
                        contentColor = if (state.assistantEnabled) ConnectedGreen else Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 13.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (state.assistantEnabled) "Manage in Digital assistant settings" else "Open Digital assistant settings",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val steps = listOf(
                Triple(
                    Icons.Filled.PowerSettingsNew,
                    "Press and hold power button",
                    "Launches with a wave bulge over your screen and starts recording immediately.",
                ),
                Triple(
                    Icons.Filled.Screenshot,
                    "Blurred frosted backdrop",
                    "Shows a frosted capture of your screen with a subtle aurora while you speak, or tap Stop screen to detach it.",
                ),
                Triple(
                    Icons.Filled.Mic,
                    "Live text & save",
                    "Toggle Stop text anytime during capture, tap the timer pill to save, or tap X to discard.",
                ),
            )
            steps.forEachIndexed { idx, (icon, title, detail) ->
                Surface(
                    shape = expressiveSegmentShape(idx, steps.size),
                    color = WillowCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(idx + 1),
                ) {
                    Row(
                        Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(20.dp),
                        )
                        Column(Modifier.padding(start = 14.dp)) {
                            Text(text = title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(2.dp))
                            Text(text = detail, color = WillowTextDim, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EngineSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val state by viewModel.state.collectAsState()

    SettingsPageScaffold(
        title = "Voice engine",
        onBack = onBack,
        notice = state.notice,
        onConsumeNotice = viewModel::consumeNotice,
    ) {
        Text(
            text = "Speech models",
            color = WillowTextDim,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .padding(start = 6.dp)
                .staggeredEntrance(0),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SpeechModels.ALL.forEachIndexed { idx, model ->
                ModelCard(
                    model = model,
                    shape = expressiveSegmentShape(idx, SpeechModels.ALL.size),
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.staggeredEntrance(idx + 1),
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WillowCard,
            modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(SpeechModels.ALL.size + 1),
        ) {
            Column(Modifier.padding(20.dp)) {
                SectionHeader(Icons.Filled.Public, "Transcription language")
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Hindi and Telugu download their Shruti model automatically the first time you choose them.",
                    color = WillowTextDim,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RambellerSettings.TRANSCRIPTION_LANGUAGES.forEach { code ->
                        val selected = state.language == code
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setLanguage(code) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            label = { Text(LANGUAGE_LABELS.getValue(code)) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = WillowCardBright,
                                labelColor = Color.White.copy(alpha = 0.88f),
                                selectedContainerColor = WillowRed,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = Color.White.copy(alpha = 0.10f),
                                selectedBorderColor = Color.Transparent,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RambellerSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val state by viewModel.state.collectAsState()
    val config = state.config
    val preset = RambellerSettings.PRESETS.firstOrNull { it.baseUrl == config.baseUrl }
    var providerName by remember { mutableStateOf(preset?.name ?: "") }
    var customModelMode by remember { mutableStateOf(false) }

    SettingsPageScaffold(
        title = "Rambeller AI",
        onBack = onBack,
        notice = state.notice,
        onConsumeNotice = viewModel::consumeNotice,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WillowCard,
            modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(0)
                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        ) {
            Column(Modifier.padding(20.dp)) {
                SectionHeader(
                    icon = Icons.Filled.AutoAwesome,
                    title = "Provider configuration",
                    tint = MaterialTheme.colorScheme.secondary,
                    trailing = {
                        StatusBadge(
                            label = if (config.isConfigured) "Ready" else "Optional",
                            active = config.isConfigured,
                        )
                    },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Runs only when you tap Rambler Format. Removes fillers (um, uh, hmm) and organizes clean paragraphs without altering meaning.",
                    color = WillowTextDim,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(16.dp))

                ProviderDropdown(
                    selected = if (preset != null) providerName else if (config.baseUrl.isNotBlank()) "Custom" else "",
                    onSelected = { chosen ->
                        providerName = chosen.name
                        customModelMode = false
                        viewModel.applyPreset(chosen)
                    },
                )
                Spacer(Modifier.height(12.dp))

                val modelChoices = preset?.models ?: emptyList()
                if (preset != null && modelChoices.isNotEmpty() && !customModelMode) {
                    ModelDropdown(
                        selected = config.model,
                        choices = modelChoices,
                        onSelected = { chosen ->
                            if (chosen == CUSTOM_MODEL_SENTINEL) {
                                customModelMode = true
                            } else {
                                viewModel.updateConfig(config.copy(model = chosen))
                            }
                        },
                    )
                } else {
                    OutlinedTextField(
                        value = config.model,
                        onValueChange = { viewModel.updateConfig(config.copy(model = it)) },
                        label = { Text("Model") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = config.baseUrl,
                    onValueChange = { viewModel.updateConfig(config.copy(baseUrl = it)) },
                    label = { Text("API base URL") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))

                var showKey by remember { mutableStateOf(false) }
                OutlinedTextField(
                    value = config.apiKey,
                    onValueChange = { viewModel.updateConfig(config.copy(apiKey = it)) },
                    label = { Text("API key") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                Icons.Filled.Key,
                                contentDescription = if (showKey) "Hide key" else "Show key",
                                tint = WillowTextDim,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                AnimatedVisibility(visible = config.isConfigured) {
                    Text(
                        text = "Connected to ${config.model}.",
                        color = ConnectedGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun AboutSettingsScreen(
    onBack: () -> Unit,
) {
    SettingsPageScaffold(
        title = "About Willow",
        onBack = onBack,
    ) {
        val buildItems = listOf(
            "Version" to BuildConfig.VERSION_NAME,
            "Speech runtime" to "Cactus 4.2.2 · Whistle & Shruti (Apache-2.0)",
            "Typography" to "Google Sans Flex (SIL OFL 1.1)",
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            buildItems.forEachIndexed { idx, (label, value) ->
                Surface(
                    shape = expressiveSegmentShape(idx, buildItems.size),
                    color = WillowCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(idx),
                ) {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                        Text(text = label, color = WillowTextDim, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text(text = value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        Surface(
            shape = expressiveSegmentShape(0, 1),
            color = WillowCard,
            modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(buildItems.size),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(Icons.Filled.Lock, "Local-first privacy", tint = ConnectedGreen)
                Text(
                    text = "Audio recordings, screenshots, and Whistle/Shruti live transcriptions are stored and processed entirely on your device. Outbound requests happen only when you configure and explicitly tap Rambeller Format.",
                    color = WillowTextDim,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

// ------------------------------------------------------------ shared scaffolding

@Composable
private fun SettingsPageScaffold(
    title: String,
    onBack: () -> Unit,
    notice: String? = null,
    onConsumeNotice: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(notice) {
        notice?.let {
            snackbar.showSnackbar(it)
            onConsumeNotice()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            // Identical fixed-height top bar across Settings Hub & all category pages
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        lineHeight = 32.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                content()
                Spacer(Modifier.height(112.dp))
            }
        }

        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp),
        )
    }
}

@Composable
private fun SegmentedCategoryRow(
    shape: RoundedCornerShape,
    icon: ImageVector,
    iconTint: Color,
    title: String,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = WillowCard,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "cat-press-scale",
    )

    Surface(
        shape = shape,
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 16.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    color = WillowTextDim,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            trailing?.let {
                it()
                Spacer(Modifier.width(6.dp))
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = WillowTextDim,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    tint: Color = WillowRed,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Text(
            text = title,
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        )
        trailing?.invoke()
    }
}

@Composable
private fun StatusBadge(label: String, active: Boolean) {
    val bg by animateColorAsState(
        targetValue = if (active) ConnectedGreen.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f),
        animationSpec = tween(220),
        label = "status-bg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) ConnectedGreen else WillowTextDim,
        animationSpec = tween(220),
        label = "status-fg",
    )
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = if (active) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ModelCard(
    model: SpeechModel,
    shape: RoundedCornerShape,
    state: SettingsViewModel.UiState,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val isActive = state.activeModelKey == model.key
    val isDownloaded = model.key in state.downloaded
    val progress = state.downloadProgress[model.key]
    val isBusy = state.busyModelKey == model.key

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "model-press-scale",
    )

    Box(
        modifier
            .fillMaxWidth()
            .height(132.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(
                if (isActive) {
                    Modifier.border(2.dp, Color.White.copy(alpha = 0.88f), shape)
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isBusy,
            ) {
                when {
                    isDownloaded -> viewModel.selectModel(model)
                    else -> viewModel.downloadModel(model)
                }
            },
    ) {
        Image(
            painter = painterResource(model.artwork),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Black.copy(alpha = 0.62f), Color.Black.copy(alpha = 0.18f), Color.Transparent),
                    ),
                ),
        )
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = model.displayName,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = model.provider,
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                )
                Spacer(Modifier.weight(1f))
                AnimatedVisibility(
                    visible = isActive,
                    enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.8f),
                    exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.8f),
                ) {
                    EngineChip("Active", filled = true, icon = Icons.Filled.Check)
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = model.languageSummary,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    isBusy || progress != null -> {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${((progress ?: 0f) * 100).toInt()}%",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    model.key == "whistle" -> {
                        EngineChip("Bundled", filled = false)
                        EngineChip(mbLabel(model.sizeBytes), filled = false)
                    }

                    isDownloaded -> {
                        EngineChip("Downloaded", filled = false, icon = Icons.Filled.Check)
                        EngineChip(mbLabel(model.sizeBytes), filled = false)
                        if (!isActive) {
                            Icon(
                                Icons.Filled.RemoveCircleOutline,
                                contentDescription = "Delete ${model.displayName}",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { viewModel.deleteModel(model) },
                            )
                        }
                    }

                    else -> {
                        EngineChip("Download ${mbLabel(model.sizeBytes)}", filled = true, icon = Icons.Filled.Download)
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineChip(label: String, filled: Boolean, icon: ImageVector? = null) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) Color.White else Color.Black.copy(alpha = 0.48f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = if (filled) Color.Black else Color.White, modifier = Modifier.size(12.dp)) }
        Text(
            text = label,
            color = if (filled) Color.Black else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun mbLabel(bytes: Long): String = "%.1f MB".format(bytes / 1_000_000f)

private const val CUSTOM_MODEL_SENTINEL = "…custom model"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProviderDropdown(selected: String, onSelected: (ProviderPreset) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selected.ifBlank { "Choose a provider" },
            onValueChange = {},
            readOnly = true,
            label = { Text("Provider") },
            shape = RoundedCornerShape(18.dp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            RambellerSettings.PRESETS.forEach { preset ->
                DropdownMenuItem(
                    text = { Text(preset.name) },
                    onClick = {
                        expanded = false
                        onSelected(preset)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelDropdown(selected: String, choices: List<String>, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selected.ifBlank { "Choose a model" },
            onValueChange = {},
            readOnly = true,
            label = { Text("Model") },
            shape = RoundedCornerShape(18.dp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            choices.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(choice) },
                    onClick = {
                        expanded = false
                        onSelected(choice)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("Custom…") },
                onClick = {
                    expanded = false
                    onSelected(CUSTOM_MODEL_SENTINEL)
                },
            )
        }
    }
}
