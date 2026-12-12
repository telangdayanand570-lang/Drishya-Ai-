package com.example.drishya.ui.screens

import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.drishya.engine.VisualMediaEngine
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.ui.components.DrishyaGradientButton
import com.example.drishya.ui.components.DrishyaTopBar
import com.example.drishya.viewmodel.DrishyaViewModel
import com.example.drishya.viewmodel.ExportUiState
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun ExportScreen(
    viewModel: DrishyaViewModel,
    strings: DrishyaStrings,
    onBack: () -> Unit
) {
    val exportState by viewModel.exportState.collectAsState()
    val project by viewModel.activeProject.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var highQuality1080p by remember { mutableStateOf(false) }
    var checkTitle by remember { mutableStateOf(true) }
    var checkThumb by remember { mutableStateOf(false) }
    var checkTags by remember { mutableStateOf(false) }
    var checkTime by remember { mutableStateOf(false) }

    // Keep screen awake during active video rendering (Android Wake Lock equivalent)
    DisposableEffect(exportState) {
        val activity = context as? Activity
        if (exportState is ExportUiState.Exporting) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val proj = project ?: return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        DrishyaTopBar(title = strings.editorExport, onBack = {
            viewModel.resetExportState()
            onBack()
        })

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (val s = exportState) {
                is ExportUiState.Idle -> {
                    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(proj.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "${proj.orientation.label} (${proj.orientation.ratioText}) · ${proj.scenes.size} scenes · ${proj.template.titleEn}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            HorizontalDivider()

                            Text("Video Quality (MP4 H.264 + Mixed Audio)", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                FilterChip(
                                    selected = !highQuality1080p,
                                    onClick = { highQuality1080p = false },
                                    label = { Text("720p Fast") },
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = highQuality1080p,
                                    onClick = { highQuality1080p = true },
                                    label = { Text("1080p Full HD") },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Text(
                                "Screen stays awake automatically while rendering. Includes narration, auto-ducked music, SFX, and SRT subtitles.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    DrishyaGradientButton(
                        text = "Render & Export MP4 Video",
                        icon = Icons.Rounded.MovieCreation,
                        onClick = { viewModel.startVideoExport(highQuality1080p) },
                        testTagName = "export_start_mp4_btn"
                    )

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val srt = viewModel.exportEngine.exportSrtFile(proj)
                                val intent = viewModel.buildShareIntent(srt, "text/plain")
                                context.startActivity(Intent.createChooser(intent, "Share SRT Subtitles"))
                            }
                        },
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(Icons.Rounded.Subtitles, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Quick Export SRT Subtitles")
                    }
                }

                is ExportUiState.Exporting -> {
                    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                progress = { s.progress.coerceIn(0.02f, 1f) },
                                modifier = Modifier.size(84.dp),
                                color = CrimsonPrimary,
                                strokeWidth = 7.dp
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                "${(s.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = CrimsonPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(s.status, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(18.dp))
                            OutlinedButton(onClick = { viewModel.cancelExport() }) {
                                Text(strings.cancelBtn)
                            }
                        }
                    }
                }

                is ExportUiState.Success -> {
                    val res = s.result
                    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(AccentGreen.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = AccentGreen, modifier = Modifier.size(38.dp))
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(strings.exportSuccessTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${res.videoFile.name} (${res.videoFile.length() / 1024} KB)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(18.dp))

                            DrishyaGradientButton(
                                text = "Share / Save MP4 Video",
                                icon = Icons.Rounded.Share,
                                onClick = {
                                    val share = viewModel.buildShareIntent(res.videoFile, "video/mp4")
                                    context.startActivity(Intent.createChooser(share, "Share Drishya Video"))
                                },
                                testTagName = "export_share_mp4_btn"
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                if (res.audioFile != null) {
                                    OutlinedButton(
                                        onClick = {
                                            val intent = viewModel.buildShareIntent(res.audioFile, "audio/wav")
                                            context.startActivity(Intent.createChooser(intent, "Share Mixed Audio"))
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.AudioFile, null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Audio")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val intent = viewModel.buildShareIntent(res.srtFile, "text/plain")
                                        context.startActivity(Intent.createChooser(intent, "Share SRT"))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Subtitles, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("SRT")
                                }
                            }
                        }
                    }

                    // Attribution & Credits for CC BY / Stock Visuals
                    val attributionText = remember(proj) { VisualMediaEngine.buildAttributionText(proj) }
                    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Attribution, contentDescription = null, tint = CrimsonPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Attribution & Credits",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                if (attributionText.isNotBlank()) {
                                    TextButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(attributionText))
                                            viewModel.showToast("Attribution copied")
                                        },
                                        modifier = Modifier.testTag("export_copy_attribution_btn")
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy attribution", modifier = Modifier.size(16.dp), tint = CrimsonPrimary)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Copy", color = CrimsonPrimary)
                                    }
                                }
                            }
                            Text(
                                text = "Paste into your video description to credit CC BY & free stock authors.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = attributionText.ifBlank { "No external stock attribution required for this video." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    // Upload to YouTube Checklist
                    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(strings.uploadChecklistTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            ChecklistRow("Catchy YouTube title selected", checkTitle) { checkTitle = it }
                            ChecklistRow("16:9 Thumbnail PNG exported", checkThumb) { checkThumb = it }
                            ChecklistRow("SEO Description, Tags & Hashtags copied", checkTags) { checkTags = it }
                            ChecklistRow("Scheduled at suggested peak posting time", checkTime) { checkTime = it }
                        }
                    }
                }

                is ExportUiState.Error -> {
                    Surface(shape = RoundedCornerShape(24.dp), color = CrimsonSoftBg) {
                        Column(modifier = Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Export Error", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = CrimsonDeep)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(s.message, textAlign = TextAlign.Center, color = InkBlack)
                            Spacer(modifier = Modifier.height(14.dp))
                            DrishyaGradientButton(
                                text = strings.retryBtn,
                                onClick = { viewModel.startVideoExport(highQuality1080p) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggle(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onToggle,
            colors = CheckboxDefaults.colors(checkedColor = CrimsonPrimary)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
