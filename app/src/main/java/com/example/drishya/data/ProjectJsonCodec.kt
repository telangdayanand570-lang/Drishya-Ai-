package com.example.drishya.data

import com.example.drishya.model.*
import org.json.JSONArray
import org.json.JSONObject

object ProjectJsonCodec {

    fun toJson(project: DrishyaProject): String {
        val obj = JSONObject()
        obj.put("id", project.id)
        obj.put("title", project.title)
        obj.put("workflowType", project.workflowType.key)
        obj.put("createdAt", project.createdAt)
        obj.put("updatedAt", project.updatedAt)
        obj.put("language", project.language.code)
        obj.put("template", project.template.key)
        obj.put("orientation", project.orientation.name)
        obj.put("visualSourceMode", project.visualSourceMode.key)
        obj.put("voiceId", project.voiceId)
        obj.put("voiceSpeed", project.voiceSpeed.toDouble())
        obj.put("captionStyle", project.captionStyle.key)
        obj.put("captionFont", project.captionFont)
        obj.put("captionColorHex", project.captionColorHex)
        obj.put("captionHighlightHex", project.captionHighlightHex)
        obj.put("captionSizeSp", project.captionSizeSp.toDouble())
        obj.put("captionPositionY", project.captionPositionY.toDouble())
        obj.put("highlightSpokenWords", project.highlightSpokenWords)
        obj.put("soundEffectsEnabled", project.soundEffectsEnabled)
        obj.put("freeMusicEnabled", project.freeMusicEnabled)
        obj.put("naturalPausesEnabled", project.naturalPausesEnabled)
        obj.put("musicTrackId", project.musicTrackId)
        obj.put("customMusicUri", project.customMusicUri ?: "")
        obj.put("musicVolume", project.musicVolume.toDouble())
        obj.put("autoDucking", project.autoDucking)
        obj.put("filmGrainEnabled", project.filmGrainEnabled)
        obj.put("watermarkEnabled", project.watermarkEnabled)
        obj.put("rawScript", project.rawScript)
        obj.put("hookText", project.hookText)
        obj.put("originalAudioPath", project.originalAudioPath ?: "")
        obj.put("originalAudioDurationMs", project.originalAudioDurationMs)
        obj.put("replaceOriginalWithAiVoice", project.replaceOriginalWithAiVoice)
        obj.put("exportedVideoPath", project.exportedVideoPath ?: "")

        val scenesArr = JSONArray()
        project.scenes.forEach { scene ->
            val s = JSONObject()
            s.put("id", scene.id)
            s.put("index", scene.index)
            s.put("narrationText", scene.narrationText)
            s.put("startMs", scene.startMs)
            s.put("durationMs", scene.durationMs)
            s.put("visualKeywords", JSONArray(scene.visualKeywords))
            s.put("imagePrompt", scene.imagePrompt)
            s.put("visualUrl", scene.visualUrl ?: "")
            s.put("visualLocalPath", scene.visualLocalPath ?: "")
            s.put("visualSource", scene.visualSource.key)
            s.put("visualProvider", scene.visualProvider)
            s.put("visualAuthor", scene.visualAuthor)
            s.put("visualLicense", scene.visualLicense)
            s.put("gradientHex1", scene.gradientHex1)
            s.put("gradientHex2", scene.gradientHex2)
            s.put("mood", scene.mood)
            s.put("sfxType", scene.sfxType.key)
            s.put("audioLocalPath", scene.audioLocalPath ?: "")
            s.put("isRecordedVoice", scene.isRecordedVoice)
            s.put("transition", scene.transition.key)
            s.put("textOverlay", scene.textOverlay)
            s.put("kenBurnsEnabled", scene.kenBurnsEnabled)
            val candArr = JSONArray()
            scene.candidates.forEach { c ->
                candArr.put(
                    JSONObject()
                        .put("url", c.url)
                        .put("source", c.source.key)
                        .put("label", c.label)
                        .put("localPath", c.localPath ?: "")
                        .put("providerName", c.providerName)
                        .put("author", c.author)
                        .put("license", c.license)
                        .put("width", c.width)
                        .put("height", c.height)
                )
            }
            s.put("candidates", candArr)
            scenesArr.put(s)
        }
        obj.put("scenes", scenesArr)

        val yt = JSONObject()
        yt.put("titleOptions", JSONArray(project.youtubeMetadata.titleOptions))
        yt.put("selectedTitle", project.youtubeMetadata.selectedTitle)
        yt.put("description", project.youtubeMetadata.description)
        yt.put("tags", JSONArray(project.youtubeMetadata.tags))
        yt.put("hashtags", JSONArray(project.youtubeMetadata.hashtags))
        yt.put("schedulingTips", project.youtubeMetadata.schedulingTips)
        obj.put("youtubeMetadata", yt)

        val thumb = JSONObject()
        thumb.put("headlineText", project.thumbnailConfig.headlineText)
        thumb.put("badgeText", project.thumbnailConfig.badgeText)
        thumb.put("style", project.thumbnailConfig.style.key)
        thumb.put("backgroundUrl", project.thumbnailConfig.backgroundUrl ?: "")
        thumb.put("backgroundLocalPath", project.thumbnailConfig.backgroundLocalPath ?: "")
        thumb.put("textColorHex", project.thumbnailConfig.textColorHex)
        thumb.put("accentColorHex", project.thumbnailConfig.accentColorHex)
        thumb.put("fontName", project.thumbnailConfig.fontName)
        thumb.put("generatedOptionUrls", JSONArray(project.thumbnailConfig.generatedOptionUrls))
        obj.put("thumbnailConfig", thumb)

        return obj.toString()
    }

    fun fromJson(jsonStr: String): DrishyaProject {
        val obj = JSONObject(jsonStr)
        val scenes = mutableListOf<SceneItem>()
        val scenesArr = obj.optJSONArray("scenes") ?: JSONArray()
        for (i in 0 until scenesArr.length()) {
            val s = scenesArr.getJSONObject(i)
            val kwArr = s.optJSONArray("visualKeywords") ?: JSONArray()
            val keywords = List(kwArr.length()) { idx -> kwArr.optString(idx) }.filter { it.isNotBlank() }
            val candArr = s.optJSONArray("candidates") ?: JSONArray()
            val candidates = mutableListOf<VisualCandidate>()
            for (j in 0 until candArr.length()) {
                val c = candArr.getJSONObject(j)
                candidates.add(
                    VisualCandidate(
                        url = c.optString("url"),
                        source = VisualAssetSource.entries.firstOrNull { it.key == c.optString("source") } ?: VisualAssetSource.AI,
                        label = c.optString("label"),
                        localPath = c.optString("localPath").ifBlank { null },
                        providerName = c.optString("providerName"),
                        author = c.optString("author"),
                        license = c.optString("license"),
                        width = c.optInt("width", 0),
                        height = c.optInt("height", 0)
                    )
                )
            }
            scenes.add(
                SceneItem(
                    id = s.optString("id"),
                    index = s.optInt("index", i),
                    narrationText = s.optString("narrationText"),
                    startMs = s.optLong("startMs", 0L),
                    durationMs = s.optLong("durationMs", 5000L),
                    visualKeywords = keywords,
                    imagePrompt = s.optString("imagePrompt"),
                    visualUrl = s.optString("visualUrl").ifBlank { null },
                    visualLocalPath = s.optString("visualLocalPath").ifBlank { null },
                    visualSource = VisualAssetSource.entries.firstOrNull { it.key == s.optString("visualSource") } ?: VisualAssetSource.AI,
                    visualProvider = s.optString("visualProvider"),
                    visualAuthor = s.optString("visualAuthor"),
                    visualLicense = s.optString("visualLicense"),
                    gradientHex1 = s.optString("gradientHex1", "#1E293B"),
                    gradientHex2 = s.optString("gradientHex2", "#E0284F"),
                    mood = s.optString("mood", "engaging"),
                    sfxType = SfxType.entries.firstOrNull { it.key == s.optString("sfxType") } ?: SfxType.WHOOSH,
                    audioLocalPath = s.optString("audioLocalPath").ifBlank { null },
                    isRecordedVoice = s.optBoolean("isRecordedVoice", false),
                    transition = TransitionType.entries.firstOrNull { it.key == s.optString("transition") } ?: TransitionType.FADE,
                    textOverlay = s.optString("textOverlay"),
                    kenBurnsEnabled = s.optBoolean("kenBurnsEnabled", true),
                    candidates = candidates
                )
            )
        }

        val ytObj = obj.optJSONObject("youtubeMetadata")
        val ytMeta = if (ytObj != null) {
            YouTubeMetadata(
                titleOptions = jsonArrayToList(ytObj.optJSONArray("titleOptions")),
                selectedTitle = ytObj.optString("selectedTitle"),
                description = ytObj.optString("description"),
                tags = jsonArrayToList(ytObj.optJSONArray("tags")),
                hashtags = jsonArrayToList(ytObj.optJSONArray("hashtags")),
                schedulingTips = ytObj.optString("schedulingTips")
            )
        } else YouTubeMetadata()

        val thObj = obj.optJSONObject("thumbnailConfig")
        val thumbConfig = if (thObj != null) {
            ThumbnailConfig(
                headlineText = thObj.optString("headlineText"),
                badgeText = thObj.optString("badgeText"),
                style = ThumbnailStyle.entries.firstOrNull { it.key == thObj.optString("style") } ?: ThumbnailStyle.BOLD,
                backgroundUrl = thObj.optString("backgroundUrl").ifBlank { null },
                backgroundLocalPath = thObj.optString("backgroundLocalPath").ifBlank { null },
                textColorHex = thObj.optString("textColorHex", "#FFFFFF"),
                accentColorHex = thObj.optString("accentColorHex", "#FFD60A"),
                fontName = thObj.optString("fontName", "Poppins"),
                generatedOptionUrls = jsonArrayToList(thObj.optJSONArray("generatedOptionUrls"))
            )
        } else ThumbnailConfig()

        return DrishyaProject(
            id = obj.optString("id"),
            title = obj.optString("title", "Untitled Project"),
            workflowType = WorkflowType.entries.firstOrNull { it.key == obj.optString("workflowType") } ?: WorkflowType.SCRIPT_TO_VIDEO,
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            language = AppLanguage.fromCode(obj.optString("language")),
            template = VideoTemplate.fromKey(obj.optString("template")),
            orientation = VideoOrientation.entries.firstOrNull { it.name == obj.optString("orientation") } ?: VideoOrientation.PORTRAIT_9_16,
            visualSourceMode = VisualSourceMode.entries.firstOrNull { it.key == obj.optString("visualSourceMode") } ?: VisualSourceMode.STOCK_AND_AI,
            voiceId = obj.optString("voiceId", "Charon"),
            voiceSpeed = obj.optDouble("voiceSpeed", 1.0).toFloat(),
            captionStyle = CaptionStyle.entries.firstOrNull { it.key == obj.optString("captionStyle") } ?: CaptionStyle.HORMOZI_BOLD,
            captionFont = obj.optString("captionFont", "Poppins"),
            captionColorHex = obj.optString("captionColorHex", "#FFFFFF"),
            captionHighlightHex = obj.optString("captionHighlightHex", "#FFD60A"),
            captionSizeSp = obj.optDouble("captionSizeSp", 22.0).toFloat(),
            captionPositionY = obj.optDouble("captionPositionY", 0.78).toFloat(),
            highlightSpokenWords = obj.optBoolean("highlightSpokenWords", true),
            soundEffectsEnabled = obj.optBoolean("soundEffectsEnabled", true),
            freeMusicEnabled = obj.optBoolean("freeMusicEnabled", true),
            naturalPausesEnabled = obj.optBoolean("naturalPausesEnabled", true),
            musicTrackId = obj.optString("musicTrackId", "cinematic_deep"),
            customMusicUri = obj.optString("customMusicUri").ifBlank { null },
            musicVolume = obj.optDouble("musicVolume", 0.22).toFloat(),
            autoDucking = obj.optBoolean("autoDucking", true),
            filmGrainEnabled = obj.optBoolean("filmGrainEnabled", false),
            watermarkEnabled = obj.optBoolean("watermarkEnabled", true),
            rawScript = obj.optString("rawScript"),
            hookText = obj.optString("hookText"),
            originalAudioPath = obj.optString("originalAudioPath").ifBlank { null },
            originalAudioDurationMs = obj.optLong("originalAudioDurationMs", 0L),
            replaceOriginalWithAiVoice = obj.optBoolean("replaceOriginalWithAiVoice", false),
            scenes = scenes,
            youtubeMetadata = ytMeta,
            thumbnailConfig = thumbConfig,
            exportedVideoPath = obj.optString("exportedVideoPath").ifBlank { null }
        )
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
    }
}
