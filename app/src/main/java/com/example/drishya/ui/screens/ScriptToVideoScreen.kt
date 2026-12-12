package com.example.drishya.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.model.*
import com.example.drishya.ui.components.DrishyaGradientButton
import com.example.drishya.ui.components.DrishyaTopBar
import com.example.drishya.ui.components.formatDurationSeconds
import com.example.drishya.viewmodel.DrishyaViewModel
import com.example.drishya.viewmodel.ScriptWorkflowDraft
import com.example.ui.theme.*
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ScriptToVideoScreen(
    viewModel: DrishyaViewModel,
    strings: DrishyaStrings,
    onBack: () -> Unit,
    onGenerateStarted: () -> Unit
) {
    val draft by viewModel.scriptDraft.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val context = LocalContext.current

    var showAiMenu by remember { mutableStateOf(false) }
    var showSplitMenu by remember { mutableStateOf(false) }
    var activePicker by remember { mutableStateOf<String?>(null) } // orientation, template, visual, voice, language, caption

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.toggleScriptVoiceRecording()
        else viewModel.showToast("Microphone permission is needed to record your voice")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        DrishyaTopBar(title = strings.scriptToVideo, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Card 1: Your script (exact match to reference)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    CardSectionHeader(
                        icon = Icons.Rounded.Description,
                        title = strings.yourScript,
                        trailing = {
                            // Voice record shortcut ("Record my voice")
                            TextButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) viewModel.toggleScriptVoiceRecording()
                                    else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                modifier = Modifier.testTag("script_record_voice_btn")
                            ) {
                                Icon(
                                    imageVector = if (draft.isRecordingVoice) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = "Record my voice",
                                    tint = if (draft.isRecordingVoice) CrimsonPrimary else MutedText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (draft.isRecordingVoice) "${draft.recordingSeconds}s" else if (draft.recordedVoicePath != null) "Voice ✓" else "Record",
                                    color = if (draft.isRecordingVoice || draft.recordedVoicePath != null) CrimsonPrimary else MutedText,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = draft.script,
                            onValueChange = { if (it.length <= 5000) viewModel.updateScriptDraft { d -> d.copy(script = it) } },
                            placeholder = { Text(strings.scriptPlaceholder, style = MaterialTheme.typography.bodyMedium) },
                            minLines = 4,
                            maxLines = 7,
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CrimsonPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("script_input_box")
                        )
                        Text(
                            text = "${draft.script.length}/5000",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 12.dp, bottom = 8.dp)
                        )
                    }

                    if (draft.isEditingAi) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                            color = CrimsonPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Two Pills Row: Edit with AI + Scenes: sentences/paragraphs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = LavenderTint,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable { showAiMenu = true }
                                    .testTag("script_edit_with_ai_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, null, tint = LavenderText, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.editWithAi, style = MaterialTheme.typography.labelLarge, color = LavenderText)
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = LavenderText, modifier = Modifier.size(18.dp))
                                }
                            }
                            DropdownMenu(expanded = showAiMenu, onDismissRequest = { showAiMenu = false }) {
                                DropdownMenuItem(text = { Text("✨ Rewrite sharper") }, onClick = { showAiMenu = false; viewModel.editScriptWithAi("rewrite") })
                                DropdownMenuItem(text = { Text("📈 Expand to target length") }, onClick = { showAiMenu = false; viewModel.editScriptWithAi("expand") })
                                DropdownMenuItem(text = { Text("✂️ Shorten & tighten") }, onClick = { showAiMenu = false; viewModel.editScriptWithAi("shorten") })
                                DropdownMenuItem(text = { Text("🌐 Translate to मराठी") }, onClick = { showAiMenu = false; viewModel.editScriptWithAi("translate_mr") })
                                DropdownMenuItem(text = { Text("🌐 Translate to हिंदी") }, onClick = { showAiMenu = false; viewModel.editScriptWithAi("translate_hi") })
                                DropdownMenuItem(text = { Text("🌐 Translate to English") }, onClick = { showAiMenu = false; viewModel.editScriptWithAi("translate_en") })
                                DropdownMenuItem(text = { Text("⚡ Generate 3-sec Hook") }, onClick = { showAiMenu = false; viewModel.generateHookForScript() })
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable { showSplitMenu = true }
                                    .testTag("script_scenes_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.FormatListBulleted, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        "${strings.scenesLabel}: ${draft.splitMode.labelEn}",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                    Icon(Icons.Rounded.KeyboardArrowDown, null, modifier = Modifier.size(18.dp))
                                }
                            }
                            DropdownMenu(expanded = showSplitMenu, onDismissRequest = { showSplitMenu = false }) {
                                SceneSplitMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = { Text("${strings.scenesLabel}: ${mode.labelEn}") },
                                        onClick = {
                                            viewModel.updateScriptDraft { it.copy(splitMode = mode) }
                                            showSplitMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // First-3-seconds Hook preview card if generated
                    if (draft.hookText.isNotBlank() || draft.isGeneratingHook) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CrimsonSoftBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Bolt, null, tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.hookGeneratorTitle, style = MaterialTheme.typography.labelLarge, color = CrimsonDeep)
                                    Spacer(modifier = Modifier.weight(1f))
                                    TextButton(
                                        onClick = { viewModel.generateHookForScript() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text(strings.regenerateHook, style = MaterialTheme.typography.labelSmall, color = CrimsonPrimary)
                                    }
                                }
                                if (draft.isGeneratingHook) {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = CrimsonPrimary)
                                } else {
                                    Text(draft.hookText, style = MaterialTheme.typography.bodyMedium, color = InkBlack)
                                }
                            }
                        }
                    }
                }
            }

            // Card 2: Your video (Tappable Mad-libs chips + Short/Long toggle + slider + word count)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    CardSectionHeader(icon = Icons.Rounded.OndemandVideo, title = strings.yourVideo)
                    Spacer(modifier = Modifier.height(12.dp))

                    val voiceOption = DrishyaVoices.byId(draft.voiceId)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        InlineLabel("A")
                        InlinePickerChip(Icons.Rounded.StayCurrentPortrait, draft.orientation.label) { activePicker = "orientation" }
                        InlineLabel("video using")
                        InlinePickerChip(Icons.Rounded.Movie, draft.template.localizedTitle(prefs.uiLanguage)) { activePicker = "template" }
                        InlineLabel(", built from")
                        InlinePickerChip(Icons.Rounded.Collections, draft.visualSourceMode.labelEn) { activePicker = "visual" }
                        InlineLabel(", read by")
                        InlinePickerChip(Icons.Rounded.Mic, "${voiceOption.gender} ${voiceOption.id}") { activePicker = "voice" }
                        InlineLabel("in")
                        InlinePickerChip(Icons.Rounded.Translate, draft.language.nativeLabel) { activePicker = "language" }
                        InlineLabel("with")
                        InlinePickerChip(Icons.Rounded.Title, draft.captionStyle.label) { activePicker = "caption" }
                        InlineLabel("subtitles.")
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Short (min 2 min) | Long (min 7 min) Segmented Toggle
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (!draft.isLongMode) CrimsonPrimary else Color.Transparent)
                                    .clickable {
                                        viewModel.updateScriptDraft {
                                            it.copy(
                                                isLongMode = false,
                                                orientation = VideoOrientation.PORTRAIT_9_16,
                                                customMinutes = it.customMinutes.coerceIn(2f, 6f)
                                            )
                                        }
                                    }
                                    .padding(vertical = 12.dp)
                                    .testTag("toggle_short_video"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = strings.shortOption,
                                    color = if (!draft.isLongMode) PureWhite else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (draft.isLongMode) CrimsonPrimary else Color.Transparent)
                                    .clickable {
                                        viewModel.updateScriptDraft {
                                            it.copy(
                                                isLongMode = true,
                                                orientation = VideoOrientation.LANDSCAPE_16_9,
                                                customMinutes = it.customMinutes.coerceAtLeast(7f)
                                            )
                                        }
                                    }
                                    .padding(vertical = 12.dp)
                                    .testTag("toggle_long_video"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = strings.longOption,
                                    color = if (draft.isLongMode) PureWhite else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Optional custom target length slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Target: ${draft.customMinutes.roundToInt()} min (${draft.orientation.ratioText})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Slider(
                            value = draft.customMinutes,
                            onValueChange = { viewModel.updateScriptDraft { d -> d.copy(customMinutes = it) } },
                            valueRange = if (draft.isLongMode) 7f..20f else 2f..6f,
                            colors = SliderDefaults.colors(thumbColor = CrimsonPrimary, activeTrackColor = CrimsonPrimary),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Live Word Count & Estimated Duration (~150 words/min)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Schedule, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${strings.wordsLabel}: ${draft.wordCount}  ·  ${strings.estLabel} ${formatDurationSeconds(draft.estimatedSeconds)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (draft.isBelowMinimum) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFFFF7ED),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.WarningAmber, null, tint = AccentAmber, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.belowMinWarning,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF9A3412),
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { viewModel.editScriptWithAi("expand") },
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Text(strings.autoExpandBtn, color = CrimsonPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Card 3: Finishing touches (2x2 toggle grid matching reference)
            FinishingTouchesCard(
                strings = strings,
                highlightWords = draft.highlightSpokenWords,
                soundEffects = draft.soundEffects,
                freeMusic = draft.freeMusic,
                naturalPauses = draft.naturalPauses,
                showNaturalPauses = true,
                onHighlightChange = { v -> viewModel.updateScriptDraft { it.copy(highlightSpokenWords = v) } },
                onSfxChange = { v -> viewModel.updateScriptDraft { it.copy(soundEffects = v) } },
                onMusicChange = { v -> viewModel.updateScriptDraft { it.copy(freeMusic = v) } },
                onPausesChange = { v -> viewModel.updateScriptDraft { it.copy(naturalPauses = v) } }
            )

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Sticky Gradient Primary CTA
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            DrishyaGradientButton(
                text = strings.generateVideo,
                icon = Icons.Rounded.PlayArrow,
                onClick = {
                    viewModel.startScriptToVideoGeneration()
                    onGenerateStarted()
                },
                testTagName = "script_generate_video_button"
            )
        }
    }

    // Bottom Sheet Pickers for the tappable sentence
    if (activePicker != null) {
        ModalBottomSheet(onDismissRequest = { activePicker = null }) {
            WorkflowPickerSheetContent(
                pickerType = activePicker!!,
                language = prefs.uiLanguage,
                selectedVoiceId = draft.voiceId,
                voiceSpeed = draft.voiceSpeed,
                onSelectOrientation = { o ->
                    viewModel.updateScriptDraft { it.copy(orientation = o, isLongMode = o == VideoOrientation.LANDSCAPE_16_9) }
                    activePicker = null
                },
                onSelectTemplate = { t ->
                    viewModel.applyTemplateToScriptDraft(t)
                    activePicker = null
                },
                onSelectVisualSource = { v ->
                    viewModel.updateScriptDraft { it.copy(visualSourceMode = v) }
                    activePicker = null
                },
                onSelectVoice = { id, spd ->
                    viewModel.updateScriptDraft { it.copy(voiceId = id, voiceSpeed = spd) }
                },
                onPreviewVoice = { id, spd ->
                    viewModel.previewVoice(id, spd, draft.language)
                },
                onSelectLanguage = { l ->
                    viewModel.updateScriptDraft { it.copy(language = l) }
                    activePicker = null
                },
                onSelectCaption = { c ->
                    viewModel.updateScriptDraft { it.copy(captionStyle = c) }
                    activePicker = null
                },
                onDone = { activePicker = null }
            )
        }
    }
}

@Composable
fun CardSectionHeader(
    icon: ImageVector,
    title: String,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(CrimsonSoftBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = CrimsonPrimary, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

@Composable
fun InlineLabel(text: String) {
    Box(modifier = Modifier.height(34.dp), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun InlinePickerChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.width(2.dp))
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, modifier = Modifier.size(15.dp), tint = MutedText)
        }
    }
}

@Composable
fun FinishingTouchesCard(
    strings: DrishyaStrings,
    highlightWords: Boolean,
    soundEffects: Boolean,
    freeMusic: Boolean,
    naturalPauses: Boolean,
    showNaturalPauses: Boolean,
    onHighlightChange: (Boolean) -> Unit,
    onSfxChange: (Boolean) -> Unit,
    onMusicChange: (Boolean) -> Unit,
    onPausesChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            CardSectionHeader(icon = Icons.Rounded.AutoFixHigh, title = strings.finishingTouches)
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FinishingToggleTile(
                    icon = Icons.Rounded.TextFields,
                    iconBg = Color(0xFFFCE7F3),
                    iconTint = CrimsonPrimary,
                    label = strings.highlightSpokenWords,
                    checked = highlightWords,
                    onCheckedChange = onHighlightChange,
                    modifier = Modifier.weight(1f)
                )
                FinishingToggleTile(
                    icon = Icons.Rounded.VolumeUp,
                    iconBg = LavenderTint,
                    iconTint = LavenderText,
                    label = strings.soundEffects,
                    checked = soundEffects,
                    onCheckedChange = onSfxChange,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FinishingToggleTile(
                    icon = Icons.Rounded.MusicNote,
                    iconBg = Color(0xFFDCFCE7),
                    iconTint = AccentGreen,
                    label = strings.freeMusic,
                    checked = freeMusic,
                    onCheckedChange = onMusicChange,
                    modifier = Modifier.weight(1f)
                )
                if (showNaturalPauses) {
                    FinishingToggleTile(
                        icon = Icons.Rounded.Pause,
                        iconBg = Color(0xFFDBEAFE),
                        iconTint = AccentBlue,
                        label = strings.naturalPauses,
                        checked = naturalPauses,
                        onCheckedChange = onPausesChange,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FinishingToggleTile(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 2
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PureWhite,
                    checkedTrackColor = CrimsonPrimary
                )
            )
        }
    }
}

@Composable
fun WorkflowPickerSheetContent(
    pickerType: String,
    language: AppLanguage,
    selectedVoiceId: String,
    voiceSpeed: Float,
    onSelectOrientation: (VideoOrientation) -> Unit,
    onSelectTemplate: (VideoTemplate) -> Unit,
    onSelectVisualSource: (VisualSourceMode) -> Unit,
    onSelectVoice: (String, Float) -> Unit,
    onPreviewVoice: (String, Float) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectCaption: (CaptionStyle) -> Unit,
    onDone: () -> Unit
) {
    var genderFilter by remember { mutableStateOf("All") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 24.dp)
    ) {
        when (pickerType) {
            "orientation" -> {
                Text("Orientation & Resolution", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                VideoOrientation.entries.forEach { o ->
                    ListItem(
                        headlineContent = { Text("${o.label} (${o.ratioText})") },
                        supportingContent = { Text("${o.width} × ${o.height} px") },
                        modifier = Modifier.clickable { onSelectOrientation(o) }
                    )
                }
            }
            "template" -> {
                Text("Select Video Template", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                VideoTemplate.entries.forEach { t ->
                    ListItem(
                        headlineContent = { Text(t.localizedTitle(language), fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text(t.subtitleEn) },
                        modifier = Modifier.clickable { onSelectTemplate(t) }
                    )
                }
            }
            "visual" -> {
                Text("Visual Source", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                VisualSourceMode.entries.forEach { v ->
                    ListItem(
                        headlineContent = { Text(v.labelEn, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.clickable { onSelectVisualSource(v) }
                    )
                }
            }
            "voice" -> {
                Text("Gemini TTS Voices (10)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Male", "Female").forEach { g ->
                        FilterChip(
                            selected = genderFilter == g,
                            onClick = { genderFilter = g },
                            label = { Text(g) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Voice speed: ${"%.2f".format(voiceSpeed)}x", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = voiceSpeed,
                    onValueChange = { onSelectVoice(selectedVoiceId, it) },
                    valueRange = 0.7f..1.4f,
                    colors = SliderDefaults.colors(thumbColor = CrimsonPrimary, activeTrackColor = CrimsonPrimary)
                )
                val filtered = DrishyaVoices.all.filter { genderFilter == "All" || it.gender == genderFilter }
                filtered.forEach { v ->
                    val isSel = v.id == selectedVoiceId
                    ListItem(
                        headlineContent = { Text(v.displayName, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium) },
                        supportingContent = { Text("${v.gender} · ${v.tone}") },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onPreviewVoice(v.id, voiceSpeed) }) {
                                    Icon(Icons.Rounded.PlayCircle, "Preview voice", tint = CrimsonPrimary)
                                }
                                if (isSel) Icon(Icons.Rounded.CheckCircle, null, tint = CrimsonPrimary)
                            }
                        },
                        modifier = Modifier.clickable { onSelectVoice(v.id, voiceSpeed) }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                DrishyaGradientButton(text = "Done", onClick = onDone)
            }
            "language" -> {
                Text("Spoken Language", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                AppLanguage.entries.forEach { l ->
                    ListItem(
                        headlineContent = { Text("${l.nativeLabel} (${l.englishName})", fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.clickable { onSelectLanguage(l) }
                    )
                }
            }
            "caption" -> {
                Text("Caption Style", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                CaptionStyle.entries.forEach { c ->
                    ListItem(
                        headlineContent = { Text(c.label, fontWeight = FontWeight.Bold) },
                        supportingContent = { Text(c.description) },
                        modifier = Modifier.clickable { onSelectCaption(c) }
                    )
                }
            }
        }
    }
}
