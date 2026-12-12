package com.example.drishya.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.model.*
import com.example.drishya.ui.components.DrishyaGradientButton
import com.example.drishya.ui.components.DrishyaTopBar
import com.example.drishya.ui.components.formatDurationSeconds
import com.example.drishya.viewmodel.DrishyaViewModel
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AudioToVideoScreen(
    viewModel: DrishyaViewModel,
    strings: DrishyaStrings,
    onBack: () -> Unit,
    onGenerateStarted: () -> Unit
) {
    val draft by viewModel.audioDraft.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val context = LocalContext.current
    var activePicker by remember { mutableStateOf<String?>(null) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var name = "audio_clip.mp3"
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && idx >= 0) name = cursor.getString(idx)
                }
            }
            viewModel.importAudioOrVideoUri(uri, name)
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.toggleAudioWorkflowRecording()
        else viewModel.showToast("Microphone permission is needed to record audio")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        DrishyaTopBar(title = strings.audioToVideo, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Card 1: Large Upload Audio/Video Card + Record Now + Waveform Preview
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    CardSectionHeader(icon = Icons.Rounded.GraphicEq, title = strings.uploadAudioOrVideo)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Upload Drop Zone
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(CrimsonSoftBg.copy(alpha = 0.55f))
                            .border(1.5.dp, CrimsonPrimary.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                            .clickable {
                                mediaPickerLauncher.launch(arrayOf("audio/*", "video/*"))
                            }
                            .padding(vertical = 22.dp, horizontal = 16.dp)
                            .testTag("audio_upload_card"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(CrimsonPrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.CloudUpload, null, tint = PureWhite, modifier = Modifier.size(28.dp))
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = strings.uploadAudioOrVideo,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.uploadAudioHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Record Now button (MediaRecorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) viewModel.toggleAudioWorkflowRecording()
                                else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (draft.isRecording) CrimsonPrimary else Color.Transparent,
                                contentColor = if (draft.isRecording) PureWhite else CrimsonPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("audio_record_now_btn")
                        ) {
                            Icon(
                                imageVector = if (draft.isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (draft.isRecording) "${strings.stopRecording} (${formatDurationSeconds(draft.recordingSeconds)})"
                                else strings.recordNow,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Live recording waveform OR imported audio player + waveform
                    if (draft.isRecording) {
                        Spacer(modifier = Modifier.height(12.dp))
                        WaveformBarsView(bars = draft.liveWaveform, activeColor = CrimsonPrimary)
                    } else if (draft.importedAudio != null) {
                        val info = draft.importedAudio!!
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { viewModel.togglePreviewImportedAudio() },
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(CrimsonPrimary)
                                            .testTag("audio_preview_play_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (draft.isPlayingPreview) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = "Play audio",
                                            tint = PureWhite
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = info.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${strings.audioDurationLabel}: ${formatDurationSeconds((info.durationMs / 1000).toInt())}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                WaveformBarsView(bars = info.waveformBars, activeColor = CrimsonPrimary)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Language Auto-detect / Manual override + Transcribe button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = draft.autoDetectLanguage,
                                onClick = { viewModel.updateAudioDraft { it.copy(autoDetectLanguage = !it.autoDetectLanguage) } },
                                label = { Text("Auto-detect") }
                            )
                            if (!draft.autoDetectLanguage) {
                                InlinePickerChip(Icons.Rounded.Translate, draft.language.nativeLabel) { activePicker = "language" }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Button(
                                onClick = { viewModel.transcribeImportedAudio() },
                                enabled = !draft.isTranscribing,
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = InkBlack),
                                modifier = Modifier.testTag("audio_transcribe_btn")
                            ) {
                                Icon(Icons.Rounded.Subtitles, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.transcribeAudio, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        if (draft.isTranscribing) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { draft.transcriptionProgress.coerceIn(0.05f, 1f) },
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                                color = CrimsonPrimary
                            )
                        }
                    }
                }
            }

            // Card 2: Editable Transcript Box (fix mistakes before generating)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    CardSectionHeader(icon = Icons.Rounded.EditNote, title = strings.transcriptTitle)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft.editedTranscript,
                        onValueChange = { viewModel.updateAudioDraft { d -> d.copy(editedTranscript = it) } },
                        placeholder = { Text(strings.transcriptHint, style = MaterialTheme.typography.bodyMedium) },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audio_transcript_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.replaceWithAiVoice,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (draft.replaceWithAiVoice) "Gemini TTS will replace original narration" else strings.originalAudioUsed,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = draft.replaceWithAiVoice,
                            onCheckedChange = { v -> viewModel.updateAudioDraft { it.copy(replaceWithAiVoice = v) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = CrimsonPrimary)
                        )
                    }
                }
            }

            // Card 3: Your video (same tappable sentence & Short/Long orientation selector as Script to Video)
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
                        if (draft.replaceWithAiVoice) {
                            InlineLabel(", voiced by")
                            InlinePickerChip(Icons.Rounded.Mic, "${voiceOption.gender} ${voiceOption.id}") { activePicker = "voice" }
                        }
                        InlineLabel("with")
                        InlinePickerChip(Icons.Rounded.Title, draft.captionStyle.label) { activePicker = "caption" }
                        InlineLabel("subtitles.")
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Orientation Toggle: Short 9:16 | Long 16:9 (no minimum length check for Audio to Video)
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            val isPortrait = draft.orientation == VideoOrientation.PORTRAIT_9_16
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (isPortrait) CrimsonPrimary else Color.Transparent)
                                    .clickable { viewModel.updateAudioDraft { it.copy(orientation = VideoOrientation.PORTRAIT_9_16) } }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Short (9:16)",
                                    color = if (isPortrait) PureWhite else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (!isPortrait) CrimsonPrimary else Color.Transparent)
                                    .clickable { viewModel.updateAudioDraft { it.copy(orientation = VideoOrientation.LANDSCAPE_16_9) } }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Long (16:9)",
                                    color = if (!isPortrait) PureWhite else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    val durText = draft.importedAudio?.let { formatDurationSeconds((it.durationMs / 1000).toInt()) } ?: "0:00"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.GraphicEq, null, modifier = Modifier.size(16.dp), tint = CrimsonPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${strings.audioDurationLabel}: $durText · No min length",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Card 4: Finishing Touches (same toggles)
            FinishingTouchesCard(
                strings = strings,
                highlightWords = draft.highlightSpokenWords,
                soundEffects = draft.soundEffects,
                freeMusic = draft.freeMusic,
                naturalPauses = false,
                showNaturalPauses = false,
                onHighlightChange = { v -> viewModel.updateAudioDraft { it.copy(highlightSpokenWords = v) } },
                onSfxChange = { v -> viewModel.updateAudioDraft { it.copy(soundEffects = v) } },
                onMusicChange = { v -> viewModel.updateAudioDraft { it.copy(freeMusic = v) } },
                onPausesChange = {}
            )

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Gradient CTA button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            DrishyaGradientButton(
                text = strings.generateVideo,
                icon = Icons.Rounded.PlayArrow,
                enabled = draft.importedAudio != null,
                onClick = {
                    viewModel.startAudioToVideoGeneration()
                    onGenerateStarted()
                },
                testTagName = "audio_generate_video_button"
            )
        }
    }

    if (activePicker != null) {
        ModalBottomSheet(onDismissRequest = { activePicker = null }) {
            WorkflowPickerSheetContent(
                pickerType = activePicker!!,
                language = prefs.uiLanguage,
                selectedVoiceId = draft.voiceId,
                voiceSpeed = draft.voiceSpeed,
                onSelectOrientation = { o ->
                    viewModel.updateAudioDraft { it.copy(orientation = o) }
                    activePicker = null
                },
                onSelectTemplate = { t ->
                    viewModel.updateAudioDraft { it.copy(template = t, captionStyle = t.defaultCaptionStyle) }
                    activePicker = null
                },
                onSelectVisualSource = { v ->
                    viewModel.updateAudioDraft { it.copy(visualSourceMode = v) }
                    activePicker = null
                },
                onSelectVoice = { id, spd ->
                    viewModel.updateAudioDraft { it.copy(voiceId = id, voiceSpeed = spd) }
                },
                onPreviewVoice = { id, spd ->
                    viewModel.previewVoice(id, spd, draft.language)
                },
                onSelectLanguage = { l ->
                    viewModel.updateAudioDraft { it.copy(language = l) }
                    activePicker = null
                },
                onSelectCaption = { c ->
                    viewModel.updateAudioDraft { it.copy(captionStyle = c) }
                    activePicker = null
                },
                onDone = { activePicker = null }
            )
        }
    }
}

@Composable
private fun WaveformBarsView(bars: List<Float>, activeColor: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
    ) {
        if (bars.isEmpty()) return@Canvas
        val barSpace = size.width / bars.size
        val barWidth = (barSpace * 0.56f).coerceAtLeast(3f)
        bars.forEachIndexed { idx, amp ->
            val h = (size.height * amp.coerceIn(0.15f, 1.0f))
            val top = (size.height - h) / 2f
            drawRoundRect(
                color = activeColor.copy(alpha = 0.55f + 0.45f * amp),
                topLeft = Offset(idx * barSpace + (barSpace - barWidth) / 2f, top),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
