package com.example.drishya.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.model.*
import com.example.drishya.ui.components.formatDurationSeconds
import com.example.drishya.viewmodel.DrishyaViewModel
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoEditorScreen(
    viewModel: DrishyaViewModel,
    strings: DrishyaStrings,
    onBack: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenYouTubeAndThumbnail: () -> Unit
) {
    val project by viewModel.activeProject.collectAsState()
    val isBusy by viewModel.isBusyAction.collectAsState()
    val scope = rememberCoroutineScope()

    val proj = project
    if (proj == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(EditorBgDark),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = CrimsonPrimary)
        }
        return
    }

    var selectedSceneIndex by remember(proj.id) { mutableIntStateOf(0) }
    val safeSceneIndex = selectedSceneIndex.coerceIn(0, (proj.scenes.size - 1).coerceAtLeast(0))
    val activeScene = proj.scenes.getOrNull(safeSceneIndex)

    var isPlaying by remember { mutableStateOf(false) }
    var currentTimeMs by remember(proj.id) { mutableLongStateOf(0L) }
    var isFullscreen by remember { mutableStateOf(false) }
    var visualTab by remember { mutableIntStateOf(0) } // 0=Stock, 1=AI, 2=Upload
    var activeToolSheet by remember { mutableStateOf<String?>(null) } // captions, music, effects, transition
    var showRenameDialog by remember { mutableStateOf(false) }
    var stockSearchQuery by remember { mutableStateOf("") }

    val totalDurationMs = proj.totalDurationMs.coerceAtLeast(1000L)

    // Photo Picker (Zero-permission Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null && activeScene != null) {
            viewModel.assignUploadedVisualToScene(activeScene.id, uri)
        }
    }

    val musicFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.updateActiveProject { it.copy(customMusicUri = uri.toString(), freeMusicEnabled = true) }
            viewModel.showToast("Custom background music attached")
        }
    }

    // Real-time preview playback engine
    LaunchedEffect(isPlaying, proj.id, proj.scenes) {
        if (isPlaying) {
            var lastPlayedSceneId: String? = null
            if (proj.workflowType == WorkflowType.AUDIO_TO_VIDEO && !proj.replaceOriginalWithAiVoice && !proj.originalAudioPath.isNullOrBlank()) {
                viewModel.audioEngine.playAudioFile(proj.originalAudioPath)
            }
            while (isPlaying) {
                delay(40)
                currentTimeMs += 40
                if (currentTimeMs >= totalDurationMs) {
                    currentTimeMs = 0L
                    isPlaying = false
                    viewModel.audioEngine.stopPlayback()
                    break
                }
                // Sync active scene & audio
                var acc = 0L
                for (i in proj.scenes.indices) {
                    val dur = proj.scenes[i].durationMs.coerceAtLeast(1000L)
                    if (currentTimeMs < acc + dur || i == proj.scenes.lastIndex) {
                        selectedSceneIndex = i
                        val sc = proj.scenes[i]
                        if (sc.id != lastPlayedSceneId) {
                            lastPlayedSceneId = sc.id
                            if ((proj.workflowType != WorkflowType.AUDIO_TO_VIDEO || proj.replaceOriginalWithAiVoice) &&
                                !sc.audioLocalPath.isNullOrBlank()
                            ) {
                                viewModel.audioEngine.playAudioFile(sc.audioLocalPath)
                            }
                        }
                        break
                    }
                    acc += dur
                }
            }
        } else {
            viewModel.audioEngine.stopPlayback()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.audioEngine.stopPlayback() }
    }

    // Compute local scene progress for word-by-word captions & Ken Burns
    val sceneLocalProgress = remember(currentTimeMs, activeScene) {
        if (activeScene == null) 0f
        else {
            val local = (currentTimeMs - activeScene.startMs).coerceIn(0L, activeScene.durationMs)
            (local.toFloat() / activeScene.durationMs.coerceAtLeast(1000L)).coerceIn(0f, 1f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorBgDark)
            .statusBarsPadding()
    ) {
        // Dark Studio Top Bar matching reference
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                isPlaying = false
                onBack()
            }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = PureWhite)
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showRenameDialog = true }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = proj.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.Rounded.Edit, "Rename", tint = Color(0xFF9CA3AF), modifier = Modifier.size(16.dp))
            }
            // Signature Violet -> Crimson Export Pill Button
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(EditorActionGradient)
                    .clickable {
                        isPlaying = false
                        onOpenExport()
                    }
                    .padding(horizontal = 16.dp, vertical = 9.dp)
                    .testTag("editor_export_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.IosShare, null, tint = PureWhite, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.editorExport, color = PureWhite, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Live Video Preview Canvas (9:16 or 16:9) with blurred ambient background
        val previewHeight = if (isFullscreen) 560.dp else 248.dp
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            val visualModel: Any? = activeScene?.visualLocalPath ?: activeScene?.visualUrl

            // Blurred ambient side fill
            if (visualModel != null) {
                AsyncImage(
                    model = visualModel,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(26.dp),
                    alpha = 0.45f,
                    contentScale = ContentScale.Crop
                )
            }

            // Aspect-ratio video viewport fitted strictly within container bounds (no overflow or offset)
            val aspectRatio = if (proj.orientation == VideoOrientation.PORTRAIT_9_16) 9f / 16f else 16f / 9f
            val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else aspectRatio
            val fittedWidth = if (containerRatio > aspectRatio) maxHeight * aspectRatio else maxWidth
            val fittedHeight = if (containerRatio > aspectRatio) maxHeight else maxWidth / aspectRatio
            val kenBurnsScale by animateFloatAsState(
                targetValue = if (activeScene?.kenBurnsEnabled == true) 1.0f + 0.08f * sceneLocalProgress else 1.0f,
                label = "kenBurns"
            )

            Box(
                modifier = Modifier
                    .size(width = fittedWidth, height = fittedHeight)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                parseHexCompose(activeScene?.gradientHex1, Color(0xFF1E1B4B)),
                                parseHexCompose(activeScene?.gradientHex2, CrimsonDeep)
                            )
                        )
                    )
                    .clickable { isPlaying = !isPlaying }
            ) {
                if (visualModel != null) {
                    AsyncImage(
                        model = visualModel,
                        contentDescription = "Scene preview",
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(scaleX = kenBurnsScale, scaleY = kenBurnsScale),
                        contentScale = ContentScale.Crop
                    )
                }

                // Bottom dark gradient scrim for captions
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.5f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))
                        )
                )

                // Documentary Film Grain Indicator / Subtle Overlay
                if (proj.filmGrainEnabled || proj.template.enableFilmGrain) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        for (i in 0..45) {
                            val x = ((i * 73 + (currentTimeMs / 30).toInt() * 19) % 100) / 100f * size.width
                            val y = ((i * 41 + (currentTimeMs / 30).toInt() * 31) % 100) / 100f * size.height
                            drawCircle(Color.White.copy(alpha = 0.14f), radius = 1.5f, center = androidx.compose.ui.geometry.Offset(x, y))
                        }
                    }
                }

                // Top Fact / Text Overlay Pill
                if (!activeScene?.textOverlay.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CrimsonPrimary)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(activeScene!!.textOverlay, color = PureWhite, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }

                // Watermark
                if (proj.watermarkEnabled) {
                    Text(
                        text = "DRISHYA",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    )
                }

                // Live Word-by-Word Highlighted Captions
                if (activeScene != null && activeScene.narrationText.isNotBlank()) {
                    LiveCaptionOverlay(
                        text = activeScene.narrationText,
                        progress = sceneLocalProgress,
                        project = proj,
                        modifier = Modifier
                            .align(
                                when {
                                    proj.captionPositionY < 0.35f -> Alignment.TopCenter
                                    proj.captionPositionY < 0.62f -> Alignment.Center
                                    else -> Alignment.BottomCenter
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 14.dp)
                    )
                }
            }

            if (isBusy) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = CrimsonPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Processing...", color = PureWhite, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Playback Controls Bar (Play/Pause, Timecode, Gradient Slider, Fullscreen)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { isPlaying = !isPlaying },
                modifier = Modifier.testTag("editor_play_pause_btn")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or pause",
                    tint = PureWhite,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "${formatDurationSeconds((currentTimeMs / 1000).toInt())} / ${formatDurationSeconds((totalDurationMs / 1000).toInt())}",
                style = MaterialTheme.typography.labelMedium,
                color = PureWhite
            )
            Spacer(modifier = Modifier.width(8.dp))
            Slider(
                value = (currentTimeMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f),
                onValueChange = { frac ->
                    currentTimeMs = (frac * totalDurationMs).toLong()
                    var acc = 0L
                    for (i in proj.scenes.indices) {
                        val dur = proj.scenes[i].durationMs.coerceAtLeast(1000L)
                        if (currentTimeMs < acc + dur || i == proj.scenes.lastIndex) {
                            selectedSceneIndex = i
                            break
                        }
                        acc += dur
                    }
                },
                colors = SliderDefaults.colors(
                    thumbColor = PureWhite,
                    activeTrackColor = EditorViolet,
                    inactiveTrackColor = EditorBorderDark
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { isFullscreen = !isFullscreen }) {
                Icon(
                    imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDescription = "Fullscreen",
                    tint = PureWhite
                )
            }
        }

        if (!isFullscreen) {
            // Horizontal Scene Timeline Container matching reference
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(18.dp),
                color = EditorSurfaceDark
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        itemsIndexed(proj.scenes, key = { _, item -> item.id }) { idx, scene ->
                            val isSelected = idx == safeSceneIndex
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                // Playhead yellow triangle marker above active scene
                                Box(modifier = Modifier.height(7.dp), contentAlignment = Alignment.Center) {
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(CaptionYellow)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(width = 66.dp, height = 74.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    parseHexCompose(scene.gradientHex1, EditorCardDark),
                                                    parseHexCompose(scene.gradientHex2, CrimsonDeep)
                                                )
                                            )
                                        )
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) CaptionYellow else EditorBorderDark,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            selectedSceneIndex = idx
                                            currentTimeMs = scene.startMs
                                        }
                                        .testTag("timeline_scene_$idx")
                                ) {
                                    val thumbModel = scene.visualLocalPath ?: scene.visualUrl
                                    if (thumbModel != null) {
                                        AsyncImage(
                                            model = thumbModel,
                                            contentDescription = "Scene ${idx + 1}",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    // Scene number circle badge
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(4.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) CaptionYellow else Color.Black.copy(alpha = 0.7f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) InkBlack else PureWhite
                                        )
                                    }
                                    // Duration pill
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.72f))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = formatDurationSeconds((scene.durationMs / 1000).toInt()),
                                            fontSize = 10.sp,
                                            color = PureWhite
                                        )
                                    }
                                }
                            }
                        }
                        // Add Scene '+' tile
                        item {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(width = 56.dp, height = 74.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EditorCardDark)
                                    .border(1.dp, EditorBorderDark, RoundedCornerShape(12.dp))
                                    .clickable { viewModel.addSceneAfter(safeSceneIndex) }
                                    .testTag("timeline_add_scene"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, "Add scene", tint = PureWhite)
                            }
                        }
                    }

                    // Scene Reorder / Duplicate / Delete quick row
                    if (activeScene != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                SmallDarkIconBtn(Icons.Rounded.ChevronLeft, "Move left", enabled = safeSceneIndex > 0) {
                                    viewModel.moveScene(safeSceneIndex, safeSceneIndex - 1)
                                    selectedSceneIndex = (safeSceneIndex - 1).coerceAtLeast(0)
                                }
                                SmallDarkIconBtn(Icons.Rounded.ChevronRight, "Move right", enabled = safeSceneIndex < proj.scenes.lastIndex) {
                                    viewModel.moveScene(safeSceneIndex, safeSceneIndex + 1)
                                    selectedSceneIndex = (safeSceneIndex + 1).coerceAtMost(proj.scenes.lastIndex)
                                }
                            }
                            Text(
                                text = "Scene ${safeSceneIndex + 1} of ${proj.scenes.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9CA3AF)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                SmallDarkIconBtn(Icons.Rounded.ContentCopy, "Duplicate scene") {
                                    viewModel.duplicateScene(activeScene.id)
                                }
                                SmallDarkIconBtn(Icons.Rounded.DeleteOutline, "Delete scene") {
                                    viewModel.deleteScene(activeScene.id)
                                    selectedSceneIndex = (safeSceneIndex - 1).coerceAtLeast(0)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Dark Bottom Inspector Sheet matching reference
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                color = EditorSurfaceDark
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    // Sheet handle pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(EditorBorderDark)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Narration Text + Regenerate voice gradient button
                    if (activeScene != null) {
                        Text(
                            text = strings.narrationText,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFD1D5DB)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = activeScene.narrationText,
                                onValueChange = { updated ->
                                    viewModel.updateScene(activeScene.id) { it.copy(narrationText = updated) }
                                },
                                maxLines = 3,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = PureWhite),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = EditorViolet,
                                    unfocusedBorderColor = EditorBorderDark,
                                    focusedContainerColor = EditorCardDark,
                                    unfocusedContainerColor = EditorCardDark
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("editor_narration_input")
                            )

                            Box(
                                modifier = Modifier
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(EditorActionGradient)
                                    .clickable { viewModel.regenerateVoiceForScene(activeScene.id) }
                                    .padding(horizontal = 12.dp)
                                    .testTag("editor_regenerate_voice_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AutoFixHigh, null, tint = PureWhite, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.regenerateVoice,
                                        color = PureWhite,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Visual Swap Section: Stock | AI | Upload tabs matching reference
                        Text(
                            text = strings.visualSwap,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFD1D5DB)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VisualSwapTabButton(strings.tabStock, Icons.Rounded.Layers, visualTab == 0, Modifier.weight(1f)) { visualTab = 0 }
                            VisualSwapTabButton(strings.tabAi, Icons.Rounded.AutoAwesome, visualTab == 1, Modifier.weight(1f)) { visualTab = 1 }
                            VisualSwapTabButton(strings.tabUpload, Icons.Rounded.CloudUpload, visualTab == 2, Modifier.weight(1f)) {
                                visualTab = 2
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Stock search bar when Stock tab active
                        if (visualTab == 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = stockSearchQuery,
                                    onValueChange = { stockSearchQuery = it },
                                    placeholder = { Text("Search free stock (Openverse, Wikimedia, NASA...)", color = Color(0xFF9CA3AF), style = MaterialTheme.typography.bodySmall) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = PureWhite),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = EditorViolet,
                                        unfocusedBorderColor = EditorBorderDark
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = { viewModel.searchStockForScene(activeScene.id, stockSearchQuery.ifBlank { activeScene.visualKeywords.joinToString(" ") }) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Search, "Search stock")
                                }
                            }
                        }

                        // Horizontal Visual Candidates Grid + Regenerate AI tile
                        val filteredCandidates = when (visualTab) {
                            0 -> activeScene.candidates.filter { it.source == VisualAssetSource.STOCK }.ifEmpty { activeScene.candidates }
                            1 -> activeScene.candidates.filter { it.source == VisualAssetSource.AI }.ifEmpty { activeScene.candidates }
                            else -> activeScene.candidates.filter { it.source == VisualAssetSource.UPLOAD }.ifEmpty { activeScene.candidates }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (visualTab == 1) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 88.dp, height = 70.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(EditorCardDark)
                                            .border(1.5.dp, EditorViolet, RoundedCornerShape(12.dp))
                                            .clickable { viewModel.regenerateAiImageForScene(activeScene.id) }
                                            .testTag("editor_regenerate_ai_image"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Rounded.Refresh, null, tint = EditorViolet, modifier = Modifier.size(22.dp))
                                            Text("New AI", color = PureWhite, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                            items(filteredCandidates) { cand ->
                                val isChosen = (cand.url == activeScene.visualUrl && cand.url.isNotBlank()) ||
                                    (cand.localPath != null && cand.localPath == activeScene.visualLocalPath)
                                val badgeLabel = cand.label.ifBlank { cand.providerName.ifBlank { cand.source.key.uppercase() } }
                                Box(
                                    modifier = Modifier
                                        .size(width = 92.dp, height = 70.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (isChosen) 2.5.dp else 1.dp,
                                            color = if (isChosen) EditorViolet else EditorBorderDark,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            viewModel.updateScene(activeScene.id) {
                                                it.copy(
                                                    visualUrl = cand.url.ifBlank { null },
                                                    visualLocalPath = cand.localPath,
                                                    visualSource = cand.source,
                                                    visualProvider = cand.providerName,
                                                    visualAuthor = cand.author,
                                                    visualLicense = cand.license
                                                )
                                            }
                                        }
                                ) {
                                    AsyncImage(
                                        model = cand.localPath ?: cand.url,
                                        contentDescription = badgeLabel,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    // Small source label pill
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.74f))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = badgeLabel,
                                            color = PureWhite,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isChosen) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(EditorViolet),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Check, null, tint = PureWhite, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Action Chips Row: Captions | Music | Effects | Transition
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { EditorToolChip(Icons.Rounded.ClosedCaption, strings.captionsChip) { activeToolSheet = "captions" } }
                        item { EditorToolChip(Icons.Rounded.MusicNote, strings.musicChip) { activeToolSheet = "music" } }
                        item { EditorToolChip(Icons.Rounded.AutoAwesome, strings.effectsChip) { activeToolSheet = "effects" } }
                        item { EditorToolChip(Icons.Rounded.CompareArrows, strings.transitionChip) { activeToolSheet = "transition" } }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Bottom Row: Title · Description · Tags · Thumbnail >
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = EditorCardDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, EditorBorderDark, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenYouTubeAndThumbnail)
                            .testTag("editor_youtube_thumbnail_row")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Article, null, tint = PureWhite, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.youtubeRowLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = PureWhite,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color(0xFF9CA3AF))
                        }
                    }
                }
            }
        }
    }

    // Rename Project Dialog
    if (showRenameDialog) {
        var newTitle by remember(proj.title) { mutableStateOf(proj.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateActiveProject { it.copy(title = newTitle.trim().ifBlank { it.title }) }
                    showRenameDialog = false
                }) { Text("Save", color = CrimsonPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Tool Customization Bottom Sheets (Captions, Music, Effects, Transition)
    if (activeToolSheet != null && activeScene != null) {
        ModalBottomSheet(
            onDismissRequest = { activeToolSheet = null },
            containerColor = EditorSurfaceDark,
            contentColor = PureWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (activeToolSheet) {
                    "captions" -> {
                        Text("Caption Styles & Controls", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CaptionStyle.entries) { st ->
                                FilterChip(
                                    selected = proj.captionStyle == st,
                                    onClick = { viewModel.updateActiveProject { it.copy(captionStyle = st) } },
                                    label = { Text(st.label) }
                                )
                            }
                        }
                        Text("Font", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("Poppins", "Inter", "Mukta", "Hind", "Noto")) { fn ->
                                FilterChip(
                                    selected = proj.captionFont.equals(fn, true),
                                    onClick = { viewModel.updateActiveProject { it.copy(captionFont = fn) } },
                                    label = { Text(fn) }
                                )
                            }
                        }
                        Text("Highlight Color", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("#FFD60A", "#E0284F", "#22C55E", "#38BDF8", "#F97316", "#FFFFFF").forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(parseHexCompose(hex, CaptionYellow))
                                        .border(if (proj.captionHighlightHex == hex) 3.dp else 1.dp, PureWhite, CircleShape)
                                        .clickable { viewModel.updateActiveProject { it.copy(captionHighlightHex = hex) } }
                                )
                            }
                        }
                        Text("Size: ${proj.captionSizeSp.toInt()} sp", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = proj.captionSizeSp,
                            onValueChange = { v -> viewModel.updateActiveProject { it.copy(captionSizeSp = v) } },
                            valueRange = 14f..32f,
                            colors = SliderDefaults.colors(thumbColor = CrimsonPrimary, activeTrackColor = CrimsonPrimary)
                        )
                        Text("Vertical Position", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Top" to 0.22f, "Center" to 0.50f, "Bottom" to 0.78f).forEach { (lbl, pos) ->
                                FilterChip(
                                    selected = kotlin.math.abs(proj.captionPositionY - pos) < 0.12f,
                                    onClick = { viewModel.updateActiveProject { it.copy(captionPositionY = pos) } },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }
                    "music" -> {
                        Text("Royalty-Free Music & SFX", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-duck music under voice")
                            Switch(
                                checked = proj.autoDucking,
                                onCheckedChange = { v -> viewModel.updateActiveProject { it.copy(autoDucking = v) } }
                            )
                        }
                        Text("Music Volume: ${(proj.musicVolume * 100).toInt()}%")
                        Slider(
                            value = proj.musicVolume,
                            onValueChange = { v -> viewModel.updateActiveProject { it.copy(musicVolume = v) } },
                            valueRange = 0f..0.8f
                        )
                        OutlinedButton(
                            onClick = { musicFilePicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.UploadFile, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload my own music track")
                        }
                        BundledMusicLibrary.tracks.forEach { track ->
                            val selected = proj.musicTrackId == track.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) EditorCardDark else Color.Transparent)
                                    .clickable {
                                        viewModel.updateActiveProject {
                                            it.copy(musicTrackId = track.id, freeMusicEnabled = track.id != "none")
                                        }
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, fontWeight = FontWeight.Bold, color = PureWhite)
                                    Text("${track.mood} · ${track.license}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF9CA3AF))
                                }
                                if (track.id != "none") {
                                    IconButton(onClick = {
                                        scope.launch {
                                            viewModel.audioEngine.getOrSynthesizeMusicTrack(track.id)?.let { f ->
                                                viewModel.audioEngine.playAudioFile(f.absolutePath)
                                            }
                                        }
                                    }) {
                                        Icon(Icons.Rounded.PlayArrow, "Preview track", tint = CrimsonPrimary)
                                    }
                                }
                                if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = AccentGreen)
                            }
                        }
                        Text("Scene Transition SFX", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SfxType.entries) { sfx ->
                                FilterChip(
                                    selected = activeScene.sfxType == sfx,
                                    onClick = {
                                        viewModel.updateScene(activeScene.id) { it.copy(sfxType = sfx) }
                                        scope.launch {
                                            viewModel.audioEngine.getOrSynthesizeSfx(sfx)?.let { f ->
                                                viewModel.audioEngine.playAudioFile(f.absolutePath)
                                            }
                                        }
                                    },
                                    label = { Text(sfx.label) }
                                )
                            }
                        }
                    }
                    "effects" -> {
                        Text("Visual Effects & Overlays", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        EditorSwitchRow("Ken Burns smooth motion", activeScene.kenBurnsEnabled) { v ->
                            viewModel.updateScene(activeScene.id) { it.copy(kenBurnsEnabled = v) }
                        }
                        EditorSwitchRow("Documentary Film Grain", proj.filmGrainEnabled) { v ->
                            viewModel.updateActiveProject { it.copy(filmGrainEnabled = v) }
                        }
                        EditorSwitchRow("Brand Logo Watermark", proj.watermarkEnabled) { v ->
                            viewModel.updateActiveProject { it.copy(watermarkEnabled = v) }
                        }
                        OutlinedTextField(
                            value = activeScene.textOverlay,
                            onValueChange = { txt -> viewModel.updateScene(activeScene.id) { it.copy(textOverlay = txt) } },
                            label = { Text("Scene Text / Lower-Third Overlay") },
                            placeholder = { Text("e.g. Did you know? / Fact #1") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Gradient Scene Backdrop (clears photo for clean color scene)", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("#0F172A" to "#E0284F", "#1E1B4B" to "#8B5CF6", "#064E3B" to "#10B981", "#451A03" to "#F59E0B").forEach { (c1, c2) ->
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Brush.linearGradient(listOf(parseHexCompose(c1, EditorBgDark), parseHexCompose(c2, CrimsonPrimary))))
                                        .clickable {
                                            viewModel.updateScene(activeScene.id) {
                                                it.copy(visualUrl = null, visualLocalPath = null, visualSource = VisualAssetSource.GRADIENT, gradientHex1 = c1, gradientHex2 = c2)
                                            }
                                        }
                                )
                            }
                        }
                    }
                    "transition" -> {
                        Text("Scene Transition & Repurpose", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TransitionType.entries) { tr ->
                                FilterChip(
                                    selected = activeScene.transition == tr,
                                    onClick = { viewModel.updateScene(activeScene.id) { it.copy(transition = tr) } },
                                    label = { Text(tr.label) }
                                )
                            }
                        }
                        HorizontalDivider(color = EditorBorderDark)
                        Text(strings.longToShortsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Auto-cut 2–3 viral 9:16 Shorts from this project with Hormozi bold captions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF9CA3AF)
                        )
                        Button(
                            onClick = {
                                activeToolSheet = null
                                viewModel.createShortsFromLongProject(proj) {}
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.ContentCut, null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Auto-Cut 3 Shorts (9:16)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCaptionOverlay(
    text: String,
    progress: Float,
    project: DrishyaProject,
    modifier: Modifier = Modifier
) {
    val words = remember(text) { text.trim().split(Regex("\\s+")).filter { it.isNotBlank() } }
    if (words.isEmpty()) return
    val activeIdx = (progress * words.size).toInt().coerceIn(0, words.lastIndex)
    val start = (activeIdx / 6) * 6
    val visibleWords = words.subList(start, minOf(words.size, start + 6))
    val localActive = activeIdx - start

    val normalColor = parseHexCompose(project.captionColorHex, PureWhite)
    val highlightColor = parseHexCompose(project.captionHighlightHex, CaptionYellow)
    val fontFamily = fontFamilyForName(project.captionFont)

    val annotated = buildAnnotatedString {
        visibleWords.forEachIndexed { idx, word ->
            val isWordActive = idx == localActive && project.highlightSpokenWords
            withStyle(
                SpanStyle(
                    color = if (isWordActive) {
                        if (project.captionStyle == CaptionStyle.NEON) Color(0xFF22D3EE) else highlightColor
                    } else normalColor,
                    background = if (isWordActive && project.captionStyle == CaptionStyle.KARAOKE) CrimsonPrimary else Color.Transparent,
                    fontWeight = if (project.captionStyle == CaptionStyle.MINIMAL) FontWeight.Medium else FontWeight.ExtraBold,
                    fontSize = (if (isWordActive && project.captionStyle == CaptionStyle.HORMOZI_BOLD) project.captionSizeSp * 0.9f else project.captionSizeSp * 0.78f).sp
                )
            ) {
                append(word)
            }
            if (idx < visibleWords.lastIndex) append(" ")
        }
    }

    val boxBg = when (project.captionStyle) {
        CaptionStyle.BOXED -> Color.Black.copy(alpha = 0.78f)
        CaptionStyle.NEON -> Color(0xFF0F172A).copy(alpha = 0.65f)
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(boxBg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = annotated,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center,
            lineHeight = (project.captionSizeSp * 1.05f).sp
        )
    }
}

@Composable
private fun VisualSwapTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) EditorActionGradient else Brush.horizontalGradient(listOf(EditorCardDark, EditorCardDark)))
            .border(1.dp, if (selected) Color.Transparent else EditorBorderDark, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = PureWhite, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, color = PureWhite, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun EditorToolChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = EditorCardDark,
        modifier = Modifier
            .border(1.dp, EditorBorderDark, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = PureWhite, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, color = PureWhite, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SmallDarkIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(EditorCardDark)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, desc, tint = if (enabled) PureWhite else Color(0xFF4B5563), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun EditorSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = PureWhite)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = CrimsonPrimary)
        )
    }
}

fun parseHexCompose(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}
