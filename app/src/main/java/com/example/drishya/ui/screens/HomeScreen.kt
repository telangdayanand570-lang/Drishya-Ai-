package com.example.drishya.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.model.AppLanguage
import com.example.drishya.model.UserPreferences
import com.example.drishya.model.VideoTemplate
import com.example.drishya.ui.components.DrishyaAvatar
import com.example.ui.theme.*

@Composable
fun HomeScreen(
    prefs: UserPreferences,
    strings: DrishyaStrings,
    onOpenScriptToVideo: (String?) -> Unit,
    onOpenAudioToVideo: () -> Unit,
    onOpenTemplates: () -> Unit,
    onSelectTemplate: (VideoTemplate) -> Unit,
    onOpenDesign: (String) -> Unit,
    onOpenSeriesMode: () -> Unit,
    onOpenProfile: () -> Unit,
    onSwitchLanguage: (AppLanguage) -> Unit
) {
    var selectedModeTab by remember { mutableIntStateOf(0) } // 0=Video, 1=Voiceover, 2=Design
    var inputText by remember { mutableStateOf("") }
    var showLanguageMenu by remember { mutableStateOf(false) }
    var showTipsDialog by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(scrollState)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 110.dp)
    ) {
        // Top Header Row matching reference
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DrishyaAvatar(
                    name = prefs.userName.ifBlank { "Creator" },
                    avatarUri = prefs.avatarUri,
                    size = 46.dp,
                    onClick = onOpenProfile
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .clickable { showLanguageMenu = true }
                            .testTag("home_workspace_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${strings.personalBadge} · ${prefs.uiLanguage.nativeLabel}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Switch language",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showLanguageMenu,
                        onDismissRequest = { showLanguageMenu = false }
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text("${lang.nativeLabel} (${lang.englishName})") },
                                onClick = {
                                    onSwitchLanguage(lang)
                                    showLanguageMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Notification / API Status Bell
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .clickable { showTipsDialog = true }
                    .testTag("home_tips_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = "Studio tips",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(28.dp)
                )
                if (prefs.geminiApiKey.isBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 8.dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(CrimsonPrimary)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Greeting with crimson spark accents & brush underline matching reference
        Box(modifier = Modifier.fillMaxWidth()) {
            Column {
                Text(
                    text = strings.greetingPrefix,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(
                            text = prefs.userName.ifBlank { "Creator" },
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = CrimsonPrimary
                        )
                        // Signature hand-drawn crimson underline swoosh
                        Canvas(
                            modifier = Modifier
                                .width(118.dp)
                                .height(8.dp)
                        ) {
                            val path = Path().apply {
                                moveTo(0f, size.height * 0.8f)
                                quadraticTo(size.width * 0.45f, 0f, size.width, size.height * 0.45f)
                            }
                            drawPath(
                                path = path,
                                color = CrimsonPrimary,
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "👋", fontSize = 30.sp)
                }
            }

            // Decorative 3-line burst at top right matching reference
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(34.dp)
            ) {
                drawLine(
                    color = CrimsonBright,
                    start = Offset(size.width * 0.2f, size.height * 0.35f),
                    end = Offset(size.width * 0.35f, size.height * 0.05f),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = CrimsonBright,
                    start = Offset(size.width * 0.48f, size.height * 0.52f),
                    end = Offset(size.width * 0.82f, size.height * 0.25f),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = CrimsonBright,
                    start = Offset(size.width * 0.56f, size.height * 0.78f),
                    end = Offset(size.width * 0.94f, size.height * 0.70f),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // White rounded Input Card with Video / Voiceover / Design black pill tabs
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(10.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black.copy(alpha = 0.08f)),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModePillTab(
                        label = strings.tabVideo,
                        icon = Icons.Rounded.PlayArrow,
                        selected = selectedModeTab == 0,
                        onClick = { selectedModeTab = 0 },
                        tag = "home_tab_video"
                    )
                    ModePillTab(
                        label = strings.tabVoiceover,
                        icon = Icons.Rounded.Mic,
                        selected = selectedModeTab == 1,
                        onClick = { selectedModeTab = 1 },
                        tag = "home_tab_voiceover"
                    )
                    ModePillTab(
                        label = strings.tabDesign,
                        icon = Icons.Rounded.Palette,
                        selected = selectedModeTab == 2,
                        onClick = { selectedModeTab = 2 },
                        tag = "home_tab_design"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = strings.homeInputPlaceholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_prompt_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Small attach/mic icon opening Audio to video
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClick = onOpenAudioToVideo)
                            .testTag("home_mic_audio_shortcut"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = strings.audioToVideo,
                            tint = CrimsonPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    // Crimson circular Send CTA button
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(DrishyaPrimaryGradient)
                            .clickable {
                                when (selectedModeTab) {
                                    0 -> onOpenScriptToVideo(inputText)
                                    1 -> onOpenAudioToVideo()
                                    2 -> onOpenDesign(inputText)
                                }
                            }
                            .testTag("home_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Start",
                            tint = PureWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        // Section Header: Start from a workflow + See all
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.startFromWorkflow,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            TextButton(
                onClick = onOpenTemplates,
                modifier = Modifier.testTag("home_see_all_templates")
            ) {
                Text(
                    text = strings.seeAll,
                    color = CrimsonPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Big Gradient Card 1: Script to video (exact reference match)
        WorkflowHeroCard(
            title = strings.scriptToVideo,
            subtitle = strings.scriptToVideoSub,
            imageRes = R.drawable.img_workflow_script_1797089362742,
            gradient = DrishyaPrimaryGradient,
            onClick = { onOpenScriptToVideo(null) },
            testTagName = "workflow_card_script_to_video"
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Big Gradient Card 2: Audio to video (matching Script to video style)
        WorkflowHeroCard(
            title = strings.audioToVideo,
            subtitle = strings.audioToVideoSub,
            imageRes = R.drawable.img_workflow_audio_1797089364774,
            gradient = DrishyaAudioGradient,
            onClick = onOpenAudioToVideo,
            testTagName = "workflow_card_audio_to_video"
        )

        Spacer(modifier = Modifier.height(16.dp))

        // 3 White Rounded Template Cards: Documentary, Facts, Cartoon 2D
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TemplateMiniCard(
                title = VideoTemplate.DOCUMENTARY.localizedTitle(prefs.uiLanguage),
                imageRes = R.drawable.img_cat_documentary_1797089364625,
                modifier = Modifier.weight(1f),
                onClick = { onSelectTemplate(VideoTemplate.DOCUMENTARY) },
                tag = "home_template_documentary"
            )
            TemplateMiniCard(
                title = VideoTemplate.FACTS.localizedTitle(prefs.uiLanguage),
                imageRes = R.drawable.img_cat_facts_1797089364817,
                modifier = Modifier.weight(1f),
                onClick = { onSelectTemplate(VideoTemplate.FACTS) },
                tag = "home_template_facts"
            )
            TemplateMiniCard(
                title = VideoTemplate.CARTOON_2D.localizedTitle(prefs.uiLanguage),
                imageRes = R.drawable.img_cat_cartoon_1797089366817,
                modifier = Modifier.weight(1f),
                onClick = { onSelectTemplate(VideoTemplate.CARTOON_2D) },
                tag = "home_template_cartoon"
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Quick Series Mode Banner Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenSeriesMode)
                .testTag("home_series_mode_card"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(LavenderTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesomeMotion,
                        contentDescription = null,
                        tint = LavenderText
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.seriesModeTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Batch-create multi-episode topics in one queue",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showTipsDialog) {
        AlertDialog(
            onDismissRequest = { showTipsDialog = false },
            title = { Text(strings.appName) },
            text = {
                Text(
                    if (prefs.geminiApiKey.isBlank()) {
                        strings.missingGeminiKeyDesc
                    } else {
                        "Your Gemini API key is configured locally. All projects auto-save offline on your device."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showTipsDialog = false
                    if (prefs.geminiApiKey.isBlank()) onOpenProfile()
                }) {
                    Text(
                        if (prefs.geminiApiKey.isBlank()) strings.openProfileKeysBtn else "OK",
                        color = CrimsonPrimary
                    )
                }
            }
        )
    }
}

@Composable
private fun ModePillTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (selected) InkBlack else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WorkflowHeroCard(
    title: String,
    subtitle: String,
    imageRes: Int,
    gradient: Brush,
    onClick: () -> Unit,
    testTagName: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .shadow(12.dp, RoundedCornerShape(26.dp), ambientColor = CrimsonPrimary.copy(alpha = 0.35f))
            .clip(RoundedCornerShape(26.dp))
            .background(gradient)
            .clickable(onClick = onClick)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 22.dp, end = 12.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1.1f),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = PureWhite,
                    lineHeight = 28.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite.copy(alpha = 0.88f),
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(PureWhite),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = InkBlack,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                modifier = Modifier
                    .size(122.dp)
                    .clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
private fun TemplateMiniCard(
    title: String,
    imageRes: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        modifier = modifier
            .shadow(6.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black.copy(alpha = 0.06f))
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
