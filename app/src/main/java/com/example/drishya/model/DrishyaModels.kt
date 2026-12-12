package com.example.drishya.model

enum class AppLanguage(val code: String, val nativeLabel: String, val englishName: String, val isDevanagari: Boolean) {
    ENGLISH("en", "English", "English", false),
    MARATHI("mr", "मराठी", "Marathi", true),
    HINDI("hi", "हिंदी", "Hindi", true);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class WorkflowType(val key: String) {
    SCRIPT_TO_VIDEO("script_to_video"),
    AUDIO_TO_VIDEO("audio_to_video"),
    VOICEOVER("voiceover"),
    DESIGN("design")
}

enum class VideoOrientation(val label: String, val ratioText: String, val width: Int, val height: Int) {
    PORTRAIT_9_16("Portrait", "9:16", 1080, 1920),
    LANDSCAPE_16_9("Landscape", "16:9", 1920, 1080)
}

enum class VisualSourceMode(val key: String, val labelEn: String) {
    STOCK_AND_AI("stock_ai", "Stock + AI visuals"),
    AI_ONLY("ai_only", "AI visuals only"),
    STOCK_ONLY("stock_only", "Stock visuals only"),
    UPLOAD_ONLY("upload_only", "My uploads")
}

enum class SceneSplitMode(val key: String, val labelEn: String) {
    SENTENCES("sentences", "sentences"),
    PARAGRAPHS("paragraphs", "paragraphs")
}

enum class CaptionStyle(
    val key: String,
    val label: String,
    val description: String
) {
    HORMOZI_BOLD("hormozi", "Hormozi bold", "Big punchy bold words with bright yellow highlight"),
    KARAOKE("karaoke", "Karaoke", "Smooth active word pill highlight"),
    MINIMAL("minimal", "Minimal", "Clean subtle subtitle at the bottom"),
    BOXED("boxed", "Boxed", "High-contrast dark box behind text"),
    NEON("neon", "Neon", "Vibrant glowing cyan/pink creator captions"),
    CLASSIC("classic", "Classic", "Traditional cinema white subtitle with shadow")
}

enum class TransitionType(val key: String, val label: String) {
    FADE("fade", "Fade"),
    SLIDE("slide", "Slide"),
    ZOOM("zoom", "Zoom"),
    CUT("cut", "Cut")
}

enum class SfxType(val key: String, val label: String) {
    NONE("none", "None"),
    WHOOSH("whoosh", "Whoosh"),
    POP("pop", "Pop"),
    CHIME("chime", "Chime"),
    IMPACT("impact", "Impact"),
    CLICK("click", "Click"),
    RISER("riser", "Riser")
}

enum class VisualAssetSource(val key: String) {
    AI("ai"),
    STOCK("stock"),
    UPLOAD("upload"),
    GRADIENT("gradient")
}

enum class VideoTemplate(
    val key: String,
    val titleEn: String,
    val titleMr: String,
    val titleHi: String,
    val subtitleEn: String,
    val visualPromptSuffix: String,
    val defaultCaptionStyle: CaptionStyle,
    val defaultTransition: TransitionType,
    val defaultMusicId: String,
    val defaultVoiceTone: String,
    val enableFilmGrain: Boolean = false,
    val enableLowerThird: Boolean = false,
    val enableFactBadge: Boolean = false,
    val accentHex: String = "#E0284F"
) {
    EXPLAINER(
        key = "explainer",
        titleEn = "Explainer",
        titleMr = "स्पष्टीकरण",
        titleHi = "एक्सप्लेनर",
        subtitleEn = "Clear visual breakdowns & crisp captions",
        visualPromptSuffix = "clean modern editorial illustration, sharp focus, high contrast, studio lighting",
        defaultCaptionStyle = CaptionStyle.KARAOKE,
        defaultTransition = TransitionType.FADE,
        defaultMusicId = "ambient_focus",
        defaultVoiceTone = "Clear, informative and engaging",
        accentHex = "#3B82F6"
    ),
    FACELESS_YOUTUBE(
        key = "faceless_youtube",
        titleEn = "Faceless YouTube",
        titleMr = "फेसलेस युट्यूब",
        titleHi = "फेसलेस यूट्यूब",
        subtitleEn = "Retention-focused hooks, dynamic B-roll",
        visualPromptSuffix = "cinematic dramatic lighting, ultra-detailed 4k youtube visual storytelling",
        defaultCaptionStyle = CaptionStyle.HORMOZI_BOLD,
        defaultTransition = TransitionType.ZOOM,
        defaultMusicId = "modern_pulse",
        defaultVoiceTone = "Energetic, confident YouTube narrator",
        accentHex = "#E0284F"
    ),
    MOTIVATIONAL(
        key = "motivational",
        titleEn = "Motivational",
        titleMr = "प्रेरणादायी",
        titleHi = "मोटिवेशनल",
        subtitleEn = "Epic golden visuals & inspiring music",
        visualPromptSuffix = "epic golden hour sunrise, inspiring cinematic photography, volumetric rays",
        defaultCaptionStyle = CaptionStyle.HORMOZI_BOLD,
        defaultTransition = TransitionType.FADE,
        defaultMusicId = "inspiring_rise",
        defaultVoiceTone = "Deep, warm and inspiring",
        accentHex = "#F59E0B"
    ),
    DOCUMENTARY(
        key = "documentary",
        titleEn = "Documentary",
        titleMr = "डॉक्युमेंटरी",
        titleHi = "डॉक्यूमेंट्री",
        subtitleEn = "Serious narration, film grain, lower-thirds",
        visualPromptSuffix = "cinematic documentary still, 35mm film photography, natural dramatic shadows",
        defaultCaptionStyle = CaptionStyle.CLASSIC,
        defaultTransition = TransitionType.FADE,
        defaultMusicId = "cinematic_deep",
        defaultVoiceTone = "Serious, authoritative documentary narrator",
        enableFilmGrain = true,
        enableLowerThird = true,
        accentHex = "#475569"
    ),
    FACTS(
        key = "facts",
        titleEn = "Facts",
        titleMr = "तथ्ये",
        titleHi = "तथ्य",
        subtitleEn = "Numbered cards, 'Did you know?', fast cuts",
        visualPromptSuffix = "vibrant eye-catching macro visual, high detail, vivid colors, dramatic background",
        defaultCaptionStyle = CaptionStyle.HORMOZI_BOLD,
        defaultTransition = TransitionType.SLIDE,
        defaultMusicId = "curious_plucks",
        defaultVoiceTone = "Fast-paced, curious and punchy",
        enableFactBadge = true,
        accentHex = "#EAB308"
    ),
    CARTOON_2D(
        key = "cartoon_2d",
        titleEn = "Cartoon 2D",
        titleMr = "कार्टून 2D",
        titleHi = "कार्टून 2D",
        subtitleEn = "Consistent flat 2D characters & bouncy cuts",
        visualPromptSuffix = "2D flat cartoon illustration, consistent character and palette, clean bold outlines, warm playful colors",
        defaultCaptionStyle = CaptionStyle.NEON,
        defaultTransition = TransitionType.ZOOM,
        defaultMusicId = "playful_bounce",
        defaultVoiceTone = "Playful, expressive and friendly storyteller",
        accentHex = "#EC4899"
    ),
    NEWS(
        key = "news",
        titleEn = "News",
        titleMr = "बातम्या",
        titleHi = "समाचार",
        subtitleEn = "Crisp headlines, studio pace & lower-thirds",
        visualPromptSuffix = "photojournalism broadcast style, crisp high definition news photography",
        defaultCaptionStyle = CaptionStyle.BOXED,
        defaultTransition = TransitionType.CUT,
        defaultMusicId = "news_bed",
        defaultVoiceTone = "Crisp, clear broadcast anchor",
        enableLowerThird = true,
        accentHex = "#DC2626"
    ),
    STORY(
        key = "story",
        titleEn = "Story",
        titleMr = "कथा",
        titleHi = "कहानी",
        subtitleEn = "Immersive storytelling & atmospheric art",
        visualPromptSuffix = "atmospheric digital painting, rich storybook lighting, expressive composition",
        defaultCaptionStyle = CaptionStyle.MINIMAL,
        defaultTransition = TransitionType.FADE,
        defaultMusicId = "story_warm",
        defaultVoiceTone = "Warm, expressive narrative voice",
        accentHex = "#8B5CF6"
    ),
    AD_PROMO(
        key = "ad_promo",
        titleEn = "Ad / Promo",
        titleMr = "जाहिरात",
        titleHi = "विज्ञापन",
        subtitleEn = "Bold hooks, vibrant CTA & energetic beats",
        visualPromptSuffix = "sleek commercial product photography, vibrant studio color backdrop, crisp reflections",
        defaultCaptionStyle = CaptionStyle.HORMOZI_BOLD,
        defaultTransition = TransitionType.SLIDE,
        defaultMusicId = "upbeat_promo",
        defaultVoiceTone = "Upbeat, persuasive commercial voice",
        accentHex = "#10B981"
    );

    fun localizedTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.MARATHI -> titleMr
        AppLanguage.HINDI -> titleHi
        AppLanguage.ENGLISH -> titleEn
    }

    companion object {
        fun fromKey(key: String?): VideoTemplate =
            entries.firstOrNull { it.key == key } ?: DOCUMENTARY
    }
}

data class VoiceOption(
    val id: String,
    val displayName: String,
    val gender: String, // "Male" or "Female"
    val tone: String,
    val suggestedLanguages: List<String> // "mr", "hi", "en"
)

object DrishyaVoices {
    val all: List<VoiceOption> = listOf(
        VoiceOption("Charon", "Charon (Deep Narrator)", "Male", "Informative & serious", listOf("mr", "hi", "en")),
        VoiceOption("Puck", "Puck (Upbeat Creator)", "Male", "Energetic & friendly", listOf("en", "hi", "mr")),
        VoiceOption("Fenrir", "Fenrir (Bold & Epic)", "Male", "Motivational & dramatic", listOf("en", "mr", "hi")),
        VoiceOption("Orus", "Orus (Firm Anchor)", "Male", "Clear news & explainer", listOf("mr", "hi", "en")),
        VoiceOption("Umbriel", "Umbriel (Warm Story)", "Male", "Calm storytelling", listOf("mr", "hi")),
        VoiceOption("Kore", "Kore (Firm Studio)", "Female", "Clear & professional", listOf("mr", "hi", "en")),
        VoiceOption("Aoede", "Aoede (Breezy & Warm)", "Female", "Natural & engaging", listOf("en", "mr", "hi")),
        VoiceOption("Leda", "Leda (Youthful)", "Female", "Fun facts & cartoon", listOf("hi", "mr", "en")),
        VoiceOption("Zephyr", "Zephyr (Bright Host)", "Female", "Bright & conversational", listOf("en", "hi")),
        VoiceOption("Despina", "Despina (Smooth)", "Female", "Soft documentary", listOf("mr", "hi", "en"))
    )

    fun byId(id: String): VoiceOption = all.firstOrNull { it.id == id } ?: all.first()
}

data class MusicTrack(
    val id: String,
    val title: String,
    val mood: String,
    val license: String = "CC0 / Synthesized",
    val bpm: Int = 96,
    val customUri: String? = null
)

object BundledMusicLibrary {
    val tracks: List<MusicTrack> = listOf(
        MusicTrack("none", "No Music", "Silent", "None", 0),
        MusicTrack("cinematic_deep", "Cinematic Horizon", "Documentary", "CC0 Built-in", 78),
        MusicTrack("inspiring_rise", "Golden Dawn", "Motivational", "CC0 Built-in", 96),
        MusicTrack("ambient_focus", "Clean Focus", "Explainer", "CC0 Built-in", 88),
        MusicTrack("curious_plucks", "Curious Spark", "Facts", "CC0 Built-in", 112),
        MusicTrack("playful_bounce", "Cartoon Hop", "Cartoon 2D", "CC0 Built-in", 120),
        MusicTrack("modern_pulse", "Creator Pulse", "Faceless YouTube", "CC0 Built-in", 108),
        MusicTrack("story_warm", "Evening Tale", "Story", "CC0 Built-in", 74),
        MusicTrack("news_bed", "Headline Pulse", "News", "CC0 Built-in", 116),
        MusicTrack("upbeat_promo", "Launch Energy", "Ad / Promo", "CC0 Built-in", 126)
    )

    fun byId(id: String): MusicTrack = tracks.firstOrNull { it.id == id } ?: tracks[1]
}

data class VisualCandidate(
    val url: String,
    val source: VisualAssetSource,
    val label: String = "",
    val localPath: String? = null,
    val providerName: String = "",
    val author: String = "",
    val license: String = "",
    val width: Int = 0,
    val height: Int = 0
)

data class SceneItem(
    val id: String,
    val index: Int,
    val narrationText: String,
    val startMs: Long = 0L,
    val durationMs: Long = 5000L,
    val visualKeywords: List<String> = emptyList(),
    val imagePrompt: String = "",
    val visualUrl: String? = null,
    val visualLocalPath: String? = null,
    val visualSource: VisualAssetSource = VisualAssetSource.AI,
    val visualProvider: String = "",
    val visualAuthor: String = "",
    val visualLicense: String = "",
    val gradientHex1: String = "#1E293B",
    val gradientHex2: String = "#E0284F",
    val mood: String = "engaging",
    val sfxType: SfxType = SfxType.WHOOSH,
    val audioLocalPath: String? = null,
    val isRecordedVoice: Boolean = false,
    val transition: TransitionType = TransitionType.FADE,
    val textOverlay: String = "",
    val kenBurnsEnabled: Boolean = true,
    val candidates: List<VisualCandidate> = emptyList()
)

data class YouTubeMetadata(
    val titleOptions: List<String> = emptyList(),
    val selectedTitle: String = "",
    val description: String = "",
    val tags: List<String> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val schedulingTips: String = ""
)

enum class ThumbnailStyle(val key: String, val label: String) {
    BOLD("bold", "Bold"),
    DOCUMENTARY("documentary", "Documentary"),
    CARTOON("cartoon", "Cartoon"),
    MINIMAL("minimal", "Minimal")
}

data class ThumbnailConfig(
    val headlineText: String = "",
    val badgeText: String = "",
    val style: ThumbnailStyle = ThumbnailStyle.BOLD,
    val backgroundUrl: String? = null,
    val backgroundLocalPath: String? = null,
    val textColorHex: String = "#FFFFFF",
    val accentColorHex: String = "#FFD60A",
    val fontName: String = "Poppins",
    val generatedOptionUrls: List<String> = emptyList()
)

data class BrandKit(
    val logoUri: String? = null,
    val primaryColorHex: String = "#E0284F",
    val accentColorHex: String = "#FFD60A",
    val fontName: String = "Poppins",
    val watermarkEnabled: Boolean = true
)

data class FreeSourcesConfig(
    val enableOpenverse: Boolean = true,
    val enableWikimedia: Boolean = true,
    val enableNasa: Boolean = true,
    val enableInternetArchive: Boolean = true,
    val enablePollinations: Boolean = true
)

data class UserPreferences(
    val userName: String = "",
    val avatarUri: String? = null,
    val hasCompletedOnboarding: Boolean = false,
    val uiLanguage: AppLanguage = AppLanguage.ENGLISH,
    val darkTheme: Boolean = false,
    val geminiApiKey: String = "",
    val geminiTextModel: String = com.example.drishya.engine.GeminiConfig.TEXT_MODEL,
    val geminiTtsModel: String = com.example.drishya.engine.GeminiConfig.TTS_MODEL,
    val pexelsApiKey: String = "",
    val pixabayApiKey: String = "",
    val defaultVoiceId: String = "Charon",
    val voiceSpeed: Float = 1.0f,
    val brandKit: BrandKit = BrandKit(),
    val freeSources: FreeSourcesConfig = FreeSourcesConfig()
)

data class DrishyaProject(
    val id: String,
    val title: String,
    val workflowType: WorkflowType,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val language: AppLanguage = AppLanguage.ENGLISH,
    val template: VideoTemplate = VideoTemplate.DOCUMENTARY,
    val orientation: VideoOrientation = VideoOrientation.PORTRAIT_9_16,
    val visualSourceMode: VisualSourceMode = VisualSourceMode.STOCK_AND_AI,
    val voiceId: String = "Charon",
    val voiceSpeed: Float = 1.0f,
    val captionStyle: CaptionStyle = CaptionStyle.HORMOZI_BOLD,
    val captionFont: String = "Poppins",
    val captionColorHex: String = "#FFFFFF",
    val captionHighlightHex: String = "#FFD60A",
    val captionSizeSp: Float = 22f,
    val captionPositionY: Float = 0.78f, // 0.2 top, 0.5 mid, 0.78 bottom
    val highlightSpokenWords: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val freeMusicEnabled: Boolean = true,
    val naturalPausesEnabled: Boolean = true,
    val musicTrackId: String = "cinematic_deep",
    val customMusicUri: String? = null,
    val musicVolume: Float = 0.22f,
    val autoDucking: Boolean = true,
    val filmGrainEnabled: Boolean = false,
    val watermarkEnabled: Boolean = true,
    val rawScript: String = "",
    val hookText: String = "",
    val originalAudioPath: String? = null,
    val originalAudioDurationMs: Long = 0L,
    val replaceOriginalWithAiVoice: Boolean = false,
    val scenes: List<SceneItem> = emptyList(),
    val youtubeMetadata: YouTubeMetadata = YouTubeMetadata(),
    val thumbnailConfig: ThumbnailConfig = ThumbnailConfig(),
    val exportedVideoPath: String? = null
) {
    val totalDurationMs: Long
        get() = if (workflowType == WorkflowType.AUDIO_TO_VIDEO && !replaceOriginalWithAiVoice && originalAudioDurationMs > 0L) {
            maxOf(originalAudioDurationMs, scenes.sumOf { it.durationMs })
        } else {
            scenes.sumOf { it.durationMs }.coerceAtLeast(1000L)
        }

    val coverVisualUrl: String?
        get() = scenes.firstOrNull { !it.visualLocalPath.isNullOrBlank() || !it.visualUrl.isNullOrBlank() }
            ?.let { it.visualLocalPath ?: it.visualUrl }
}
