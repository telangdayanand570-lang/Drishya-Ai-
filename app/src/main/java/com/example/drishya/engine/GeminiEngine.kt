package com.example.drishya.engine

import android.content.Context
import android.util.Base64
import com.example.drishya.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

class MissingApiKeyException(val provider: String) : Exception("Missing $provider API key")
class RateLimitException(message: String) : Exception(message)

data class TranscriptSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

class GeminiEngine(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val ttsCacheDir: File by lazy {
        File(context.filesDir, "tts_cache").apply { mkdirs() }
    }

    suspend fun extractArticleFromUrl(url: String): String = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim().let {
            if (!it.startsWith("http://") && !it.startsWith("https://")) "https://$it" else it
        }
        val req = Request.Builder()
            .url(cleanUrl)
            .header("User-Agent", "Mozilla/5.0 (Android 14; Mobile) Drishya/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("Could not fetch URL (HTTP ${resp.code})")
            val html = resp.body?.string().orEmpty()
            val stripped = html
                .replace(Regex("(?is)<(script|style|nav|footer|header|aside|noscript)[^>]*>.*?</\\1>"), " ")
                .replace(Regex("(?i)<br\\s*/?>"), "\n")
                .replace(Regex("(?i)</p>"), "\n\n")
                .replace(Regex("<[^>]+>"), " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace(Regex("[ \\t]+"), " ")
                .replace(Regex("\\n{3,}"), "\n\n")
                .trim()
            if (stripped.length < 40) throw Exception("No readable article text found at that URL.")
            stripped.take(4800)
        }
    }

    suspend fun editScriptWithAi(
        apiKey: String,
        script: String,
        action: String, // "rewrite", "expand", "shorten", "translate_mr", "translate_hi", "translate_en"
        targetWords: Int,
        language: AppLanguage,
        template: VideoTemplate
    ): String {
        requireKey(apiKey)
        val instruction = when (action) {
            "rewrite" -> "Rewrite this script to be sharper, more engaging, and spoken-word friendly in ${language.englishName} matching a ${template.titleEn} tone."
            "expand" -> "Expand this script naturally to approximately $targetWords words in ${language.englishName} with rich storytelling, clear pacing, and a ${template.titleEn} tone. Keep it natural for voiceover."
            "shorten" -> "Condense this script to approximately ${maxOf(80, targetWords)} words in ${language.englishName} keeping the strongest ideas and punchy flow."
            "translate_mr" -> "Translate and culturally adapt this script into natural, conversational Marathi (Devanagari script) suitable for video voiceover."
            "translate_hi" -> "Translate and culturally adapt this script into natural, conversational Hindi (Devanagari script) suitable for video voiceover."
            "translate_en" -> "Translate and polish this script into natural, engaging spoken English suitable for video voiceover."
            else -> "Improve this script for spoken video narration in ${language.englishName}."
        }
        val prompt = """
            $instruction
            Return ONLY the final script text without markdown headings, scene labels, or bullet symbols.
            
            Input script:
            $script
        """.trimIndent()
        return callGeminiText(apiKey, prompt)
    }

    suspend fun generateHook(
        apiKey: String,
        script: String,
        language: AppLanguage,
        template: VideoTemplate
    ): String {
        requireKey(apiKey)
        val prompt = """
            Write ONE irresistible first-3-seconds spoken video hook (10 to 18 words max) in ${language.englishName} for a ${template.titleEn} video based on this script.
            Return ONLY the hook sentence, no quotes, no preamble.
            
            Script:
            ${script.take(1500)}
        """.trimIndent()
        return callGeminiText(apiKey, prompt).trim().trim('"')
    }

    suspend fun splitScriptIntoScenes(
        apiKey: String,
        script: String,
        splitMode: SceneSplitMode,
        template: VideoTemplate,
        language: AppLanguage,
        hookText: String = ""
    ): List<SceneItem> {
        requireKey(apiKey)
        val fullText = if (hookText.isNotBlank() && !script.startsWith(hookText.take(20))) {
            "$hookText\n$script"
        } else script

        val cartoonRule = if (template == VideoTemplate.CARTOON_2D) {
            "CRITICAL: Every imagePrompt MUST include the exact phrase '2D flat cartoon illustration, consistent character and palette'."
        } else {
            "Every imagePrompt should incorporate the visual mood: '${template.visualPromptSuffix}'."
        }

        val prompt = """
            You are an expert AI video director. Split the following ${language.englishName} narration script into video scenes grouped by ${splitMode.labelEn} (between 4 and 18 scenes depending on length).
            Keep the exact narration language (${language.englishName}) for narrationText.
            Write visualKeywords and imagePrompt in English for stock and AI image search.
            $cartoonRule
            For each scene return JSON with keys:
            - narrationText (string)
            - visualKeywords (array of 2-3 short English search keywords)
            - imagePrompt (detailed English visual prompt)
            - mood (one word: cinematic, energetic, calm, serious, curious, playful, inspiring)
            - sfxType (one of: whoosh, pop, chime, impact, click, riser, none)
            
            Return ONLY a valid JSON array of objects, no markdown fences.
            
            Script:
            $fullText
        """.trimIndent()

        val raw = callGeminiText(apiKey, prompt, expectJson = true)
        return parseScenesJson(raw, template)
    }

    suspend fun transcribeAudioChunked(
        apiKey: String,
        audioFile: File,
        mimeType: String,
        languageOverride: AppLanguage?, // null = auto-detect
        onChunkProgress: (Float) -> Unit
    ): List<TranscriptSegment> = withContext(Dispatchers.IO) {
        requireKey(apiKey)
        val bytes = audioFile.readBytes()
        // Split into ~4.5 MB chunks (~4-5 minutes of M4A/MP3) if large
        val maxChunkBytes = 4_500_000
        val chunks = if (bytes.size <= maxChunkBytes) {
            listOf(bytes)
        } else {
            bytes.toList().chunked(maxChunkBytes).map { it.toByteArray() }
        }

        val allSegments = mutableListOf<TranscriptSegment>()
        var timeOffsetMs = 0L
        val langHint = languageOverride?.englishName ?: "the original spoken language (auto-detect Marathi, Hindi, English, or any language)"

        chunks.forEachIndexed { idx, chunkBytes ->
            val b64 = Base64.encodeToString(chunkBytes, Base64.NO_WRAP)
            val prompt = """
                Transcribe this audio accurately in $langHint with timestamps.
                Return ONLY a valid JSON array of objects with:
                - startMs (integer milliseconds from start of this clip)
                - endMs (integer milliseconds from start of this clip)
                - text (transcribed spoken text in the spoken script/language)
                Split into natural 4 to 8 second caption/scene segments. No markdown fences.
            """.trimIndent()

            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().apply {
                        put(JSONObject().put("text", prompt))
                        put(JSONObject().put("inlineData", JSONObject().apply {
                            put("mimeType", mimeType)
                            put("data", b64)
                        }))
                    })
                ))
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.2)
                })
            }

            val responseText = executeGeminiWithRetry(
                url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey",
                bodyJson = bodyJson
            )
            val parsed = parseTranscriptSegments(responseText, timeOffsetMs)
            allSegments.addAll(parsed)
            val lastEnd = parsed.maxOfOrNull { it.endMs } ?: (timeOffsetMs + 30_000L)
            timeOffsetMs = lastEnd
            onChunkProgress((idx + 1).toFloat() / chunks.size.toFloat())
        }
        allSegments
    }

    suspend fun alignTranscriptToScenes(
        apiKey: String,
        editedTranscript: String,
        segments: List<TranscriptSegment>,
        totalDurationMs: Long,
        template: VideoTemplate,
        language: AppLanguage
    ): List<SceneItem> {
        requireKey(apiKey)
        val segSummary = segments.joinToString("\n") { "[${it.startMs}-${it.endMs}ms] ${it.text}" }
        val cartoonRule = if (template == VideoTemplate.CARTOON_2D) {
            "CRITICAL: Every imagePrompt MUST include '2D flat cartoon illustration, consistent character and palette'."
        } else {
            "Match style: '${template.visualPromptSuffix}'."
        }
        val prompt = """
            You are creating scenes aligned to an existing audio recording of total duration ${totalDurationMs}ms.
            Use the user's edited transcript text for accurate captions, aligned to the original audio timestamps below.
            $cartoonRule
            Return ONLY a JSON array of scene objects covering 0 to ${totalDurationMs}ms:
            - startMs (integer)
            - durationMs (integer, >= 2000)
            - narrationText (the exact corrected spoken text for this timeframe in ${language.englishName})
            - visualKeywords (array of 2-3 English search keywords)
            - imagePrompt (detailed English image prompt)
            - mood (one word)
            - sfxType (whoosh, pop, chime, impact, click, riser, none)
            
            User's corrected transcript:
            $editedTranscript
            
            Original timestamp reference:
            ${segSummary.take(4000)}
        """.trimIndent()

        val raw = callGeminiText(apiKey, prompt, expectJson = true)
        val parsed = parseScenesJson(raw, template)
        return if (parsed.isNotEmpty()) {
            // Normalize startMs/durationMs to match total audio duration cleanly
            val totalParsed = parsed.sumOf { it.durationMs }.coerceAtLeast(1000L)
            val scale = if (totalDurationMs > 0L) totalDurationMs.toDouble() / totalParsed.toDouble() else 1.0
            var cursor = 0L
            parsed.mapIndexed { idx, s ->
                val dur = (s.durationMs * scale).toLong().coerceAtLeast(1500L)
                val out = s.copy(index = idx, startMs = cursor, durationMs = dur)
                cursor += dur
                out
            }
        } else {
            buildFallbackScenesFromText(editedTranscript, totalDurationMs, template)
        }
    }

    suspend fun generateTtsWav(
        apiKey: String,
        text: String,
        voiceId: String,
        speed: Float,
        language: AppLanguage,
        tone: String = ""
    ): Pair<File, Long> = withContext(Dispatchers.IO) {
        requireKey(apiKey)
        val hash = sha256("$voiceId|$speed|${language.code}|$text")
        val cachedFile = File(ttsCacheDir, "tts_$hash.wav")
        if (cachedFile.exists() && cachedFile.length() > 44) {
            val durMs = estimateWavDurationMs(cachedFile)
            return@withContext cachedFile to durMs
        }

        val paceHint = when {
            speed < 0.85f -> "Speak slowly and clearly"
            speed > 1.15f -> "Speak briskly and energetically"
            else -> "Speak at a natural pace"
        }
        val ttsPrompt = if (tone.isNotBlank()) {
            "$paceHint in a $tone voice (${language.englishName}): $text"
        } else {
            "$paceHint in ${language.englishName}: $text"
        }

        val bodyJson = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", ttsPrompt)))
            ))
            put("generationConfig", JSONObject().apply {
                put("responseModalities", JSONArray().put("AUDIO"))
                put("speechConfig", JSONObject().put(
                    "voiceConfig", JSONObject().put(
                        "prebuiltVoiceConfig", JSONObject().put("voiceName", voiceId)
                    )
                ))
            })
        }

        val respObj = executeGeminiRawJsonWithRetry(
            url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent?key=$apiKey",
            bodyJson = bodyJson
        )
        val candidates = respObj.optJSONArray("candidates")
        val parts = candidates?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
        var audioBase64: String? = null
        var mime = "audio/L16;rate=24000"
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val inline = parts.optJSONObject(i)?.optJSONObject("inlineData")
                if (inline != null && inline.has("data")) {
                    audioBase64 = inline.optString("data")
                    mime = inline.optString("mimeType", mime)
                    break
                }
            }
        }
        if (audioBase64.isNullOrBlank()) {
            throw Exception("Gemini TTS did not return audio data. Try a shorter line or retry.")
        }

        val rawBytes = Base64.decode(audioBase64, Base64.DEFAULT)
        if (mime.contains("wav", ignoreCase = true) || (rawBytes.size > 4 && String(rawBytes, 0, 4) == "RIFF")) {
            cachedFile.writeBytes(rawBytes)
        } else {
            val sampleRate = Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24000
            writePcm16MonoToWav(rawBytes, sampleRate, cachedFile)
        }
        val durationMs = estimateWavDurationMs(cachedFile)
        cachedFile to durationMs
    }

    suspend fun generateYouTubeTools(
        apiKey: String,
        project: DrishyaProject
    ): YouTubeMetadata {
        requireKey(apiKey)
        val scriptPreview = project.scenes.joinToString(" ") { it.narrationText }.ifBlank { project.rawScript }.take(2500)
        val prompt = """
            Generate YouTube publishing metadata in ${project.language.englishName} for this ${project.template.titleEn} video (${project.orientation.ratioText}).
            Return ONLY valid JSON with:
            - titleOptions: array of 5 high-CTR YouTube titles
            - description: well-structured SEO description with timestamps/CTA
            - tags: array of 12 SEO keywords
            - hashtags: array of 6 relevant hashtags starting with #
            - schedulingTips: concise practical recommendation for best posting times (IST/local) and audience strategy for ${project.language.englishName} viewers, explicitly noting these are suggestions.
            
            Script:
            $scriptPreview
        """.trimIndent()
        val raw = callGeminiText(apiKey, prompt, expectJson = true)
        val obj = JSONObject(stripCodeFences(raw))
        val titles = jsonArrayStrings(obj.optJSONArray("titleOptions"))
        return YouTubeMetadata(
            titleOptions = titles,
            selectedTitle = titles.firstOrNull() ?: project.title,
            description = obj.optString("description"),
            tags = jsonArrayStrings(obj.optJSONArray("tags")),
            hashtags = jsonArrayStrings(obj.optJSONArray("hashtags")),
            schedulingTips = obj.optString("schedulingTips")
        )
    }

    suspend fun translateKeywordsToEnglish(
        apiKey: String,
        keywords: List<String>
    ): List<String> {
        val raw = keywords.map { it.trim() }.filter { it.isNotBlank() }
        if (raw.isEmpty()) return emptyList()
        val hasNonAscii = raw.any { kw -> kw.any { ch -> ch.code > 127 } }
        if (!hasNonAscii || apiKey.isBlank()) return raw
        return runCatching {
            val prompt = """
                Translate these Marathi/Hindi/non-English stock media search keywords into 2-3 short, literal English search keywords.
                Return ONLY a comma-separated list of 2-3 English phrases, nothing else.
                Keywords: ${raw.joinToString(", ")}
            """.trimIndent()
            val translated = callGeminiText(apiKey, prompt)
            translated.split(",", "\n")
                .map { it.trim().trim('"', '\'', '.', '-') }
                .filter { it.isNotBlank() }
                .take(3)
                .ifEmpty { raw }
        }.getOrDefault(raw)
    }

    suspend fun generateSeriesScripts(
        apiKey: String,
        topic: String,
        episodeCount: Int,
        language: AppLanguage,
        template: VideoTemplate
    ): List<Pair<String, String>> {
        requireKey(apiKey)
        val count = episodeCount.coerceIn(2, 10)
        val prompt = """
            Create a $count-episode video series in ${language.englishName} about "$topic" in the ${template.titleEn} style.
            Each episode should have a catchy title and a complete ready-to-narrate script (~180-240 words each).
            Return ONLY a valid JSON array of objects with keys: "title" and "script". No markdown fences.
        """.trimIndent()
        val raw = callGeminiText(apiKey, prompt, expectJson = true)
        val arr = JSONArray(stripCodeFences(raw))
        val out = mutableListOf<Pair<String, String>>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val t = o.optString("title").ifBlank { "$topic - Ep ${i + 1}" }
            val s = o.optString("script")
            if (s.isNotBlank()) out.add(t to s)
        }
        return out
    }

    suspend fun pickLongToShortsHighlights(
        apiKey: String,
        project: DrishyaProject,
        shortCount: Int = 3
    ): List<Pair<String, List<Int>>> {
        if (apiKey.isBlank() || project.scenes.size <= 3) {
            // Smart local fallback grouping scenes into 2-3 punchy shorts
            val chunkSize = maxOf(2, project.scenes.size / shortCount.coerceAtLeast(1))
            return project.scenes.indices.chunked(chunkSize).take(3).mapIndexed { idx, indices ->
                "${project.title} — Short #${idx + 1}" to indices
            }
        }
        val summary = project.scenes.mapIndexed { idx, s ->
            "[$idx] (${s.durationMs / 1000}s): ${s.narrationText}"
        }.joinToString("\n")
        val prompt = """
            Pick $shortCount standalone viral YouTube Shorts highlights from these numbered video scenes.
            Each short should group 2 to 5 contiguous scene indices with a catchy title in ${project.language.englishName}.
            Return ONLY a valid JSON array of objects with keys: "title" (string) and "sceneIndices" (array of integers).
            
            Scenes:
            $summary
        """.trimIndent()
        return runCatching {
            val raw = callGeminiText(apiKey, prompt, expectJson = true)
            val arr = JSONArray(stripCodeFences(raw))
            val result = mutableListOf<Pair<String, List<Int>>>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title", "${project.title} Short #${i + 1}")
                val idxArr = o.optJSONArray("sceneIndices") ?: continue
                val indices = List(idxArr.length()) { j -> idxArr.optInt(j, -1) }
                    .filter { it in project.scenes.indices }
                    .distinct()
                if (indices.isNotEmpty()) result.add(title to indices)
            }
            result
        }.getOrElse {
            val chunkSize = maxOf(2, project.scenes.size / 2)
            project.scenes.indices.chunked(chunkSize).take(3).mapIndexed { idx, indices ->
                "${project.title} — Short #${idx + 1}" to indices
            }
        }
    }

    private suspend fun callGeminiText(
        apiKey: String,
        prompt: String,
        expectJson: Boolean = false
    ): String {
        val bodyJson = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            ))
            if (expectJson) {
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.5)
                })
            }
        }
        return executeGeminiWithRetry(
            url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey",
            bodyJson = bodyJson
        )
    }

    private suspend fun executeGeminiWithRetry(url: String, bodyJson: JSONObject): String {
        val obj = executeGeminiRawJsonWithRetry(url, bodyJson)
        val text = obj.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.optJSONObject(0)
            ?.optString("text")
            .orEmpty()
        if (text.isBlank()) throw Exception("Empty response from Gemini API.")
        return text
    }

    private suspend fun executeGeminiRawJsonWithRetry(url: String, bodyJson: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            var attempt = 0
            var backoffMs = 1500L
            var lastError: Exception? = null
            while (attempt < 3) {
                try {
                    val req = Request.Builder()
                        .url(url)
                        .post(bodyJson.toString().toRequestBody(jsonMediaType))
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val bodyStr = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) {
                            return@withContext JSONObject(bodyStr)
                        }
                        if (resp.code == 429 || resp.code == 503) {
                            lastError = RateLimitException("Rate limited (HTTP ${resp.code}). Tap Retry in a moment.")
                            attempt++
                            delay(backoffMs)
                            backoffMs *= 2
                        } else if (resp.code == 400 || resp.code == 401 || resp.code == 403) {
                            val msg = runCatching {
                                JSONObject(bodyStr).optJSONObject("error")?.optString("message")
                            }.getOrNull() ?: "Invalid API key or permission denied (HTTP ${resp.code})"
                            throw Exception(msg)
                        } else {
                            throw Exception("Gemini API error HTTP ${resp.code}")
                        }
                    }
                } catch (e: RateLimitException) {
                    lastError = e
                } catch (e: Exception) {
                    if (attempt >= 2 || e.message?.contains("API key", ignoreCase = true) == true) throw e
                    lastError = e
                    attempt++
                    delay(backoffMs)
                    backoffMs *= 2
                }
            }
            throw (lastError ?: RateLimitException("Gemini API rate limit reached."))
        }

    private fun parseScenesJson(raw: String, template: VideoTemplate): List<SceneItem> {
        val cleaned = stripCodeFences(raw)
        val arr = JSONArray(cleaned)
        val out = mutableListOf<SceneItem>()
        var cursorMs = 0L
        val palettePairs = listOf(
            "#1E1B4B" to "#E0284F",
            "#0F172A" to "#C9184A",
            "#1E293B" to "#6D28D9",
            "#18181B" to "#D97706",
            "#172554" to "#E0284F"
        )
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val narration = o.optString("narrationText").trim()
            if (narration.isBlank()) continue
            val wordCount = narration.split(Regex("\\s+")).size.coerceAtLeast(3)
            val estDur = o.optLong("durationMs", ((wordCount / 2.4) * 1000).toLong().coerceIn(3000L, 14000L))
            val start = o.optLong("startMs", cursorMs)
            val kw = jsonArrayStrings(o.optJSONArray("visualKeywords"))
            var imgPrompt = o.optString("imagePrompt").ifBlank { narration }
            if (template == VideoTemplate.CARTOON_2D && !imgPrompt.contains("2D flat cartoon illustration", ignoreCase = true)) {
                imgPrompt = "$imgPrompt, 2D flat cartoon illustration, consistent character and palette"
            }
            val sfxStr = o.optString("sfxType", "whoosh").lowercase()
            val sfx = SfxType.entries.firstOrNull { it.key == sfxStr } ?: SfxType.WHOOSH
            val colors = palettePairs[i % palettePairs.size]
            out.add(
                SceneItem(
                    id = UUID.randomUUID().toString(),
                    index = i,
                    narrationText = narration,
                    startMs = start,
                    durationMs = estDur,
                    visualKeywords = kw.ifEmpty { listOf(template.titleEn.lowercase(), "cinematic") },
                    imagePrompt = imgPrompt,
                    visualSource = VisualAssetSource.AI,
                    gradientHex1 = colors.first,
                    gradientHex2 = colors.second,
                    mood = o.optString("mood", "engaging"),
                    sfxType = sfx,
                    transition = template.defaultTransition,
                    textOverlay = if (template.enableFactBadge) "Fact #${i + 1}" else ""
                )
            )
            cursorMs = start + estDur
        }
        return out
    }

    private fun parseTranscriptSegments(raw: String, offsetMs: Long): List<TranscriptSegment> {
        val cleaned = stripCodeFences(raw)
        val arr = JSONArray(cleaned)
        val out = mutableListOf<TranscriptSegment>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val text = o.optString("text").trim()
            if (text.isBlank()) continue
            val start = o.optLong("startMs", i * 4000L) + offsetMs
            val end = o.optLong("endMs", start + 4000L).coerceAtLeast(start + 1500L)
            out.add(TranscriptSegment(start, end, text))
        }
        return out
    }

    fun buildFallbackScenesFromText(
        text: String,
        totalDurationMs: Long,
        template: VideoTemplate
    ): List<SceneItem> {
        val sentences = text.split(Regex("(?<=[.!?।\\n])\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf(text.ifBlank { "Welcome to Drishya" }) }
        val perScene = if (totalDurationMs > 0L) (totalDurationMs / sentences.size).coerceAtLeast(2500L) else 4500L
        var cursor = 0L
        return sentences.mapIndexed { idx, line ->
            val prompt = if (template == VideoTemplate.CARTOON_2D) {
                "$line, 2D flat cartoon illustration, consistent character and palette"
            } else {
                "$line, ${template.visualPromptSuffix}"
            }
            val item = SceneItem(
                id = UUID.randomUUID().toString(),
                index = idx,
                narrationText = line,
                startMs = cursor,
                durationMs = perScene,
                visualKeywords = listOf(template.titleEn.lowercase(), "story"),
                imagePrompt = prompt,
                transition = template.defaultTransition,
                sfxType = if (idx == 0) SfxType.RISER else SfxType.WHOOSH
            )
            cursor += perScene
            item
        }
    }

    private fun requireKey(key: String) {
        if (key.isBlank()) throw MissingApiKeyException("Gemini")
    }

    private fun stripCodeFences(s: String): String {
        return s.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    private fun jsonArrayStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optString(i) }.filter { it.isNotBlank() }
    }

    private fun sha256(input: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(input.toByteArray()).joinToString("") { "%02x".format(it) }.take(20)
    }

    private fun writePcm16MonoToWav(pcmData: ByteArray, sampleRate: Int, outFile: File) {
        val totalDataLen = pcmData.size + 36
        val byteRate = sampleRate * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(totalDataLen)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray())
            putInt(pcmData.size)
        }.array()
        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            fos.write(pcmData)
        }
    }

    private fun estimateWavDurationMs(wavFile: File): Long {
        if (!wavFile.exists() || wavFile.length() <= 44) return 4000L
        return runCatching {
            val header = wavFile.inputStream().use { inp ->
                ByteArray(44).also { inp.read(it) }
            }
            val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val byteRate = buf.getInt(28).coerceAtLeast(16000)
            val dataBytes = (wavFile.length() - 44).coerceAtLeast(0L)
            ((dataBytes * 1000L) / byteRate).coerceAtLeast(1500L)
        }.getOrDefault(4000L)
    }
}
