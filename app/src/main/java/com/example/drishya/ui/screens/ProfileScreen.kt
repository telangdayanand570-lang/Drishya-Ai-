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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.drishya.engine.GeminiConfig
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.model.AppLanguage
import com.example.drishya.model.DrishyaVoices
import com.example.drishya.ui.components.DrishyaAvatar
import com.example.drishya.ui.components.DrishyaGradientButton
import com.example.drishya.viewmodel.DrishyaViewModel
import com.example.drishya.viewmodel.GeminiKeyTestUiState
import com.example.ui.theme.*

@Composable
fun ProfileScreen(
    viewModel: DrishyaViewModel,
    strings: DrishyaStrings
) {
    val prefs by viewModel.preferences.collectAsState()
    val keyTestState by viewModel.geminiKeyTestState.collectAsState()
    val context = LocalContext.current

    var editableName by remember(prefs.userName) { mutableStateOf(prefs.userName) }
    var geminiKey by remember(prefs.geminiApiKey) { mutableStateOf(prefs.geminiApiKey) }
    var textModelInput by remember(prefs.geminiTextModel) { mutableStateOf(prefs.geminiTextModel) }
    var ttsModelInput by remember(prefs.geminiTtsModel) { mutableStateOf(prefs.geminiTtsModel) }
    var pexelsKey by remember(prefs.pexelsApiKey) { mutableStateOf(prefs.pexelsApiKey) }
    var pixabayKey by remember(prefs.pixabayApiKey) { mutableStateOf(prefs.pixabayApiKey) }
    var showKeysPlain by remember { mutableStateOf(false) }
    var showKeySteps by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) viewModel.saveAvatarUri(uri.toString())
    }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) viewModel.saveBrandKit(prefs.brandKit.copy(logoUri = uri.toString()))
    }

    val backupImportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.importBackupFromUri(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = strings.profileTitle,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold
        )

        // Profile Identity Card (No credits / no subscriptions / no referrals)
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        DrishyaAvatar(
                            name = prefs.userName.ifBlank { "Creator" },
                            avatarUri = prefs.avatarUri,
                            size = 68.dp,
                            onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(InkBlack),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.CameraAlt, "Change photo", tint = PureWhite, modifier = Modifier.size(14.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = editableName,
                            onValueChange = { editableName = it },
                            label = { Text("Your Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            trailingIcon = {
                                IconButton(onClick = {
                                    viewModel.saveUserName(editableName)
                                    viewModel.showToast("Name updated")
                                }) {
                                    Icon(Icons.Rounded.Check, "Save name", tint = CrimsonPrimary)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                        )
                    }
                }

                // Language Switcher: मराठी / हिंदी / English
                Text(strings.languageTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = prefs.uiLanguage == lang
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) InkBlack else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { viewModel.setLanguage(lang) }
                                .testTag("profile_lang_${lang.code}")
                        ) {
                            Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    lang.nativeLabel,
                                    color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Theme Toggle (Light / Dark)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DarkMode, null, tint = CrimsonPrimary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(strings.darkModeLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Switch(
                        checked = prefs.darkTheme,
                        onCheckedChange = { viewModel.setDarkTheme(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = CrimsonPrimary),
                        modifier = Modifier.testTag("profile_dark_mode_switch")
                    )
                }
            }
        }

        // "Use my own key" section (stored strictly on-device in DataStore)
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Key, null, tint = CrimsonPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.useMyOwnKey, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { showKeysPlain = !showKeysPlain }) {
                        Icon(if (showKeysPlain) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Toggle visibility")
                    }
                }
                Text(strings.keysLocalNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                val visualTrans = if (showKeysPlain) VisualTransformation.None else PasswordVisualTransformation()
                OutlinedTextField(
                    value = geminiKey,
                    onValueChange = { geminiKey = it },
                    label = { Text("Gemini API Key (Free tier)") },
                    placeholder = { Text("AIza...") },
                    singleLine = true,
                    visualTransformation = visualTrans,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("profile_gemini_key_input")
                )

                // Gemini Models Configuration (under Gemini key)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Gemini models", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "v1beta",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedTextField(
                            value = textModelInput,
                            onValueChange = { textModelInput = it },
                            label = { Text("Text model") },
                            placeholder = { Text(GeminiConfig.TEXT_MODEL) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("profile_text_model_input")
                        )
                        OutlinedTextField(
                            value = ttsModelInput,
                            onValueChange = { ttsModelInput = it },
                            label = { Text("Voice model") },
                            placeholder = { Text(GeminiConfig.TTS_MODEL) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("profile_voice_model_input")
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.testGeminiApiKey(geminiKey) },
                                enabled = keyTestState !is GeminiKeyTestUiState.Testing,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("profile_test_key_btn")
                            ) {
                                if (keyTestState is GeminiKeyTestUiState.Testing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = CrimsonPrimary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Testing...", style = MaterialTheme.typography.labelMedium)
                                } else {
                                    Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Test key", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    textModelInput = GeminiConfig.TEXT_MODEL
                                    ttsModelInput = GeminiConfig.TTS_MODEL
                                    viewModel.resetGeminiModels()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("profile_reset_models_btn")
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset to default", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        when (val st = keyTestState) {
                            is GeminiKeyTestUiState.Result -> {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (st.ok) AccentGreen.copy(alpha = 0.14f) else CrimsonSoftBg,
                                    modifier = Modifier.fillMaxWidth().testTag("profile_test_key_result")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (st.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (st.ok) AccentGreen else CrimsonDeep,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = st.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (st.ok) MaterialTheme.colorScheme.onSurface else CrimsonDeep
                                        )
                                    }
                                }
                            }
                            else -> Unit
                        }
                    }
                }

                OutlinedTextField(
                    value = pexelsKey,
                    onValueChange = { pexelsKey = it },
                    label = { Text("Pexels API Key — Optional (better results)") },
                    supportingText = { Text("Free signup: pexels.com/api · Extra HD stock photos") },
                    singleLine = true,
                    visualTransformation = visualTrans,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("profile_pexels_key_input")
                )
                OutlinedTextField(
                    value = pixabayKey,
                    onValueChange = { pixabayKey = it },
                    label = { Text("Pixabay API Key — Optional (better results)") },
                    supportingText = { Text("Free signup: pixabay.com/api/docs · Extra free stock") },
                    singleLine = true,
                    visualTransformation = visualTrans,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("profile_pixabay_key_input")
                )

                DrishyaGradientButton(
                    text = "Save Keys Locally",
                    icon = Icons.Rounded.Save,
                    onClick = {
                        viewModel.saveApiKeys(geminiKey, pexelsKey, pixabayKey)
                        viewModel.saveGeminiModels(textModelInput, ttsModelInput)
                    },
                    testTagName = "profile_save_keys_btn"
                )

                TextButton(onClick = { showKeySteps = !showKeySteps }) {
                    Text(if (showKeySteps) "Hide free key setup steps ▲" else "How to get optional free keys ▼", color = CrimsonPrimary)
                }
                if (showKeySteps) {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("1. Gemini (Free): Visit aistudio.google.com → Get API Key → Create key (used for scripts, TTS & English keyword translation).", style = MaterialTheme.typography.bodySmall)
                            Text("2. Pexels (Optional — better results): Sign up free at pexels.com/api → Copy API key.", style = MaterialTheme.typography.bodySmall)
                            Text("3. Pixabay (Optional — better results): Sign up free at pixabay.com/api/docs → Copy your key from the docs.", style = MaterialTheme.typography.bodySmall)
                            Text("Zero keys required for stock visuals: Openverse, Wikimedia Commons, NASA, Internet Archive & Pollinations AI work out of the box!", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.pexels.com/api/")))
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("profile_open_pexels_signup_btn")
                                ) {
                                    Text("Pexels API", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://pixabay.com/api/docs/")))
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("profile_open_pixabay_signup_btn")
                                ) {
                                    Text("Pixabay API", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Free Visual Sources (Zero API Key Required)
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            val fs = prefs.freeSources
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = CrimsonPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Free Visual Sources (No Key)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Enable or disable keyless visual sources. Drishya picks the best orientation match and tracks CC BY attribution automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FreeSourceToggleRow(
                    title = "Openverse",
                    subtitle = "CC0, Public Domain & CC BY photos",
                    checked = fs.enableOpenverse,
                    testTagName = "source_toggle_openverse",
                    onCheckedChange = { viewModel.saveFreeSources(fs.copy(enableOpenverse = it)) }
                )
                FreeSourceToggleRow(
                    title = "Wikimedia Commons",
                    subtitle = "Free encyclopedia photos & media",
                    checked = fs.enableWikimedia,
                    testTagName = "source_toggle_wikimedia",
                    onCheckedChange = { viewModel.saveFreeSources(fs.copy(enableWikimedia = it)) }
                )
                FreeSourceToggleRow(
                    title = "NASA Image Library",
                    subtitle = "Public-domain space, science & nature",
                    checked = fs.enableNasa,
                    testTagName = "source_toggle_nasa",
                    onCheckedChange = { viewModel.saveFreeSources(fs.copy(enableNasa = it)) }
                )
                FreeSourceToggleRow(
                    title = "Internet Archive",
                    subtitle = "Public-domain archival media & stills",
                    checked = fs.enableInternetArchive,
                    testTagName = "source_toggle_archive",
                    onCheckedChange = { viewModel.saveFreeSources(fs.copy(enableInternetArchive = it)) }
                )
                FreeSourceToggleRow(
                    title = "Pollinations AI",
                    subtitle = "Keyless AI images & automatic fallback",
                    checked = fs.enablePollinations,
                    testTagName = "source_toggle_pollinations",
                    onCheckedChange = { viewModel.saveFreeSources(fs.copy(enablePollinations = it)) }
                )
            }
        }

        // Brand Kit Card
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(strings.brandKitTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Rounded.Image, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (prefs.brandKit.logoUri != null) "Brand Logo ✓" else "Upload Brand Logo")
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text("Watermark", style = MaterialTheme.typography.labelMedium)
                    Switch(
                        checked = prefs.brandKit.watermarkEnabled,
                        onCheckedChange = { v -> viewModel.saveBrandKit(prefs.brandKit.copy(watermarkEnabled = v)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = CrimsonPrimary)
                    )
                }
                Text("Brand Accent Color", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("#FFD60A", "#E0284F", "#22C55E", "#38BDF8", "#A855F7").forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(parseHexCompose(hex, CaptionYellow))
                                .border(if (prefs.brandKit.accentColorHex == hex) 2.5.dp else 1.dp, InkBlack, CircleShape)
                                .clickable { viewModel.saveBrandKit(prefs.brandKit.copy(accentColorHex = hex)) }
                        )
                    }
                }
                Text("Default Video Font", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Poppins", "Inter", "Mukta", "Hind", "Noto")) { fn ->
                        FilterChip(
                            selected = prefs.brandKit.fontName == fn,
                            onClick = { viewModel.saveBrandKit(prefs.brandKit.copy(fontName = fn)) },
                            label = { Text(fn) }
                        )
                    }
                }
            }
        }

        // Voice Preferences Card
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.voicePrefsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DrishyaVoices.all) { v ->
                        FilterChip(
                            selected = prefs.defaultVoiceId == v.id,
                            onClick = { viewModel.saveVoicePrefs(v.id, prefs.voiceSpeed) },
                            label = { Text("${v.id} (${v.gender.first()})") }
                        )
                    }
                }
                Text("Default Speed: ${"%.2f".format(prefs.voiceSpeed)}x", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = prefs.voiceSpeed,
                    onValueChange = { viewModel.saveVoicePrefs(prefs.defaultVoiceId, it) },
                    valueRange = 0.7f..1.4f,
                    colors = SliderDefaults.colors(thumbColor = CrimsonPrimary, activeTrackColor = CrimsonPrimary)
                )
            }
        }

        // Backup & Restore Card
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.backupRestoreTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            viewModel.exportAllBackupFile { file ->
                                val intent = viewModel.buildShareIntent(file, "application/json")
                                context.startActivity(Intent.createChooser(intent, "Save Drishya Backup JSON"))
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).testTag("profile_export_backup_btn")
                    ) {
                        Icon(Icons.Rounded.FileUpload, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.exportBackupBtn, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { backupImportPicker.launch(arrayOf("application/json", "text/*")) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).testTag("profile_import_backup_btn")
                    ) {
                        Icon(Icons.Rounded.FileDownload, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.importBackupBtn, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // About Drishya Card
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(strings.aboutTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Drishya v1.0 · Single-user AI Video Studio. 100% free & local-first — no login, no credits, no subscriptions, no usage limits. Offline project editor powered by on-device Room storage & Android MediaCodec.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FreeSourceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTagName: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = CrimsonPrimary),
            modifier = Modifier.testTag(testTagName)
        )
    }
}
