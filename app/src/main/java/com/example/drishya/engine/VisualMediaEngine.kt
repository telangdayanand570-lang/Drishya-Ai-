package com.example.drishya.engine

import android.content.Context
import com.example.drishya.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class VisualMediaEngine(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val imageCacheDir: File by lazy {
        File(context.filesDir, "visual_cache").apply { mkdirs() }
    }

    private val searchCache = ConcurrentHashMap<String, List<VisualCandidate>>()

    fun buildPollinationsUrl(
        prompt: String,
        orientation: VideoOrientation,
        seed: Int = Random.nextInt(1000, 999999)
    ): String {
        val w = if (orientation == VideoOrientation.PORTRAIT_9_16) 720 else 1280
        val h = if (orientation == VideoOrientation.PORTRAIT_9_16) 1280 else 720
        val encoded = URLEncoder.encode(prompt.take(360), "UTF-8").replace("+", "%20")
        return "https://image.pollinations.ai/prompt/$encoded?width=$w&height=$h&nologo=true&seed=$seed"
    }

    // --- Optional Extra Source 1: Pexels (only when user supplies key) ---
    suspend fun searchPexels(
        apiKey: String,
        query: String,
        orientation: VideoOrientation,
        perPage: Int = 6
    ): List<VisualCandidate> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || query.isBlank()) return@withContext emptyList()
        val cacheKey = "pexels|${query.lowercase()}|${orientation.name}"
        searchCache[cacheKey]?.let { return@withContext it }

        runCatching {
            val orientParam = if (orientation == VideoOrientation.PORTRAIT_9_16) "portrait" else "landscape"
            val q = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.pexels.com/v1/search?query=$q&orientation=$orientParam&per_page=$perPage"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", apiKey)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val json = JSONObject(resp.body?.string().orEmpty())
                val photos = json.optJSONArray("photos") ?: return@withContext emptyList()
                val out = mutableListOf<VisualCandidate>()
                for (i in 0 until photos.length()) {
                    val p = photos.optJSONObject(i) ?: continue
                    val src = p.optJSONObject("src") ?: continue
                    val imgUrl = src.optString("large2x").ifBlank { src.optString("large") }
                    val author = p.optString("photographer", "Pexels Creator")
                    if (imgUrl.isNotBlank()) {
                        out.add(
                            VisualCandidate(
                                url = imgUrl,
                                source = VisualAssetSource.STOCK,
                                label = "Pexels",
                                providerName = "Pexels",
                                author = author,
                                license = "Pexels License",
                                width = p.optInt("width", 0),
                                height = p.optInt("height", 0)
                            )
                        )
                    }
                }
                if (out.isNotEmpty()) searchCache[cacheKey] = out
                out
            }
        }.getOrDefault(emptyList())
    }

    // --- Optional Extra Source 2: Pixabay (only when user supplies key) ---
    suspend fun searchPixabay(
        apiKey: String,
        query: String,
        orientation: VideoOrientation,
        perPage: Int = 6
    ): List<VisualCandidate> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || query.isBlank()) return@withContext emptyList()
        val cacheKey = "pixabay|${query.lowercase()}|${orientation.name}"
        searchCache[cacheKey]?.let { return@withContext it }

        runCatching {
            val orientParam = if (orientation == VideoOrientation.PORTRAIT_9_16) "vertical" else "horizontal"
            val q = URLEncoder.encode(query, "UTF-8")
            val url = "https://pixabay.com/api/?key=$apiKey&q=$q&image_type=photo&orientation=$orientParam&per_page=$perPage&safesearch=true"
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val json = JSONObject(resp.body?.string().orEmpty())
                val hits = json.optJSONArray("hits") ?: return@withContext emptyList()
                val out = mutableListOf<VisualCandidate>()
                for (i in 0 until hits.length()) {
                    val h = hits.optJSONObject(i) ?: continue
                    val imgUrl = h.optString("largeImageURL").ifBlank { h.optString("webformatURL") }
                    val author = h.optString("user", "Pixabay Creator")
                    if (imgUrl.isNotBlank()) {
                        out.add(
                            VisualCandidate(
                                url = imgUrl,
                                source = VisualAssetSource.STOCK,
                                label = "Pixabay",
                                providerName = "Pixabay",
                                author = author,
                                license = "Pixabay Content License",
                                width = h.optInt("imageWidth", 0),
                                height = h.optInt("imageHeight", 0)
                            )
                        )
                    }
                }
                if (out.isNotEmpty()) searchCache[cacheKey] = out
                out
            }
        }.getOrDefault(emptyList())
    }

    // --- Keyless Free Source 1: Openverse API (CC0 / Public Domain / CC BY only) ---
    suspend fun searchOpenverse(
        query: String,
        orientation: VideoOrientation,
        pageSize: Int = 10
    ): List<VisualCandidate> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val cacheKey = "openverse|${query.lowercase()}|${orientation.name}"
        searchCache[cacheKey]?.let { return@withContext it }

        runCatching {
            val q = URLEncoder.encode(query, "UTF-8")
            val aspect = if (orientation == VideoOrientation.PORTRAIT_9_16) "tall" else "wide"
            val url = "https://api.openverse.org/v1/images/?q=$q&license_type=commercial&license=cc0,pdm,by&aspect_ratio=$aspect&page_size=$pageSize"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "DrishyaStudio/1.0 (Android)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val json = JSONObject(resp.body?.string().orEmpty())
                val results = json.optJSONArray("results") ?: return@withContext emptyList()
                val allowedLicenses = setOf("cc0", "pdm", "by")
                val out = mutableListOf<VisualCandidate>()
                for (i in 0 until results.length()) {
                    val r = results.optJSONObject(i) ?: continue
                    val licRaw = r.optString("license").lowercase()
                    if (licRaw !in allowedLicenses) continue
                    val imgUrl = r.optString("url")
                    if (imgUrl.isBlank() || imgUrl.endsWith(".svg", true)) continue
                    val licVer = r.optString("license_version")
                    val formattedLicense = when (licRaw) {
                        "cc0" -> "CC0 ${licVer.ifBlank { "1.0" }}"
                        "pdm" -> "Public Domain Mark"
                        else -> "CC BY ${licVer.ifBlank { "4.0" }}"
                    }
                    val author = r.optString("creator").ifBlank { "Unknown Author" }
                    out.add(
                        VisualCandidate(
                            url = imgUrl,
                            source = VisualAssetSource.STOCK,
                            label = "Openverse",
                            providerName = "Openverse",
                            author = author,
                            license = formattedLicense,
                            width = r.optInt("width", 0),
                            height = r.optInt("height", 0)
                        )
                    )
                }
                val ranked = rankByOrientation(out, orientation)
                if (ranked.isNotEmpty()) searchCache[cacheKey] = ranked
                ranked
            }
        }.getOrDefault(emptyList())
    }

    // --- Keyless Free Source 2: Wikimedia Commons API ---
    suspend fun searchWikimediaCommons(
        query: String,
        orientation: VideoOrientation,
        limit: Int = 10
    ): List<VisualCandidate> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val cacheKey = "wikimedia|${query.lowercase()}|${orientation.name}"
        searchCache[cacheKey]?.let { return@withContext it }

        runCatching {
            val q = URLEncoder.encode(query, "UTF-8")
            val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrlimit=$limit&gsrsearch=$q&prop=imageinfo&iiprop=url|extmetadata|size&iiurlwidth=1280&format=json&origin=*"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "DrishyaStudio/1.0 (https://drishya.app)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val json = JSONObject(resp.body?.string().orEmpty())
                val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return@withContext emptyList()
                val out = mutableListOf<VisualCandidate>()
                val keys = pages.keys()
                while (keys.hasNext()) {
                    val page = pages.optJSONObject(keys.next()) ?: continue
                    val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                    val thumbUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                    val origUrl = info.optString("url")
                    if (thumbUrl.isBlank()) continue
                    val lower = origUrl.lowercase()
                    val isSupportedImage = lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                        lower.endsWith(".png") || lower.endsWith(".webp")
                    if (!isSupportedImage) continue

                    val meta = info.optJSONObject("extmetadata")
                    val licName = stripHtml(meta?.optJSONObject("LicenseShortName")?.optString("value").orEmpty())
                        .ifBlank { "Wikimedia Free License" }
                    val licLow = licName.lowercase()
                    // Only allow CC0 / Public Domain / CC BY / CC BY-SA
                    val isFreeAllowed = licLow.contains("cc0") || licLow.contains("public domain") ||
                        licLow.contains("pd") || licLow.contains("cc by") || licLow.contains("cc-by")
                    if (!isFreeAllowed) continue

                    val artist = stripHtml(meta?.optJSONObject("Artist")?.optString("value").orEmpty())
                        .take(60)
                        .ifBlank { "Wikimedia Contributor" }
                    out.add(
                        VisualCandidate(
                            url = thumbUrl,
                            source = VisualAssetSource.STOCK,
                            label = "Wikimedia",
                            providerName = "Wikimedia Commons",
                            author = artist,
                            license = licName,
                            width = info.optInt("width", 0),
                            height = info.optInt("height", 0)
                        )
                    )
                }
                val ranked = rankByOrientation(out, orientation)
                if (ranked.isNotEmpty()) searchCache[cacheKey] = ranked
                ranked
            }
        }.getOrDefault(emptyList())
    }

    // --- Keyless Free Source 3: NASA Image & Video Library ---
    suspend fun searchNasaLibrary(
        query: String,
        orientation: VideoOrientation,
        limit: Int = 8
    ): List<VisualCandidate> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val cacheKey = "nasa|${query.lowercase()}|${orientation.name}"
        searchCache[cacheKey]?.let { return@withContext it }

        runCatching {
            val q = URLEncoder.encode(query, "UTF-8")
            val url = "https://images-api.nasa.gov/search?q=$q&media_type=image&page_size=$limit"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "DrishyaStudio/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val items = JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("collection")
                    ?.optJSONArray("items") ?: return@withContext emptyList()
                val out = mutableListOf<VisualCandidate>()
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val dataObj = item.optJSONArray("data")?.optJSONObject(0)
                    val linkHref = item.optJSONArray("links")?.optJSONObject(0)?.optString("href").orEmpty()
                    if (linkHref.isBlank()) continue
                    val author = dataObj?.optString("photographer")?.ifBlank { null }
                        ?: dataObj?.optString("secondary_creator")?.ifBlank { null }
                        ?: dataObj?.optString("center")?.ifBlank { null }
                        ?: "NASA"
                    out.add(
                        VisualCandidate(
                            url = linkHref,
                            source = VisualAssetSource.STOCK,
                            label = "NASA",
                            providerName = "NASA Image Library",
                            author = author,
                            license = "Public Domain (NASA)"
                        )
                    )
                }
                if (out.isNotEmpty()) searchCache[cacheKey] = out
                out
            }
        }.getOrDefault(emptyList())
    }

    // --- Keyless Free Source 4: Internet Archive (strictly Public Domain only) ---
    suspend fun searchInternetArchive(
        query: String,
        limit: Int = 8
    ): List<VisualCandidate> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val cacheKey = "archive|${query.lowercase()}"
        searchCache[cacheKey]?.let { return@withContext it }

        runCatching {
            val q = URLEncoder.encode("($query) AND mediatype:(image OR movies)", "UTF-8")
            val url = "https://archive.org/advancedsearch.php?q=$q&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=licenseurl&rows=$limit&output=json"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "DrishyaStudio/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val docs = JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("response")
                    ?.optJSONArray("docs") ?: return@withContext emptyList()
                val out = mutableListOf<VisualCandidate>()
                for (i in 0 until docs.length()) {
                    val d = docs.optJSONObject(i) ?: continue
                    val licUrl = d.optString("licenseurl").lowercase()
                    val isPublicDomain = licUrl.contains("publicdomain") ||
                        licUrl.contains("cc0") ||
                        licUrl.contains("zero/1.0") ||
                        licUrl.contains("mark/1.0")
                    if (!isPublicDomain) continue
                    val identifier = d.optString("identifier")
                    if (identifier.isBlank()) continue
                    val creator = d.optString("creator").ifBlank { "Internet Archive Contributor" }
                    out.add(
                        VisualCandidate(
                            url = "https://archive.org/services/img/$identifier",
                            source = VisualAssetSource.STOCK,
                            label = "Archive",
                            providerName = "Internet Archive",
                            author = creator.take(60),
                            license = "Public Domain"
                        )
                    )
                }
                if (out.isNotEmpty()) searchCache[cacheKey] = out
                out
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Master scene visual picker in priority order:
     * 1. User's optional Pexels / Pixabay (if keys exist)
     * 2. Openverse (keyless, CC0 / PDM / CC BY)
     * 3. Wikimedia Commons (keyless)
     * 4. NASA Library (keyless)
     * 5. Internet Archive (keyless, Public Domain only)
     * 6. Pollinations.ai (keyless AI default fallback so a scene is NEVER empty)
     */
    suspend fun fetchCandidatesForScene(
        keywords: List<String>,
        imagePrompt: String,
        orientation: VideoOrientation,
        sourceMode: VisualSourceMode,
        pexelsKey: String,
        pixabayKey: String,
        freeSources: FreeSourcesConfig = FreeSourcesConfig()
    ): List<VisualCandidate> {
        val query = keywords.take(3).joinToString(" ").ifBlank { imagePrompt.take(45) }
        val stockList = mutableListOf<VisualCandidate>()

        if (sourceMode != VisualSourceMode.AI_ONLY && sourceMode != VisualSourceMode.UPLOAD_ONLY) {
            // 1. Optional Pexels & Pixabay if keys exist
            if (pexelsKey.isNotBlank()) {
                stockList.addAll(searchPexels(pexelsKey, query, orientation, 4))
            }
            if (pixabayKey.isNotBlank()) {
                stockList.addAll(searchPixabay(pixabayKey, query, orientation, 4))
            }
            // 2. Openverse (keyless)
            if (freeSources.enableOpenverse) {
                stockList.addAll(searchOpenverse(query, orientation, 6))
            }
            // 3. Wikimedia Commons (keyless)
            if (freeSources.enableWikimedia) {
                stockList.addAll(searchWikimediaCommons(query, orientation, 6))
            }
            // 4. NASA Image Library (keyless)
            if (freeSources.enableNasa) {
                stockList.addAll(searchNasaLibrary(query, orientation, 5))
            }
            // 5. Internet Archive (keyless, Public Domain only)
            if (freeSources.enableInternetArchive) {
                stockList.addAll(searchInternetArchive(query, 5))
            }
        }

        // 6. Pollinations.ai (keyless AI images — always available as fallback when stock finds nothing)
        val shouldIncludeAi = (sourceMode != VisualSourceMode.STOCK_ONLY && sourceMode != VisualSourceMode.UPLOAD_ONLY && freeSources.enablePollinations) ||
            stockList.isEmpty()

        val aiList = if (shouldIncludeAi) {
            listOf(
                VisualCandidate(
                    url = buildPollinationsUrl(imagePrompt, orientation, Random.nextInt(100, 99999)),
                    source = VisualAssetSource.AI,
                    label = "Pollinations",
                    providerName = "Pollinations AI",
                    author = "Pollinations AI",
                    license = "AI Generated (Free)",
                    width = orientation.width,
                    height = orientation.height
                ),
                VisualCandidate(
                    url = buildPollinationsUrl("$imagePrompt, cinematic wide angle", orientation, Random.nextInt(100, 99999)),
                    source = VisualAssetSource.AI,
                    label = "Pollinations",
                    providerName = "Pollinations AI",
                    author = "Pollinations AI",
                    license = "AI Generated (Free)",
                    width = orientation.width,
                    height = orientation.height
                )
            )
        } else emptyList()

        val dedupedStock = stockList.distinctBy { it.url }

        return when (sourceMode) {
            VisualSourceMode.STOCK_ONLY -> dedupedStock.ifEmpty { aiList }
            VisualSourceMode.AI_ONLY -> aiList.ifEmpty { dedupedStock }
            VisualSourceMode.STOCK_AND_AI -> {
                if (dedupedStock.isNotEmpty()) {
                    // Best orientation-matched stock first, followed by AI and remaining stock
                    dedupedStock.take(4) + aiList + dedupedStock.drop(4)
                } else {
                    aiList
                }
            }
            VisualSourceMode.UPLOAD_ONLY -> aiList
        }
    }

    /**
     * Searches all enabled stock sources (keyless + optional Pexels/Pixabay) for the Editor Stock Swap tab.
     */
    suspend fun searchAllEnabledStockSources(
        query: String,
        orientation: VideoOrientation,
        pexelsKey: String,
        pixabayKey: String,
        freeSources: FreeSourcesConfig
    ): List<VisualCandidate> {
        val out = mutableListOf<VisualCandidate>()
        if (pexelsKey.isNotBlank()) out.addAll(searchPexels(pexelsKey, query, orientation, 4))
        if (pixabayKey.isNotBlank()) out.addAll(searchPixabay(pixabayKey, query, orientation, 4))
        if (freeSources.enableOpenverse) out.addAll(searchOpenverse(query, orientation, 6))
        if (freeSources.enableWikimedia) out.addAll(searchWikimediaCommons(query, orientation, 6))
        if (freeSources.enableNasa) out.addAll(searchNasaLibrary(query, orientation, 5))
        if (freeSources.enableInternetArchive) out.addAll(searchInternetArchive(query, 5))
        return out.distinctBy { it.url }
    }

    suspend fun downloadAndCacheImage(url: String): File? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        val hash = sha256(url)
        val target = File(imageCacheDir, "img_$hash.jpg")
        if (target.exists() && target.length() > 1024) return@withContext target

        val downloaded = fetchBytesDirect(url)
        if (downloaded != null && downloaded.size > 512) {
            target.writeBytes(downloaded)
            return@withContext target
        }
        null
    }

    private fun fetchBytesDirect(url: String): ByteArray? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "DrishyaStudio/1.0 (Android)")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.bytes()
        }
    }.getOrNull()

    private fun rankByOrientation(
        items: List<VisualCandidate>,
        orientation: VideoOrientation
    ): List<VisualCandidate> {
        return items.sortedByDescending { item ->
            if (item.width <= 0 || item.height <= 0) 0
            else {
                val isPortrait = item.height >= item.width
                val wantsPortrait = orientation == VideoOrientation.PORTRAIT_9_16
                if (isPortrait == wantsPortrait) 2 else 1
            }
        }
    }

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun sha256(s: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(s.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(20)
    }

    companion object {
        /**
         * Builds a clean, legal attribution credit string covering every used visual asset.
         */
        fun buildAttributionText(project: DrishyaProject): String {
            val lines = project.scenes.mapIndexedNotNull { idx, scene ->
                val provider = scene.visualProvider.trim()
                val author = scene.visualAuthor.trim()
                val license = scene.visualLicense.trim()
                if (provider.isBlank() && author.isBlank() && license.isBlank()) null
                else {
                    val byPart = if (author.isNotBlank() && !author.equals(provider, true)) "by $author " else ""
                    val viaPart = if (provider.isNotBlank()) "via $provider" else ""
                    val licPart = if (license.isNotBlank()) " ($license)" else ""
                    "• Scene ${idx + 1}: Visual ${byPart}${viaPart}${licPart}".replace(Regex("\\s+"), " ").trim()
                }
            }.distinct()

            return if (lines.isEmpty()) {
                ""
            } else {
                "Visual Credits & Attribution:\n" + lines.joinToString("\n")
            }
        }
    }
}
