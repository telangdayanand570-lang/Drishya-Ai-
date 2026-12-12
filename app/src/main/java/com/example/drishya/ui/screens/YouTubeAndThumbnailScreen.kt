package com.example.drishya.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.drishya.engine.VisualMediaEngine
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.model.ThumbnailStyle
import com.example.drishya.ui.components.DrishyaGradientButton
import com.example.drishya.ui.components.DrishyaTopBar
import com.example.drishya.viewmodel.DrishyaViewModel
import com.example.ui.theme.*
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YouTubeAndThumbnailScreen(
    viewModel: DrishyaViewModel,
    strings: DrishyaStrings,
    initialTab: Int = 0, // 0 = YouTube Tools, 1 = Thumbnail Generator
    onBack: () -> Unit
) {
    val project by viewModel.activeProject.collectAsState()
    val isBusy by viewModel.isBusyAction.collectAsState()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var activeTab by remember { mutableIntStateOf(initialTab) }
    var savedThumbnailFile by remember { mutableStateOf<File?>(null) }

    val proj = project ?: return

    val uploadBgPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.updateActiveProject { p ->
                p.copy(thumbnailConfig = p.thumbnailConfig.copy(backgroundLocalPath = uri.toString(), backgroundUrl = null))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        DrishyaTopBar(
            title = if (activeTab == 0) strings.youtubeToolsTitle else strings.thumbnailStudioTitle,
            onBack = onBack
        )

        // Pill Switcher: YouTube Tools | Thumbnail Studio
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (activeTab == 0) InkBlack else Color.Transparent)
                        .clickable { activeTab = 0 }
                        .padding(vertical = 11.dp)
                        .testTag("tab_youtube_tools"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        strings.youtubeToolsTitle,
                        color = if (activeTab == 0) PureWhite else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (activeTab == 1) InkBlack else Color.Transparent)
                        .clickable { activeTab = 1 }
                        .padding(vertical = 11.dp)
                        .testTag("tab_thumbnail_studio"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        strings.thumbnailStudioTitle,
                        color = if (activeTab == 1) PureWhite else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (activeTab == 0) {
            // YOUTUBE TOOLS TAB
            val yt = proj.youtubeMetadata
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DrishyaGradientButton(
                    text = if (isBusy) "Generating..." else "Generate Titles, Tags & Tips with Gemini",
                    icon = Icons.Rounded.AutoAwesome,
                    enabled = !isBusy,
                    onClick = { viewModel.generateYouTubeMetadata() },
                    testTagName = "youtube_generate_btn"
                )

                // 5 Title Options
                Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("5 Auto Title Options", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (yt.titleOptions.isEmpty()) {
                            Text("Tap Generate above to get 5 high-CTR titles tailored to your script.", style = MaterialTheme.typography.bodySmall, color = MutedText)
                        } else {
                            yt.titleOptions.forEachIndexed { idx, title ->
                                val selected = yt.selectedTitle == title
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) CrimsonSoftBg else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.updateActiveProject {
                                                it.copy(
                                                    title = title.take(60),
                                                    youtubeMetadata = it.youtubeMetadata.copy(selectedTitle = title),
                                                    thumbnailConfig = it.thumbnailConfig.copy(headlineText = title.take(40).uppercase())
                                                )
                                            }
                                            clipboard.setText(AnnotatedString(title))
                                            viewModel.showToast("Title selected & copied")
                                        }
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${idx + 1}. $title", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                        Icon(Icons.Rounded.ContentCopy, "Copy", modifier = Modifier.size(16.dp), tint = CrimsonPrimary)
                                    }
                                }
                            }
                        }
                    }
                }

                // Description
                Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Description", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                clipboard.setText(AnnotatedString(yt.description))
                                viewModel.showToast("Description copied")
                            }) { Text("Copy", color = CrimsonPrimary) }
                        }
                        OutlinedTextField(
                            value = yt.description,
                            onValueChange = { d -> viewModel.updateActiveProject { it.copy(youtubeMetadata = it.youtubeMetadata.copy(description = d)) } },
                            minLines = 3,
                            maxLines = 7,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Attribution & Credits (for CC BY & free stock visuals)
                val attributionText = remember(proj) { VisualMediaEngine.buildAttributionText(proj) }
                Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Attribution, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Attribution", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (attributionText.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(attributionText))
                                        viewModel.showToast("Attribution copied")
                                    },
                                    modifier = Modifier.testTag("youtube_copy_attribution_btn")
                                ) {
                                    Text("Copy", color = CrimsonPrimary)
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = attributionText.ifBlank { "No external stock credits needed for the current scenes." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        if (attributionText.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val updated = if (yt.description.contains("Visual Credits:")) {
                                        yt.description
                                    } else {
                                        listOf(yt.description.trim(), attributionText)
                                            .filter { it.isNotBlank() }
                                            .joinToString("\n\n")
                                    }
                                    viewModel.updateActiveProject {
                                        it.copy(youtubeMetadata = it.youtubeMetadata.copy(description = updated))
                                    }
                                    viewModel.showToast("Added credits to description")
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("youtube_append_attribution_btn")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Attribution to Description")
                            }
                        }
                    }
                }

                // Tags & Hashtags
                Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Tags & Hashtags", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                val combined = (yt.tags + yt.hashtags).joinToString(", ")
                                clipboard.setText(AnnotatedString(combined))
                                viewModel.showToast("Tags copied")
                            }) { Text("Copy All", color = CrimsonPrimary) }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            yt.hashtags.forEach { tag ->
                                AssistChip(onClick = {}, label = { Text(tag, color = CrimsonPrimary) })
                            }
                            yt.tags.forEach { tag ->
                                AssistChip(onClick = {}, label = { Text(tag) })
                            }
                        }
                    }
                }

                // Scheduling Tips (Explicitly labeled as Suggestions)
                Surface(shape = RoundedCornerShape(22.dp), color = CrimsonSoftBg, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, null, tint = CrimsonPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scheduling Tips (Suggestions)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = CrimsonDeep)
                        }
                        Text(strings.schedulingTipsNote, style = MaterialTheme.typography.labelSmall, color = CrimsonDeep)
                        Text(
                            text = yt.schedulingTips.ifBlank {
                                "Suggested best posting windows (IST): Tue–Thu 6:30 PM – 8:30 PM & Sun 10:00 AM – 12:00 PM for regional Marathi/Hindi/English audiences."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkBlack
                        )
                    }
                }
            }
        } else {
            // THUMBNAIL STUDIO TAB (16:9 Canvas + 4 Options + PNG Export)
            val cfg = proj.thumbnailConfig
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Live 16:9 Thumbnail Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(listOf(CrimsonPrimary, EditorBgDark))
                        )
                        .then(
                            if (cfg.style == ThumbnailStyle.CARTOON)
                                Modifier.border(5.dp, parseHexCompose(cfg.accentColorHex, CaptionYellow), RoundedCornerShape(20.dp))
                            else Modifier
                        )
                ) {
                    val bgModel = cfg.backgroundLocalPath ?: cfg.backgroundUrl
                    if (bgModel != null) {
                        AsyncImage(
                            model = bgModel,
                            contentDescription = "Thumbnail background",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.15f),
                                        Color.Black.copy(alpha = 0.78f)
                                    )
                                )
                            )
                    )
                    if (cfg.badgeText.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(parseHexCompose(cfg.accentColorHex, CaptionYellow))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(cfg.badgeText, color = InkBlack, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Text(
                        text = cfg.headlineText.ifBlank { proj.title.uppercase() },
                        color = parseHexCompose(cfg.textColorHex, PureWhite),
                        fontFamily = fontFamilyForName(cfg.fontName),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = when (cfg.style) {
                            ThumbnailStyle.BOLD -> 26.sp
                            ThumbnailStyle.CARTOON -> 24.sp
                            else -> 20.sp
                        },
                        lineHeight = 30.sp,
                        textAlign = if (cfg.style == ThumbnailStyle.DOCUMENTARY) TextAlign.Start else TextAlign.Center,
                        modifier = Modifier
                            .align(if (cfg.style == ThumbnailStyle.DOCUMENTARY) Alignment.CenterStart else Alignment.BottomCenter)
                            .padding(16.dp)
                    )
                }

                // Style Chips: Bold | Documentary | Cartoon | Minimal
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ThumbnailStyle.entries) { st ->
                        FilterChip(
                            selected = cfg.style == st,
                            onClick = { viewModel.updateActiveProject { it.copy(thumbnailConfig = it.thumbnailConfig.copy(style = st)) } },
                            label = { Text(st.label) }
                        )
                    }
                }

                // Text Inputs
                OutlinedTextField(
                    value = cfg.headlineText,
                    onValueChange = { txt -> viewModel.updateActiveProject { it.copy(thumbnailConfig = it.thumbnailConfig.copy(headlineText = txt)) } },
                    label = { Text("Thumbnail Headline") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cfg.badgeText,
                    onValueChange = { txt -> viewModel.updateActiveProject { it.copy(thumbnailConfig = it.thumbnailConfig.copy(badgeText = txt)) } },
                    label = { Text("Optional Top Badge (e.g. NEW / TOP 10)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Color & Font Chips
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Accent:", style = MaterialTheme.typography.labelLarge)
                    listOf("#FFD60A", "#E0284F", "#22C55E", "#38BDF8", "#FFFFFF").forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(parseHexCompose(hex, CaptionYellow))
                                .border(if (cfg.accentColorHex == hex) 2.5.dp else 1.dp, InkBlack, CircleShape)
                                .clickable {
                                    viewModel.updateActiveProject { it.copy(thumbnailConfig = it.thumbnailConfig.copy(accentColorHex = hex)) }
                                }
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Poppins", "Mukta", "Hind", "Noto", "Inter")) { fn ->
                        FilterChip(
                            selected = cfg.fontName.equals(fn, true),
                            onClick = { viewModel.updateActiveProject { it.copy(thumbnailConfig = it.thumbnailConfig.copy(fontName = fn)) } },
                            label = { Text(fn) }
                        )
                    }
                }

                // Background Actions: Generate 4 options | Scene frame | Upload
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.generateFourThumbnailOptions() },
                        colors = ButtonDefaults.buttonColors(containerColor = InkBlack),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1.3f).testTag("thumb_generate_4_btn")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.generate4Options, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { uploadBgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Image, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Upload")
                    }
                }

                // 4 Generated AI Options + Scene Frames strip
                val bgChoices = cfg.generatedOptionUrls + proj.scenes.mapNotNull { it.visualLocalPath ?: it.visualUrl }.distinct()
                if (bgChoices.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(bgChoices) { src ->
                            Box(
                                modifier = Modifier
                                    .size(width = 128.dp, height = 72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        2.dp,
                                        if (src == cfg.backgroundUrl || src == cfg.backgroundLocalPath) CrimsonPrimary else Color.Transparent,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        viewModel.updateActiveProject { p ->
                                            val isUrl = src.startsWith("http")
                                            p.copy(
                                                thumbnailConfig = p.thumbnailConfig.copy(
                                                    backgroundUrl = if (isUrl) src else null,
                                                    backgroundLocalPath = if (!isUrl) src else null
                                                )
                                            )
                                        }
                                    }
                            ) {
                                AsyncImage(model = src, contentDescription = "Option", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                        }
                    }
                }

                // Save PNG & Share PNG CTA
                DrishyaGradientButton(
                    text = strings.downloadPng,
                    icon = Icons.Rounded.Download,
                    enabled = !isBusy,
                    onClick = {
                        viewModel.exportThumbnailPng { file ->
                            savedThumbnailFile = file
                        }
                    },
                    testTagName = "thumb_download_png_btn"
                )

                if (savedThumbnailFile != null) {
                    OutlinedButton(
                        onClick = {
                            val share = viewModel.buildShareIntent(savedThumbnailFile!!, "image/png")
                            context.startActivity(Intent.createChooser(share, "Share Thumbnail PNG"))
                        },
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Share, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share Saved Thumbnail PNG")
                    }
                }
            }
        }
    }
}
