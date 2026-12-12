package com.example.drishya.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.drishya.data.DrishyaDatabase
import com.example.drishya.data.PreferencesRepository
import com.example.drishya.data.ProjectRepository
import com.example.drishya.engine.*
import com.example.drishya.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.UUID
import kotlin.random.Random

data class ScriptWorkflowDraft(
    val script: String = "",
    val hookText: String = "",
    val isGeneratingHook: Boolean = false,
    val isEditingAi: Boolean = false,
    val splitMode: SceneSplitMode = SceneSplitMode.SENTENCES,
    val orientation: VideoOrientation = VideoOrientation.PORTRAIT_9_16,
    val template: VideoTemplate = VideoTemplate.DOCUMENTARY,
    val visualSourceMode: VisualSourceMode = VisualSourceMode.STOCK_AND_AI,
    val voiceId: String = "Charon",
    val voiceSpeed: Float = 1.0f,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val captionStyle: CaptionStyle = CaptionStyle.HORMOZI_BOLD,
    val isLongMode: Boolean = false,
    val customMinutes: Float = 2.0f,
    val highlightSpokenWords: Boolean = true,
    val soundEffects: Boolean = true,
    val freeMusic: Boolean = true,
    val naturalPauses: Boolean = true,
    val recordedVoicePath: String? = null,
    val isRecordingVoice: Boolean = false,
    val recordingSeconds: Int = 0
) {
    val wordCount: Int
        get() = script.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    val estimatedSeconds: Int
        get() = ((wordCount / 150.0) * 60.0).toInt()
    val minRequiredMinutes: Int
        get() = if (isLongMode) 7 else 2
    val targetWords: Int
        get() = (customMinutes * 150).toInt().coerceAtLeast(minRequiredMinutes * 150)
    val isBelowMinimum: Boolean
        get() = wordCount > 0 && estimatedSeconds < minRequiredMinutes * 60
}

data class AudioWorkflowDraft(
    val importedAudio: ImportedAudioInfo? = null,
    val isRecording: Boolean = false,
    val recordingSeconds: Int = 0,
    val liveWaveform: List<Float> = List(32) { 0.2f },
    val isPlayingPreview: Boolean = false,
    val isTranscribing: Boolean = false,
    val transcriptionProgress: Float = 0f,
    val transcriptSegments: List<TranscriptSegment> = emptyList(),
    val editedTranscript: String = "",
    val autoDetectLanguage: Boolean = true,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val replaceWithAiVoice: Boolean = false,
    val orientation: VideoOrientation = VideoOrientation.PORTRAIT_9_16,
    val template: VideoTemplate = VideoTemplate.DOCUMENTARY,
    val visualSourceMode: VisualSourceMode = VisualSourceMode.STOCK_AND_AI,
    val voiceId: String = "Charon",
    val voiceSpeed: Float = 1.0f,
    val captionStyle: CaptionStyle = CaptionStyle.HORMOZI_BOLD,
    val highlightSpokenWords: Boolean = true,
    val soundEffects: Boolean = true,
    val freeMusic: Boolean = true
)

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Running(
        val steps: List<String>,
        val currentStepIndex: Int,
        val progress: Float,
        val detailMessage: String,
        val isAudioWorkflow: Boolean
    ) : GenerationUiState
    data class Error(
        val message: String,
        val isMissingGeminiKey: Boolean = false,
        val isRateLimit: Boolean = false,
        val isAudioWorkflow: Boolean = false
    ) : GenerationUiState
    data class Ready(val projectId: String) : GenerationUiState
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progress: Float, val status: String) : ExportUiState
    data class Success(val result: ExportResult) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

data class PlaygroundUiState(
    val prompt: String = "",
    val orientation: VideoOrientation = VideoOrientation.PORTRAIT_9_16,
    val styleHint: String = "Cinematic",
    val isGenerating: Boolean = false,
    val generatedUrls: List<Pair<String, String>> = emptyList() // url to prompt
)

data class SeriesUiState(
    val topic: String = "",
    val episodeCount: Int = 5,
    val template: VideoTemplate = VideoTemplate.FACTS,
    val isGenerating: Boolean = false,
    val episodes: List<Pair<String, String>> = emptyList(),
    val errorMessage: String? = null
)

sealed interface GeminiKeyTestUiState {
    data object Idle : GeminiKeyTestUiState
    data object Testing : GeminiKeyTestUiState
    data class Result(val ok: Boolean, val message: String) : GeminiKeyTestUiState
}

class DrishyaViewModel(application: Application) : AndroidViewModel(application) {

    private val db = DrishyaDatabase.getInstance(application)
    private val projectRepo = ProjectRepository(db.projectDao())
    private val prefsRepo = PreferencesRepository(application)

    val geminiEngine = GeminiEngine(application)
    val visualEngine = VisualMediaEngine(application)
    val audioEngine = AudioStudioEngine(application)
    val exportEngine = VideoExportEngine(application, visualEngine, audioEngine)

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserPreferences()
    )

    val projects: StateFlow<List<DrishyaProject>> = projectRepo.allProjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _activeProject = MutableStateFlow<DrishyaProject?>(null)
    val activeProject: StateFlow<DrishyaProject?> = _activeProject.asStateFlow()

    private val _scriptDraft = MutableStateFlow(ScriptWorkflowDraft())
    val scriptDraft: StateFlow<ScriptWorkflowDraft> = _scriptDraft.asStateFlow()

    private val _audioDraft = MutableStateFlow(AudioWorkflowDraft())
    val audioDraft: StateFlow<AudioWorkflowDraft> = _audioDraft.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _playgroundState = MutableStateFlow(PlaygroundUiState())
    val playgroundState: StateFlow<PlaygroundUiState> = _playgroundState.asStateFlow()

    private val _seriesState = MutableStateFlow(SeriesUiState())
    val seriesState: StateFlow<SeriesUiState> = _seriesState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isBusyAction = MutableStateFlow(false)
    val isBusyAction: StateFlow<Boolean> = _isBusyAction.asStateFlow()

    private val _geminiKeyTestState = MutableStateFlow<GeminiKeyTestUiState>(GeminiKeyTestUiState.Idle)
    val geminiKeyTestState: StateFlow<GeminiKeyTestUiState> = _geminiKeyTestState.asStateFlow()

    private val _availableVoices = MutableStateFlow(DrishyaVoices.all)
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var activeExportJob: Job? = null
    private var recordingTickerJob: Job? = null

    init {
        geminiEngine.onModelAutoRecovered = { isTts, recoveredModel ->
            viewModelScope.launch {
                val cur = preferences.value
                val nextText = if (!isTts) recoveredModel else cur.geminiTextModel
                val nextTts = if (isTts) recoveredModel else cur.geminiTtsModel
                prefsRepo.saveGeminiModels(nextText, nextTts)
            }
        }
        geminiEngine.onStatusHint = { hint ->
            showToast(hint)
        }
        viewModelScope.launch {
            preferences.collect { prefs ->
                geminiEngine.setConfiguredModels(prefs.geminiTextModel, prefs.geminiTtsModel)
                _scriptDraft.update { d ->
                    if (d.script.isBlank()) {
                        d.copy(
                            voiceId = prefs.defaultVoiceId,
                            voiceSpeed = prefs.voiceSpeed
                        )
                    } else d
                }
                _audioDraft.update { d ->
                    if (d.importedAudio == null) {
                        d.copy(
                            voiceId = prefs.defaultVoiceId,
                            voiceSpeed = prefs.voiceSpeed
                        )
                    } else d
                }
            }
        }
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    // --- Profile & Preferences ---
    fun saveUserName(name: String) = viewModelScope.launch { prefsRepo.saveUserName(name) }
    fun saveAvatarUri(uri: String?) = viewModelScope.launch { prefsRepo.saveAvatarUri(uri) }
    fun completeOnboarding() = viewModelScope.launch { prefsRepo.completeOnboarding() }
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { prefsRepo.setLanguage(lang) }
    fun setDarkTheme(dark: Boolean) = viewModelScope.launch { prefsRepo.setDarkTheme(dark) }
    fun saveApiKeys(gemini: String, pexels: String, pixabay: String) = viewModelScope.launch {
        prefsRepo.saveApiKeys(gemini, pexels, pixabay)
        if (gemini.isNotBlank()) {
            launch {
                val voices = geminiEngine.fetchAvailableVoices(gemini)
                if (voices.isNotEmpty()) _availableVoices.value = voices
            }
        }
        showToast("API keys saved locally on device")
    }
    fun saveGeminiModels(textModel: String, ttsModel: String) = viewModelScope.launch {
        prefsRepo.saveGeminiModels(textModel, ttsModel)
        geminiEngine.setConfiguredModels(textModel, ttsModel)
    }
    fun resetGeminiModels() = viewModelScope.launch {
        prefsRepo.resetGeminiModels()
        geminiEngine.setConfiguredModels(GeminiConfig.TEXT_MODEL, GeminiConfig.TTS_MODEL)
        _geminiKeyTestState.value = GeminiKeyTestUiState.Idle
        showToast("Gemini models reset to default")
    }
    fun testGeminiApiKey(apiKey: String) = viewModelScope.launch {
        _geminiKeyTestState.value = GeminiKeyTestUiState.Testing
        val res = geminiEngine.testApiKey(apiKey)
        _geminiKeyTestState.value = GeminiKeyTestUiState.Result(ok = res.ok, message = res.message)
        if (res.ok) {
            val voices = geminiEngine.fetchAvailableVoices(apiKey)
            if (voices.isNotEmpty()) _availableVoices.value = voices
        }
    }
    fun saveVoicePrefs(voiceId: String, speed: Float) = viewModelScope.launch {
        prefsRepo.saveVoicePreferences(voiceId, speed)
        showToast("Voice preferences updated")
    }
    fun saveBrandKit(kit: BrandKit) = viewModelScope.launch {
        prefsRepo.saveBrandKit(kit)
        showToast("Brand kit saved")
    }
    fun saveFreeSources(config: FreeSourcesConfig) = viewModelScope.launch {
        prefsRepo.saveFreeSources(config)
    }

    // --- Script Workflow Draft Updates ---
    fun updateScriptDraft(transform: (ScriptWorkflowDraft) -> ScriptWorkflowDraft) {
        _scriptDraft.update(transform)
    }

    fun applyTemplateToScriptDraft(template: VideoTemplate) {
        _scriptDraft.update {
            it.copy(
                template = template,
                captionStyle = template.defaultCaptionStyle
            )
        }
    }

    fun startFromHomeInput(rawInput: String, onOpenScript: () -> Unit) {
        val text = rawInput.trim()
        if (text.startsWith("http://", true) || text.startsWith("https://", true) ||
            (text.contains(".") && !text.contains(" ") && text.length > 6)
        ) {
            viewModelScope.launch {
                _scriptDraft.update { it.copy(isEditingAi = true) }
                onOpenScript()
                runCatching {
                    geminiEngine.extractArticleFromUrl(text)
                }.onSuccess { article ->
                    _scriptDraft.update { it.copy(script = article, isEditingAi = false) }
                    showToast("Extracted article text from link")
                }.onFailure { err ->
                    _scriptDraft.update { it.copy(script = text, isEditingAi = false) }
                    showToast(err.message ?: "Could not fetch blog URL")
                }
            }
        } else {
            _scriptDraft.update { it.copy(script = text) }
            onOpenScript()
        }
    }

    fun editScriptWithAi(action: String) {
        val draft = _scriptDraft.value
        val key = preferences.value.geminiApiKey
        if (key.isBlank()) {
            showToast("Add your free Gemini API key in Profile first")
            return
        }
        if (draft.script.isBlank()) {
            showToast("Enter a topic or script first")
            return
        }
        viewModelScope.launch {
            _scriptDraft.update { it.copy(isEditingAi = true) }
            runCatching {
                geminiEngine.editScriptWithAi(
                    apiKey = key,
                    script = draft.script,
                    action = action,
                    targetWords = draft.targetWords,
                    language = draft.language,
                    template = draft.template
                )
            }.onSuccess { updated ->
                _scriptDraft.update { it.copy(script = updated, isEditingAi = false) }
            }.onFailure { e ->
                _scriptDraft.update { it.copy(isEditingAi = false) }
                showToast(e.message ?: "AI edit failed")
            }
        }
    }

    fun generateHookForScript() {
        val draft = _scriptDraft.value
        val key = preferences.value.geminiApiKey
        if (key.isBlank()) {
            showToast("Add your free Gemini API key in Profile first")
            return
        }
        if (draft.script.isBlank()) {
            showToast("Write or paste a script first")
            return
        }
        viewModelScope.launch {
            _scriptDraft.update { it.copy(isGeneratingHook = true) }
            runCatching {
                geminiEngine.generateHook(key, draft.script, draft.language, draft.template)
            }.onSuccess { hook ->
                _scriptDraft.update { it.copy(hookText = hook, isGeneratingHook = false) }
            }.onFailure { e ->
                _scriptDraft.update { it.copy(isGeneratingHook = false) }
                showToast(e.message ?: "Hook generation failed")
            }
        }
    }

    fun previewVoice(voiceId: String, speed: Float, language: AppLanguage) {
        val key = preferences.value.geminiApiKey
        if (key.isBlank()) {
            showToast("Add Gemini API key in Profile to preview voices")
            return
        }
        val sample = when (language) {
            AppLanguage.MARATHI -> "नमस्कार! दृश्य एआय स्टुडिओमध्ये तुमचे स्वागत आहे."
            AppLanguage.HINDI -> "नमस्ते! दृश्य AI स्टूडियो में आपका स्वागत है।"
            AppLanguage.ENGLISH -> "Hello! Welcome to Drishya AI video studio."
        }
        viewModelScope.launch {
            _isBusyAction.value = true
            runCatching {
                val (file, _) = geminiEngine.generateTtsWav(key, sample, voiceId, speed, language)
                audioEngine.playAudioFile(file.absolutePath)
            }.onFailure { e ->
                showToast(e.message ?: "Voice preview failed")
            }
            _isBusyAction.value = false
        }
    }

    // --- Voice Recording (Script & Audio Workflows) ---
    fun toggleScriptVoiceRecording() {
        val current = _scriptDraft.value
        if (current.isRecordingVoice) {
            recordingTickerJob?.cancel()
            val file = audioEngine.stopRecording()
            _scriptDraft.update {
                it.copy(isRecordingVoice = false, recordedVoicePath = file?.absolutePath)
            }
            if (file != null) showToast("Voice recording saved")
        } else {
            runCatching {
                audioEngine.startRecording()
                _scriptDraft.update { it.copy(isRecordingVoice = true, recordingSeconds = 0) }
                recordingTickerJob?.cancel()
                recordingTickerJob = viewModelScope.launch {
                    while (isActive) {
                        delay(1000)
                        _scriptDraft.update { it.copy(recordingSeconds = it.recordingSeconds + 1) }
                    }
                }
            }.onFailure { e ->
                showToast("Microphone error: ${e.message}")
            }
        }
    }

    // --- Audio-to-Video Workflow ---
    fun updateAudioDraft(transform: (AudioWorkflowDraft) -> AudioWorkflowDraft) {
        _audioDraft.update(transform)
    }

    fun importAudioOrVideoUri(uri: Uri, displayName: String) {
        viewModelScope.launch {
            _isBusyAction.value = true
            runCatching {
                audioEngine.importAudioOrExtractFromVideo(uri, displayName)
            }.onSuccess { info ->
                _audioDraft.update {
                    it.copy(
                        importedAudio = info,
                        editedTranscript = "",
                        transcriptSegments = emptyList()
                    )
                }
                showToast("Loaded audio (${info.durationMs / 1000}s)")
            }.onFailure { e ->
                showToast(e.message ?: "Could not load media file")
            }
            _isBusyAction.value = false
        }
    }

    fun toggleAudioWorkflowRecording() {
        val cur = _audioDraft.value
        if (cur.isRecording) {
            recordingTickerJob?.cancel()
            val file = audioEngine.stopRecording()
            if (file != null) {
                val dur = audioEngine.getMediaDurationMs(file)
                val bars = audioEngine.computeWaveformPreview(file, 44)
                _audioDraft.update {
                    it.copy(
                        isRecording = false,
                        importedAudio = ImportedAudioInfo(
                            localAudioFile = file,
                            displayName = "Recorded_${System.currentTimeMillis() % 10000}.m4a",
                            durationMs = dur,
                            mimeType = "audio/mp4",
                            waveformBars = bars
                        )
                    )
                }
            } else {
                _audioDraft.update { it.copy(isRecording = false) }
            }
        } else {
            runCatching {
                audioEngine.startRecording()
                _audioDraft.update { it.copy(isRecording = true, recordingSeconds = 0) }
                recordingTickerJob?.cancel()
                recordingTickerJob = viewModelScope.launch {
                    var ticks = 0
                    while (isActive) {
                        delay(200)
                        ticks++
                        val amp = audioEngine.getRecordingAmplitudeNormalized()
                        _audioDraft.update { d ->
                            val shifted = (d.liveWaveform.drop(1) + amp)
                            d.copy(
                                liveWaveform = shifted,
                                recordingSeconds = ticks / 5
                            )
                        }
                    }
                }
            }.onFailure { e ->
                showToast("Mic permission or recording error: ${e.message}")
            }
        }
    }

    fun togglePreviewImportedAudio() {
        val cur = _audioDraft.value
        val file = cur.importedAudio?.localAudioFile ?: return
        if (cur.isPlayingPreview) {
            audioEngine.stopPlayback()
            _audioDraft.update { it.copy(isPlayingPreview = false) }
        } else {
            _audioDraft.update { it.copy(isPlayingPreview = true) }
            audioEngine.playAudioFile(file.absolutePath) {
                _audioDraft.update { it.copy(isPlayingPreview = false) }
            }
        }
    }

    fun transcribeImportedAudio() {
        val draft = _audioDraft.value
        val audio = draft.importedAudio ?: run {
            showToast("Upload or record audio first")
            return
        }
        val key = preferences.value.geminiApiKey
        if (key.isBlank()) {
            showToast("Add your free Gemini API key in Profile to transcribe")
            return
        }
        viewModelScope.launch {
            _audioDraft.update { it.copy(isTranscribing = true, transcriptionProgress = 0.1f) }
            runCatching {
                val langOverride = if (draft.autoDetectLanguage) null else draft.language
                geminiEngine.transcribeAudioChunked(
                    apiKey = key,
                    audioFile = audio.localAudioFile,
                    mimeType = audio.mimeType,
                    languageOverride = langOverride
                ) { p ->
                    _audioDraft.update { it.copy(transcriptionProgress = p) }
                }
            }.onSuccess { segments ->
                val fullText = segments.joinToString("\n") { it.text }
                _audioDraft.update {
                    it.copy(
                        isTranscribing = false,
                        transcriptionProgress = 1f,
                        transcriptSegments = segments,
                        editedTranscript = fullText
                    )
                }
                showToast("Transcript ready — you can edit before generating")
            }.onFailure { e ->
                _audioDraft.update { it.copy(isTranscribing = false) }
                showToast(e.message ?: "Transcription failed")
            }
        }
    }

    // --- Generation Pipeline: Script to Video ---
    fun startScriptToVideoGeneration() {
        val draft = _scriptDraft.value
        val prefs = preferences.value
        if (draft.script.isBlank()) {
            showToast("Please enter a script or idea first")
            return
        }
        activeGenerationJob?.cancel()
        val steps = listOf("Script", "Voice", "Visuals", "Ready")
        activeGenerationJob = viewModelScope.launch {
            try {
                if (prefs.geminiApiKey.isBlank()) {
                    throw MissingApiKeyException("Gemini")
                }
                // Step 1: Script -> Scenes
                _generationState.value = GenerationUiState.Running(
                    steps = steps, currentStepIndex = 0, progress = 0.12f,
                    detailMessage = "Splitting script into scenes & visual prompts...",
                    isAudioWorkflow = false
                )
                val rawScenes = geminiEngine.splitScriptIntoScenes(
                    apiKey = prefs.geminiApiKey,
                    script = draft.script,
                    splitMode = draft.splitMode,
                    template = draft.template,
                    language = draft.language,
                    hookText = draft.hookText
                )
                if (rawScenes.isEmpty()) throw Exception("Could not generate scenes from script.")

                // Step 2: Voice (Gemini TTS with concurrency limit + natural pause padding)
                _generationState.value = GenerationUiState.Running(
                    steps = steps, currentStepIndex = 1, progress = 0.35f,
                    detailMessage = "Generating AI voiceover (${draft.voiceId})...",
                    isAudioWorkflow = false
                )
                val voicedScenes = mutableListOf<SceneItem>()
                var cursorMs = 0L
                val pausePadMs = if (draft.naturalPauses) 420L else 0L
                rawScenes.forEachIndexed { idx, scene ->
                    ensureActive()
                    val (audioPath, durMs) = if (!draft.recordedVoicePath.isNullOrBlank()) {
                        val totalRecDur = audioEngine.getMediaDurationMs(File(draft.recordedVoicePath))
                        val slice = (totalRecDur / rawScenes.size).coerceAtLeast(2500L)
                        draft.recordedVoicePath to slice
                    } else {
                        runCatching {
                            val (wav, measured) = geminiEngine.generateTtsWav(
                                apiKey = prefs.geminiApiKey,
                                text = scene.narrationText,
                                voiceId = draft.voiceId,
                                speed = draft.voiceSpeed,
                                language = draft.language,
                                tone = draft.template.defaultVoiceTone
                            )
                            wav.absolutePath to (measured + pausePadMs)
                        }.getOrElse {
                            null to (scene.durationMs + pausePadMs)
                        }
                    }
                    voicedScenes.add(
                        scene.copy(
                            index = idx,
                            startMs = cursorMs,
                            durationMs = durMs,
                            audioLocalPath = audioPath,
                            isRecordedVoice = !draft.recordedVoicePath.isNullOrBlank()
                        )
                    )
                    cursorMs += durMs
                    val voiceProg = 0.35f + 0.30f * ((idx + 1).toFloat() / rawScenes.size)
                    _generationState.value = GenerationUiState.Running(
                        steps = steps, currentStepIndex = 1, progress = voiceProg,
                        detailMessage = "Voice scene ${idx + 1} / ${rawScenes.size}...",
                        isAudioWorkflow = false
                    )
                }

                // Step 3: Visuals in parallel with Semaphore(3)
                _generationState.value = GenerationUiState.Running(
                    steps = steps, currentStepIndex = 2, progress = 0.68f,
                    detailMessage = "Fetching Stock & AI visuals...",
                    isAudioWorkflow = false
                )
                val semaphore = Semaphore(3)
                var completedVisuals = 0
                val finalScenes = coroutineScope {
                    voicedScenes.map { scene ->
                        async {
                            semaphore.withPermit {
                                val engKeywords = geminiEngine.translateKeywordsToEnglish(
                                    prefs.geminiApiKey,
                                    scene.visualKeywords
                                )
                                val candidates = visualEngine.fetchCandidatesForScene(
                                    keywords = engKeywords,
                                    imagePrompt = scene.imagePrompt,
                                    orientation = draft.orientation,
                                    sourceMode = draft.visualSourceMode,
                                    pexelsKey = prefs.pexelsApiKey,
                                    pixabayKey = prefs.pixabayApiKey,
                                    freeSources = prefs.freeSources
                                )
                                var chosen: VisualCandidate? = null
                                var cachedFile: File? = null
                                for (cand in candidates.take(4)) {
                                    val file = visualEngine.downloadAndCacheImage(cand.url)
                                    if (file != null) {
                                        chosen = cand
                                        cachedFile = file
                                        break
                                    }
                                }
                                if (chosen == null) chosen = candidates.firstOrNull()
                                completedVisuals++
                                val p = 0.68f + 0.28f * (completedVisuals.toFloat() / voicedScenes.size)
                                _generationState.value = GenerationUiState.Running(
                                    steps = steps, currentStepIndex = 2, progress = p,
                                    detailMessage = "Prepared visuals $completedVisuals / ${voicedScenes.size}...",
                                    isAudioWorkflow = false
                                )
                                scene.copy(
                                    visualKeywords = engKeywords.ifEmpty { scene.visualKeywords },
                                    visualUrl = chosen?.url,
                                    visualLocalPath = cachedFile?.absolutePath,
                                    visualSource = chosen?.source ?: VisualAssetSource.GRADIENT,
                                    visualProvider = chosen?.providerName.orEmpty(),
                                    visualAuthor = chosen?.author.orEmpty(),
                                    visualLicense = chosen?.license.orEmpty(),
                                    candidates = candidates
                                )
                            }
                        }
                    }.awaitAll()
                }

                // Step 4: Save & Ready
                val title = draft.script.lineSequence().firstOrNull { it.isNotBlank() }
                    ?.take(36)?.trim() ?: "Drishya Video"
                val project = DrishyaProject(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    workflowType = WorkflowType.SCRIPT_TO_VIDEO,
                    language = draft.language,
                    template = draft.template,
                    orientation = draft.orientation,
                    visualSourceMode = draft.visualSourceMode,
                    voiceId = draft.voiceId,
                    voiceSpeed = draft.voiceSpeed,
                    captionStyle = draft.captionStyle,
                    captionFont = prefs.brandKit.fontName,
                    captionHighlightHex = prefs.brandKit.accentColorHex,
                    highlightSpokenWords = draft.highlightSpokenWords,
                    soundEffectsEnabled = draft.soundEffects,
                    freeMusicEnabled = draft.freeMusic,
                    naturalPausesEnabled = draft.naturalPauses,
                    musicTrackId = draft.template.defaultMusicId,
                    filmGrainEnabled = draft.template.enableFilmGrain,
                    watermarkEnabled = prefs.brandKit.watermarkEnabled,
                    rawScript = draft.script,
                    hookText = draft.hookText,
                    scenes = finalScenes,
                    thumbnailConfig = ThumbnailConfig(
                        headlineText = title.uppercase(),
                        backgroundUrl = finalScenes.firstOrNull()?.visualUrl,
                        backgroundLocalPath = finalScenes.firstOrNull()?.visualLocalPath,
                        accentColorHex = prefs.brandKit.accentColorHex,
                        fontName = prefs.brandKit.fontName
                    )
                )
                projectRepo.saveProject(project)
                _activeProject.value = project
                _generationState.value = GenerationUiState.Ready(project.id)
            } catch (_: CancellationException) {
                _generationState.value = GenerationUiState.Idle
            } catch (e: MissingApiKeyException) {
                _generationState.value = GenerationUiState.Error(
                    message = "Add your free Gemini API key in Profile to generate videos.",
                    isMissingGeminiKey = true,
                    isAudioWorkflow = false
                )
            } catch (e: RateLimitException) {
                _generationState.value = GenerationUiState.Error(
                    message = e.message ?: "Rate limit reached. Tap Retry.",
                    isRateLimit = true,
                    isAudioWorkflow = false
                )
            } catch (e: Exception) {
                _generationState.value = GenerationUiState.Error(
                    message = e.message ?: "Generation failed. Please retry.",
                    isAudioWorkflow = false
                )
            }
        }
    }

    // --- Generation Pipeline: Audio to Video ---
    fun startAudioToVideoGeneration() {
        val draft = _audioDraft.value
        val audio = draft.importedAudio ?: run {
            showToast("Upload or record audio first")
            return
        }
        val prefs = preferences.value
        activeGenerationJob?.cancel()
        val steps = listOf("Audio", "Transcript", "Scenes", "Visuals", "Ready")

        activeGenerationJob = viewModelScope.launch {
            try {
                if (prefs.geminiApiKey.isBlank()) throw MissingApiKeyException("Gemini")

                // Step 1: Audio verified
                _generationState.value = GenerationUiState.Running(
                    steps = steps, currentStepIndex = 0, progress = 0.12f,
                    detailMessage = "Preparing audio track (${audio.durationMs / 1000}s)...",
                    isAudioWorkflow = true
                )

                // Step 2: Transcript (use edited transcript if already transcribed, else transcribe now)
                var segments = draft.transcriptSegments
                var transcript = draft.editedTranscript.trim()
                if (transcript.isBlank()) {
                    _generationState.value = GenerationUiState.Running(
                        steps = steps, currentStepIndex = 1, progress = 0.25f,
                        detailMessage = "Transcribing audio with timestamps...",
                        isAudioWorkflow = true
                    )
                    segments = geminiEngine.transcribeAudioChunked(
                        apiKey = prefs.geminiApiKey,
                        audioFile = audio.localAudioFile,
                        mimeType = audio.mimeType,
                        languageOverride = if (draft.autoDetectLanguage) null else draft.language
                    ) { p ->
                        _generationState.value = GenerationUiState.Running(
                            steps = steps, currentStepIndex = 1, progress = 0.25f + 0.20f * p,
                            detailMessage = "Transcribing chunk ${(p * 100).toInt()}%...",
                            isAudioWorkflow = true
                        )
                    }
                    transcript = segments.joinToString("\n") { it.text }
                    _audioDraft.update { it.copy(transcriptSegments = segments, editedTranscript = transcript) }
                }

                // Step 3: Scenes aligned to timestamps (+ optional AI Voice replacement)
                _generationState.value = GenerationUiState.Running(
                    steps = steps, currentStepIndex = 2, progress = 0.50f,
                    detailMessage = "Aligning scenes to original audio timestamps...",
                    isAudioWorkflow = true
                )
                var alignedScenes = geminiEngine.alignTranscriptToScenes(
                    apiKey = prefs.geminiApiKey,
                    editedTranscript = transcript,
                    segments = segments,
                    totalDurationMs = audio.durationMs,
                    template = draft.template,
                    language = draft.language
                )

                if (draft.replaceWithAiVoice) {
                    alignedScenes = alignedScenes.mapIndexed { idx, s ->
                        val (wav, measured) = runCatching {
                            geminiEngine.generateTtsWav(
                                apiKey = prefs.geminiApiKey,
                                text = s.narrationText,
                                voiceId = draft.voiceId,
                                speed = draft.voiceSpeed,
                                language = draft.language
                            )
                        }.getOrElse { null to s.durationMs }
                        s.copy(index = idx, audioLocalPath = wav?.absolutePath, durationMs = measured)
                    }
                }

                // Step 4: Visuals in parallel
                _generationState.value = GenerationUiState.Running(
                    steps = steps, currentStepIndex = 3, progress = 0.70f,
                    detailMessage = "Fetching Stock & AI visuals...",
                    isAudioWorkflow = true
                )
                val semaphore = Semaphore(3)
                var doneCount = 0
                val finalScenes = coroutineScope {
                    alignedScenes.map { scene ->
                        async {
                            semaphore.withPermit {
                                val engKeywords = geminiEngine.translateKeywordsToEnglish(
                                    prefs.geminiApiKey,
                                    scene.visualKeywords
                                )
                                val candidates = visualEngine.fetchCandidatesForScene(
                                    keywords = engKeywords,
                                    imagePrompt = scene.imagePrompt,
                                    orientation = draft.orientation,
                                    sourceMode = draft.visualSourceMode,
                                    pexelsKey = prefs.pexelsApiKey,
                                    pixabayKey = prefs.pixabayApiKey,
                                    freeSources = prefs.freeSources
                                )
                                var chosen: VisualCandidate? = null
                                var cached: File? = null
                                for (cand in candidates.take(4)) {
                                    val file = visualEngine.downloadAndCacheImage(cand.url)
                                    if (file != null) {
                                        chosen = cand
                                        cached = file
                                        break
                                    }
                                }
                                if (chosen == null) chosen = candidates.firstOrNull()
                                doneCount++
                                _generationState.value = GenerationUiState.Running(
                                    steps = steps, currentStepIndex = 3,
                                    progress = 0.70f + 0.26f * (doneCount.toFloat() / alignedScenes.size),
                                    detailMessage = "Prepared visual $doneCount / ${alignedScenes.size}...",
                                    isAudioWorkflow = true
                                )
                                scene.copy(
                                    visualKeywords = engKeywords.ifEmpty { scene.visualKeywords },
                                    visualUrl = chosen?.url,
                                    visualLocalPath = cached?.absolutePath,
                                    visualSource = chosen?.source ?: VisualAssetSource.GRADIENT,
                                    visualProvider = chosen?.providerName.orEmpty(),
                                    visualAuthor = chosen?.author.orEmpty(),
                                    visualLicense = chosen?.license.orEmpty(),
                                    candidates = candidates
                                )
                            }
                        }
                    }.awaitAll()
                }

                val title = audio.displayName.substringBeforeLast('.').take(32).ifBlank { "Audio Story" }
                val project = DrishyaProject(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    workflowType = WorkflowType.AUDIO_TO_VIDEO,
                    language = draft.language,
                    template = draft.template,
                    orientation = draft.orientation,
                    visualSourceMode = draft.visualSourceMode,
                    voiceId = draft.voiceId,
                    voiceSpeed = draft.voiceSpeed,
                    captionStyle = draft.captionStyle,
                    captionFont = prefs.brandKit.fontName,
                    captionHighlightHex = prefs.brandKit.accentColorHex,
                    highlightSpokenWords = draft.highlightSpokenWords,
                    soundEffectsEnabled = draft.soundEffects,
                    freeMusicEnabled = draft.freeMusic,
                    musicTrackId = draft.template.defaultMusicId,
                    filmGrainEnabled = draft.template.enableFilmGrain,
                    watermarkEnabled = prefs.brandKit.watermarkEnabled,
                    rawScript = transcript,
                    originalAudioPath = audio.localAudioFile.absolutePath,
                    originalAudioDurationMs = audio.durationMs,
                    replaceOriginalWithAiVoice = draft.replaceWithAiVoice,
                    scenes = finalScenes,
                    thumbnailConfig = ThumbnailConfig(
                        headlineText = title.uppercase(),
                        backgroundUrl = finalScenes.firstOrNull()?.visualUrl,
                        backgroundLocalPath = finalScenes.firstOrNull()?.visualLocalPath
                    )
                )
                projectRepo.saveProject(project)
                _activeProject.value = project
                _generationState.value = GenerationUiState.Ready(project.id)
            } catch (_: CancellationException) {
                _generationState.value = GenerationUiState.Idle
            } catch (e: MissingApiKeyException) {
                _generationState.value = GenerationUiState.Error(
                    message = "Add your free Gemini API key in Profile to transcribe & generate.",
                    isMissingGeminiKey = true,
                    isAudioWorkflow = true
                )
            } catch (e: RateLimitException) {
                _generationState.value = GenerationUiState.Error(
                    message = e.message ?: "Rate limit reached. Tap Retry.",
                    isRateLimit = true,
                    isAudioWorkflow = true
                )
            } catch (e: Exception) {
                _generationState.value = GenerationUiState.Error(
                    message = e.message ?: "Audio-to-Video failed. Please retry.",
                    isAudioWorkflow = true
                )
            }
        }
    }

    fun cancelGeneration() {
        activeGenerationJob?.cancel()
        _generationState.value = GenerationUiState.Idle
    }

    fun resetGenerationState() {
        _generationState.value = GenerationUiState.Idle
    }

    // --- Project Management & Editor Actions ---
    fun openProject(projectId: String, onLoaded: () -> Unit = {}) {
        viewModelScope.launch {
            val loaded = projectRepo.getProject(projectId)
            if (loaded != null) {
                _activeProject.value = loaded
                onLoaded()
            }
        }
    }

    fun createQuickDesignProject(prompt: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val prefs = preferences.value
            val title = prompt.take(30).ifBlank { "New Design" }
            val aiUrl = visualEngine.buildPollinationsUrl(
                prompt.ifBlank { "Vibrant YouTube thumbnail background, dramatic lighting" },
                VideoOrientation.LANDSCAPE_16_9
            )
            val project = DrishyaProject(
                id = UUID.randomUUID().toString(),
                title = title,
                workflowType = WorkflowType.DESIGN,
                language = prefs.uiLanguage,
                orientation = VideoOrientation.LANDSCAPE_16_9,
                thumbnailConfig = ThumbnailConfig(
                    headlineText = title.uppercase(),
                    backgroundUrl = aiUrl,
                    accentColorHex = prefs.brandKit.accentColorHex,
                    fontName = prefs.brandKit.fontName
                )
            )
            projectRepo.saveProject(project)
            _activeProject.value = project
            onCreated(project.id)
        }
    }

    fun updateActiveProject(transform: (DrishyaProject) -> DrishyaProject) {
        val current = _activeProject.value ?: return
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        _activeProject.value = updated
        viewModelScope.launch { projectRepo.saveProject(updated) }
    }

    fun updateScene(sceneId: String, transform: (SceneItem) -> SceneItem) {
        updateActiveProject { proj ->
            val newScenes = proj.scenes.mapIndexed { idx, s ->
                val item = if (s.id == sceneId) transform(s) else s
                item.copy(index = idx)
            }
            proj.copy(scenes = recalculateStarts(newScenes))
        }
    }

    fun moveScene(fromIndex: Int, toIndex: Int) {
        updateActiveProject { proj ->
            if (fromIndex !in proj.scenes.indices || toIndex !in proj.scenes.indices) return@updateActiveProject proj
            val list = proj.scenes.toMutableList()
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            proj.copy(scenes = recalculateStarts(list.mapIndexed { idx, s -> s.copy(index = idx) }))
        }
    }

    fun addSceneAfter(index: Int) {
        updateActiveProject { proj ->
            val list = proj.scenes.toMutableList()
            val newScene = SceneItem(
                id = UUID.randomUUID().toString(),
                index = index + 1,
                narrationText = "New scene narration...",
                durationMs = 4000L,
                imagePrompt = "cinematic vibrant scene, ${proj.template.visualPromptSuffix}",
                visualUrl = visualEngine.buildPollinationsUrl(
                    "cinematic vibrant scene, ${proj.template.visualPromptSuffix}",
                    proj.orientation
                ),
                visualSource = VisualAssetSource.AI,
                transition = proj.template.defaultTransition
            )
            list.add((index + 1).coerceIn(0, list.size), newScene)
            proj.copy(scenes = recalculateStarts(list.mapIndexed { idx, s -> s.copy(index = idx) }))
        }
    }

    fun duplicateScene(sceneId: String) {
        updateActiveProject { proj ->
            val idx = proj.scenes.indexOfFirst { it.id == sceneId }
            if (idx < 0) return@updateActiveProject proj
            val list = proj.scenes.toMutableList()
            val copy = list[idx].copy(id = UUID.randomUUID().toString())
            list.add(idx + 1, copy)
            proj.copy(scenes = recalculateStarts(list.mapIndexed { i, s -> s.copy(index = i) }))
        }
    }

    fun deleteScene(sceneId: String) {
        updateActiveProject { proj ->
            if (proj.scenes.size <= 1) {
                showToast("At least one scene is required")
                return@updateActiveProject proj
            }
            val list = proj.scenes.filterNot { it.id == sceneId }
            proj.copy(scenes = recalculateStarts(list.mapIndexed { i, s -> s.copy(index = i) }))
        }
    }

    fun regenerateVoiceForScene(sceneId: String) {
        val proj = _activeProject.value ?: return
        val scene = proj.scenes.firstOrNull { it.id == sceneId } ?: return
        val key = preferences.value.geminiApiKey
        if (key.isBlank()) {
            showToast("Add Gemini API key in Profile to regenerate voice")
            return
        }
        viewModelScope.launch {
            _isBusyAction.value = true
            runCatching {
                val (wav, measured) = geminiEngine.generateTtsWav(
                    apiKey = key,
                    text = scene.narrationText,
                    voiceId = proj.voiceId,
                    speed = proj.voiceSpeed,
                    language = proj.language,
                    tone = proj.template.defaultVoiceTone
                )
                val pad = if (proj.naturalPausesEnabled) 400L else 0L
                updateScene(sceneId) {
                    it.copy(audioLocalPath = wav.absolutePath, durationMs = measured + pad, isRecordedVoice = false)
                }
                audioEngine.playAudioFile(wav.absolutePath)
                showToast("Voice regenerated")
            }.onFailure { e ->
                showToast(e.message ?: "Voice regeneration failed")
            }
            _isBusyAction.value = false
        }
    }

    fun regenerateAiImageForScene(sceneId: String) {
        val proj = _activeProject.value ?: return
        val scene = proj.scenes.firstOrNull { it.id == sceneId } ?: return
        viewModelScope.launch {
            _isBusyAction.value = true
            val prompt = if (proj.template == VideoTemplate.CARTOON_2D &&
                !scene.imagePrompt.contains("2D flat cartoon illustration", true)
            ) {
                "${scene.imagePrompt}, 2D flat cartoon illustration, consistent character and palette"
            } else scene.imagePrompt.ifBlank { scene.narrationText }
            val newUrl = visualEngine.buildPollinationsUrl(prompt, proj.orientation, Random.nextInt(1000, 999999))
            val cached = visualEngine.downloadAndCacheImage(newUrl)
            val newCand = VisualCandidate(
                url = newUrl,
                source = VisualAssetSource.AI,
                label = "Pollinations",
                localPath = cached?.absolutePath,
                providerName = "Pollinations AI",
                author = "Pollinations AI",
                license = "AI Generated (Free)"
            )
            updateScene(sceneId) {
                it.copy(
                    visualUrl = newUrl,
                    visualLocalPath = cached?.absolutePath,
                    visualSource = VisualAssetSource.AI,
                    visualProvider = "Pollinations AI",
                    visualAuthor = "Pollinations AI",
                    visualLicense = "AI Generated (Free)",
                    candidates = listOf(newCand) + it.candidates
                )
            }
            _isBusyAction.value = false
        }
    }

    fun assignUploadedVisualToScene(sceneId: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val destDir = File(getApplication<Application>().filesDir, "user_uploads").apply { mkdirs() }
            val outFile = File(destDir, "upload_${UUID.randomUUID().toString().take(8)}.jpg")
            runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                val cand = VisualCandidate(
                    url = outFile.absolutePath,
                    source = VisualAssetSource.UPLOAD,
                    label = "Upload",
                    localPath = outFile.absolutePath,
                    providerName = "User Upload",
                    author = preferences.value.userName.ifBlank { "Creator" },
                    license = "Personal Media"
                )
                updateScene(sceneId) {
                    it.copy(
                        visualLocalPath = outFile.absolutePath,
                        visualUrl = null,
                        visualSource = VisualAssetSource.UPLOAD,
                        visualProvider = "User Upload",
                        visualAuthor = preferences.value.userName.ifBlank { "Creator" },
                        visualLicense = "Personal Media",
                        candidates = listOf(cand) + it.candidates
                    )
                }
            }.onFailure {
                showToast("Could not load selected image")
            }
        }
    }

    fun searchStockForScene(sceneId: String, query: String) {
        val proj = _activeProject.value ?: return
        val prefs = preferences.value
        val rawQuery = query.trim()
        if (rawQuery.isBlank()) {
            showToast("Enter search keywords first")
            return
        }
        viewModelScope.launch {
            _isBusyAction.value = true
            val translated = geminiEngine.translateKeywordsToEnglish(prefs.geminiApiKey, listOf(rawQuery))
                .joinToString(" ")
                .ifBlank { rawQuery }
            val combined = visualEngine.searchAllEnabledStockSources(
                query = translated,
                orientation = proj.orientation,
                pexelsKey = prefs.pexelsApiKey,
                pixabayKey = prefs.pixabayApiKey,
                freeSources = prefs.freeSources
            )
            if (combined.isNotEmpty()) {
                updateScene(sceneId) { s ->
                    s.copy(candidates = combined + s.candidates.filter { it.source != VisualAssetSource.STOCK })
                }
                showToast("Found ${combined.size} free stock visuals")
            } else {
                showToast("No stock found for \"$translated\" — try AI tab (Pollinations)")
            }
            _isBusyAction.value = false
        }
    }

    // --- YouTube Tools & Thumbnails ---
    fun generateYouTubeMetadata() {
        val proj = _activeProject.value ?: return
        val key = preferences.value.geminiApiKey
        if (key.isBlank()) {
            showToast("Add your free Gemini API key in Profile")
            return
        }
        viewModelScope.launch {
            _isBusyAction.value = true
            runCatching {
                geminiEngine.generateYouTubeTools(key, proj)
            }.onSuccess { meta ->
                val credits = VisualMediaEngine.buildAttributionText(proj)
                val fullDesc = if (credits.isNotBlank() && !meta.description.contains("Visual Credits")) {
                    "${meta.description.trim()}\n\n$credits"
                } else meta.description
                updateActiveProject { it.copy(youtubeMetadata = meta.copy(description = fullDesc)) }
                showToast("YouTube titles, description & attribution generated")
            }.onFailure { e ->
                showToast(e.message ?: "YouTube tools failed")
            }
            _isBusyAction.value = false
        }
    }

    fun generateFourThumbnailOptions() {
        val proj = _activeProject.value ?: return
        val basePrompt = proj.thumbnailConfig.headlineText.ifBlank { proj.title }
        val stylePrompt = when (proj.thumbnailConfig.style) {
            ThumbnailStyle.BOLD -> "bold vibrant high-contrast youtube thumbnail background, dramatic neon rim lighting, no text"
            ThumbnailStyle.DOCUMENTARY -> "cinematic moody documentary photography background, 35mm film grain, no text"
            ThumbnailStyle.CARTOON -> "2D flat cartoon illustration background, colorful dynamic comic backdrop, no text"
            ThumbnailStyle.MINIMAL -> "clean minimalist aesthetic studio gradient photography background, no text"
        }
        val urls = (1..4).map { idx ->
            visualEngine.buildPollinationsUrl(
                "$basePrompt, $stylePrompt, variation $idx",
                VideoOrientation.LANDSCAPE_16_9,
                Random.nextInt(1000, 999999)
            )
        }
        updateActiveProject {
            it.copy(
                thumbnailConfig = it.thumbnailConfig.copy(
                    generatedOptionUrls = urls,
                    backgroundUrl = urls.first()
                )
            )
        }
        showToast("Generated 4 thumbnail backgrounds")
    }

    fun exportThumbnailPng(onSaved: (File) -> Unit) {
        val proj = _activeProject.value ?: return
        viewModelScope.launch {
            _isBusyAction.value = true
            runCatching {
                exportEngine.renderThumbnailPng(proj.thumbnailConfig, preferences.value.brandKit)
            }.onSuccess { file ->
                onSaved(file)
                showToast("Thumbnail PNG saved: ${file.name}")
            }.onFailure { e ->
                showToast(e.message ?: "Could not render PNG")
            }
            _isBusyAction.value = false
        }
    }

    // --- Export Pipeline ---
    fun startVideoExport(highQuality1080p: Boolean = false) {
        val proj = _activeProject.value ?: return
        activeExportJob?.cancel()
        activeExportJob = viewModelScope.launch {
            _exportState.value = ExportUiState.Exporting(0.02f, "Starting export...")
            runCatching {
                exportEngine.exportVideoProject(
                    project = proj,
                    brandKit = preferences.value.brandKit,
                    highQuality1080p = highQuality1080p
                ) { p, label ->
                    _exportState.value = ExportUiState.Exporting(p, label)
                }
            }.onSuccess { result ->
                updateActiveProject { it.copy(exportedVideoPath = result.videoFile.absolutePath) }
                _exportState.value = ExportUiState.Success(result)
            }.onFailure { e ->
                if (e is CancellationException) {
                    _exportState.value = ExportUiState.Idle
                } else {
                    _exportState.value = ExportUiState.Error(e.message ?: "Export failed")
                }
            }
        }
    }

    fun cancelExport() {
        activeExportJob?.cancel()
        _exportState.value = ExportUiState.Idle
    }

    fun resetExportState() {
        _exportState.value = ExportUiState.Idle
    }

    fun buildShareIntent(file: File, mimeType: String): Intent {
        val ctx = getApplication<Application>()
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    // --- Long to Shorts & Series Mode ---
    fun createShortsFromLongProject(project: DrishyaProject, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            _isBusyAction.value = true
            runCatching {
                val picks = geminiEngine.pickLongToShortsHighlights(
                    apiKey = preferences.value.geminiApiKey,
                    project = project,
                    shortCount = 3
                )
                var created = 0
                picks.forEach { (shortTitle, indices) ->
                    val shortScenes = indices.mapIndexed { i, origIdx ->
                        project.scenes[origIdx].copy(id = UUID.randomUUID().toString(), index = i)
                    }
                    val shortProj = project.copy(
                        id = UUID.randomUUID().toString(),
                        title = shortTitle,
                        orientation = VideoOrientation.PORTRAIT_9_16,
                        captionStyle = CaptionStyle.HORMOZI_BOLD,
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                        scenes = recalculateStarts(shortScenes)
                    )
                    projectRepo.saveProject(shortProj)
                    created++
                }
                created
            }.onSuccess { count ->
                showToast("Created $count Shorts in your Files!")
                onDone(count)
            }.onFailure { e ->
                showToast(e.message ?: "Could not auto-cut shorts")
            }
            _isBusyAction.value = false
        }
    }

    fun updateSeriesState(transform: (SeriesUiState) -> SeriesUiState) {
        _seriesState.update(transform)
    }

    fun generateSeriesQueue() {
        val s = _seriesState.value
        val key = preferences.value.geminiApiKey
        if (key.isBlank()) {
            showToast("Add your free Gemini API key in Profile")
            return
        }
        if (s.topic.isBlank()) {
            showToast("Enter a series topic first")
            return
        }
        viewModelScope.launch {
            _seriesState.update { it.copy(isGenerating = true, errorMessage = null) }
            runCatching {
                geminiEngine.generateSeriesScripts(
                    apiKey = key,
                    topic = s.topic,
                    episodeCount = s.episodeCount,
                    language = preferences.value.uiLanguage,
                    template = s.template
                )
            }.onSuccess { eps ->
                _seriesState.update { it.copy(isGenerating = false, episodes = eps) }
                showToast("Generated ${eps.size} episode scripts!")
            }.onFailure { e ->
                _seriesState.update { it.copy(isGenerating = false, errorMessage = e.message) }
            }
        }
    }

    // --- Playground ---
    fun updatePlayground(transform: (PlaygroundUiState) -> PlaygroundUiState) {
        _playgroundState.update(transform)
    }

    fun generatePlaygroundImage() {
        val cur = _playgroundState.value
        if (cur.prompt.isBlank()) {
            showToast("Enter an image prompt first")
            return
        }
        val fullPrompt = "${cur.prompt}, ${cur.styleHint} style, ultra-detailed"
        val url = visualEngine.buildPollinationsUrl(fullPrompt, cur.orientation, Random.nextInt(1000, 999999))
        _playgroundState.update {
            it.copy(generatedUrls = listOf(url to cur.prompt) + it.generatedUrls)
        }
    }

    // --- Files & Backup/Restore ---
    fun renameProject(id: String, newTitle: String) = viewModelScope.launch {
        projectRepo.renameProject(id, newTitle)
    }

    fun duplicateProject(id: String) = viewModelScope.launch {
        projectRepo.duplicateProject(id)
        showToast("Project duplicated")
    }

    fun deleteProject(id: String) = viewModelScope.launch {
        projectRepo.deleteProject(id)
        if (_activeProject.value?.id == id) _activeProject.value = null
        showToast("Project deleted")
    }

    fun exportAllBackupFile(onReady: (File) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = projectRepo.exportBackupJson()
                val dir = File(getApplication<Application>().filesDir, "backups").apply { mkdirs() }
                val file = File(dir, "drishya_backup_${System.currentTimeMillis() % 100000}.json")
                file.writeText(json)
                file
            }.onSuccess { file ->
                withContext(Dispatchers.Main) { onReady(file) }
            }.onFailure { e ->
                showToast("Backup failed: ${e.message}")
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val text = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() }
                    ?: throw Exception("Empty backup file")
                projectRepo.importBackupJson(text)
            }.onSuccess { count ->
                showToast("Restored $count projects!")
            }.onFailure { e ->
                showToast("Restore failed: ${e.message}")
            }
        }
    }

    private fun recalculateStarts(scenes: List<SceneItem>): List<SceneItem> {
        var cursor = 0L
        return scenes.map { s ->
            val out = s.copy(startMs = cursor)
            cursor += s.durationMs
            out
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stopPlayback()
        audioEngine.stopRecording()
    }
}
