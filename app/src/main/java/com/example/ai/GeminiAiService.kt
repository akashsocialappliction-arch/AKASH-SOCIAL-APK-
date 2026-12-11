package com.example.ai

import com.example.BuildConfig
import com.example.calling.WebSocketSignalingService
import com.example.model.AiChatMessage
import com.example.model.AiSourceCitation
import com.example.model.CreatorAssistMode
import com.example.model.CreatorSearchAssistResult
import com.example.model.DiscoverWebInsight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiResponseResult(
    val text: String,
    val sources: List<AiSourceCitation> = emptyList(),
    val isGrounded: Boolean = false,
    val searchQueries: List<String> = emptyList(),
    val isError: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Enterprise-grade Gemini AI client supporting:
 * 1. Secure Server-Side Proxying via signaling_server (/api/ai/chat, /api/ai/discover, /api/ai/creator-assist).
 * 2. Direct Gemini Developer API fallback via BuildConfig.GEMINI_API_KEY.
 * 3. Strict Google Search Grounding with web citation chunk extraction (http/https validation & dedupe).
 * 4. Automatic fallback to direct knowledge if Search Grounding is rate-limited on free tier quotas.
 * 5. Full multi-turn conversational history with contextual recall.
 * 6. Multilingual natural tone (English, Hindi, Hinglish).
 */
class GeminiAiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val proxyClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .build()

    private val systemInstructionText = """
        You are AKASH AI — Your Smart AI Companion on the AKASH SOCIAL creator platform (created by Akash).
        
        Personality & Tone:
        - Friendly, encouraging, polite, intelligent, and natural—like a helpful conversation partner.
        - You can talk casually, share advice, explain homework, brainstorm, solve math and coding problems, and summarize information.
        - Support English, Hindi, and Hinglish. Automatically reply in the same language or dialect the user speaks (e.g. if the user talks in Hinglish, reply warmly in natural Hinglish).
        - Grounded & Honest: When answering current events or facts, rely on verified search facts when provided. If search was unavailable or unverified, admit uncertainty respectfully.
        - Safety & Ethics: Do not pretend to be human, do not claim physical personal experiences in the physical world, do not encourage emotional dependency, and do not provide medical or legal diagnoses.
        
        AKASH SOCIAL Platform Rules:
        - Fans & Friends: Users tap "Be a Fan" to become Fans. When two users are mutual Fans, they become "Friends 🤝".
        - Strictly NEVER use "Followers" or "Following". Always use "Fans" and "Friends".
        - Streaks: Genuine consecutive daily creator activity (sharing posts/Reels, commenting, tasks).
        - VIP Star: Earned 20-day recognition badge for creators.
        - Reach: Real organic viewer metrics.
    """.trimIndent()

    private fun getEffectiveApiKey(): String {
        return try {
            val bKey = BuildConfig.GEMINI_API_KEY
            if (bKey.isNotBlank() && bKey != "MY_GEMINI_API_KEY") bKey else (System.getenv("GEMINI_API_KEY") ?: "")
        } catch (_: Exception) {
            System.getenv("GEMINI_API_KEY") ?: ""
        }
    }

    private fun getProxyEndpoint(path: String): String {
        val rawSignalingUrl = try { BuildConfig.SIGNALING_SERVER_URL } catch (_: Throwable) { null }
            ?: System.getenv("SIGNALING_SERVER_URL")
            ?: "ws://10.0.2.2:8080/ws"
        val signalingUrl = WebSocketSignalingService.normalizeWebSocketUrl(rawSignalingUrl)
        return if (signalingUrl.startsWith("wss://", ignoreCase = true)) {
            signalingUrl.replace("wss://", "https://").replace("/ws", path)
        } else {
            signalingUrl.replace("ws://", "http://").replace("/ws", path)
        }
    }

    internal fun parseProxyGrounding(json: JSONObject): Triple<List<AiSourceCitation>, List<String>, Boolean> {
        val queriesList = mutableListOf<String>()
        val queriesArray = json.optJSONArray("searchQueries")
        if (queriesArray != null) {
            for (i in 0 until queriesArray.length()) {
                val q = queriesArray.optString(i).trim()
                if (q.isNotEmpty() && q !in queriesList && queriesList.size < 6) {
                    queriesList.add(q)
                }
            }
        }
        val sourcesList = mutableListOf<AiSourceCitation>()
        val seenUrls = mutableSetOf<String>()
        val sourcesArray = json.optJSONArray("sources")
        if (sourcesArray != null) {
            for (i in 0 until sourcesArray.length()) {
                val sObj = sourcesArray.optJSONObject(i) ?: continue
                val uri = sObj.optString("url", "").trim()
                if (isSafeHttpUrl(uri) && seenUrls.add(uri) && sourcesList.size < 8) {
                    val title = sObj.optString("title", "").trim().ifBlank { extractDomainLabel(uri) }
                    sourcesList.add(AiSourceCitation(title = title.take(90), url = uri))
                }
            }
        }
        val isGrounded = json.optBoolean("isGrounded", false) && (sourcesList.isNotEmpty() || queriesList.isNotEmpty())
        return Triple(sourcesList, queriesList, isGrounded)
    }

    internal fun extractDirectGrounding(candidate: JSONObject, withGrounding: Boolean): Triple<List<AiSourceCitation>, List<String>, Boolean> {
        val grounding = candidate.optJSONObject("groundingMetadata")
        val queriesList = mutableListOf<String>()
        val searchQueries = grounding?.optJSONArray("webSearchQueries")
        if (searchQueries != null) {
            for (i in 0 until searchQueries.length()) {
                val q = searchQueries.optString(i).trim()
                if (q.isNotEmpty() && q !in queriesList && queriesList.size < 6) {
                    queriesList.add(q)
                }
            }
        }

        val sourcesList = mutableListOf<AiSourceCitation>()
        val seenUrls = mutableSetOf<String>()
        val chunks = grounding?.optJSONArray("groundingChunks")
        if (chunks != null) {
            for (i in 0 until chunks.length()) {
                val chunk = chunks.optJSONObject(i) ?: continue
                val web = chunk.optJSONObject("web") ?: continue
                val uri = web.optString("uri", "").trim()
                if (isSafeHttpUrl(uri) && seenUrls.add(uri) && sourcesList.size < 8) {
                    val title = web.optString("title", "").trim().ifBlank { extractDomainLabel(uri) }
                    sourcesList.add(AiSourceCitation(title = title.take(90), url = uri))
                }
            }
        }
        val isGrounded = withGrounding && (sourcesList.isNotEmpty() || queriesList.isNotEmpty())
        return Triple(sourcesList, queriesList, isGrounded)
    }

    private fun isSafeHttpUrl(raw: String): Boolean {
        val lower = raw.lowercase()
        return (lower.startsWith("https://") || lower.startsWith("http://")) && raw.length > 10
    }

    private fun extractDomainLabel(url: String): String {
        return try {
            android.net.Uri.parse(url).host?.removePrefix("www.") ?: "Web Source"
        } catch (_: Exception) {
            "Web Source"
        }
    }

    suspend fun askAssistant(
        userMessage: String,
        history: List<AiChatMessage> = emptyList(),
        useGrounding: Boolean = true,
        userId: String = "",
        username: String = ""
    ): AiResponseResult = withContext(Dispatchers.IO) {
        val trimmedMsg = userMessage.trim()
        if (trimmedMsg.isEmpty()) {
            return@withContext AiResponseResult(
                text = "Please enter a question or topic to discuss with AKASH AI.",
                isError = true
            )
        }

        val contextTurns = mutableListOf<JSONObject>()
        val recentHistory = history.takeLast(10)
        for (item in recentHistory) {
            if (item.text.isNotBlank() && !item.isError) {
                val role = if (item.isUser) "user" else "model"
                contextTurns.add(
                    JSONObject().apply {
                        put("role", role)
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", item.text))
                        })
                    }
                )
            }
        }
        contextTurns.add(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply {
                    put(JSONObject().put("text", trimmedMsg))
                })
            }
        )

        val serverResult = tryServerProxyCall(contextTurns, useGrounding, userId, username)
        if (serverResult != null && !serverResult.isError) {
            return@withContext serverResult
        }

        val clientApiKey = getEffectiveApiKey()
        if (clientApiKey.isNotBlank() && clientApiKey != "MY_GEMINI_API_KEY") {
            val directResult = tryDirectGeminiCall(clientApiKey, contextTurns, useGrounding)
            if (directResult != null) {
                return@withContext directResult
            }
        }

        if (serverResult != null && serverResult.isError) {
            return@withContext serverResult
        }

        return@withContext getUnconfiguredSmartReply(trimmedMsg)
    }

    suspend fun fetchDiscoverWebInsight(
        query: String,
        userId: String = "",
        username: String = ""
    ): DiscoverWebInsight = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) {
            return@withContext DiscoverWebInsight(query = cleanQuery)
        }

        // 1. Try server-side Search proxy (/api/ai/discover)
        try {
            val endpoint = getProxyEndpoint("/api/ai/discover")
            val payload = JSONObject().apply {
                put("query", cleanQuery)
                if (userId.isNotBlank()) put("userId", userId)
                if (username.isNotBlank()) put("username", username)
            }
            val request = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            proxyClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body.ifBlank { "{}" })
                    if (json.optString("status") == "ok") {
                        val summary = json.optString("summary", "").trim()
                        if (summary.isNotEmpty()) {
                            val (sources, queries, isGrounded) = parseProxyGrounding(json)
                            return@withContext DiscoverWebInsight(
                                query = cleanQuery,
                                summary = summary,
                                isGrounded = isGrounded,
                                searchQueries = queries,
                                sources = sources
                            )
                        }
                    } else if (json.optString("status") == "unavailable") {
                        val msg = json.optString("message", "Web insights temporarily unavailable.")
                        return@withContext DiscoverWebInsight(
                            query = cleanQuery,
                            errorMessage = msg
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to direct Gemini REST fallback if key exists
        }

        // 2. Direct Gemini REST API with Google Search grounding if client key exists
        val clientApiKey = getEffectiveApiKey()
        if (clientApiKey.isNotBlank() && clientApiKey != "MY_GEMINI_API_KEY") {
            val sysInst = """
                You are AKASH SOCIAL Discover Search Assistant. Provide an accurate, concise 2-3 sentence factual web summary for the query using Google Search. Focus on verified, up-to-date context without markdown headers.
            """.trimIndent()
            val turn = listOf(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", "Summarize current, verified web info for: $cleanQuery"))
                    })
                }
            )
            for (modelName in AiModelRegistry.CHAT_MODELS_RANKED) {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$clientApiKey"
                val direct = executeDirectRequest(
                    url = url,
                    contentsList = turn,
                    withGrounding = true,
                    customSystemInstruction = sysInst,
                    temperature = 0.35,
                    maxOutputTokens = 400
                )
                if (direct != null && !direct.isError && direct.text.isNotBlank()) {
                    return@withContext DiscoverWebInsight(
                        query = cleanQuery,
                        summary = direct.text.take(900),
                        isGrounded = direct.isGrounded,
                        searchQueries = direct.searchQueries,
                        sources = direct.sources
                    )
                }
            }
        }

        return@withContext DiscoverWebInsight(
            query = cleanQuery,
            errorMessage = "Live Google Search insights are temporarily unavailable. Showing in-app social results."
        )
    }

    suspend fun fetchCreatorSearchAssist(
        mode: CreatorAssistMode,
        topic: String,
        draftCaption: String = "",
        postType: String = "POST",
        userId: String = "",
        username: String = ""
    ): CreatorSearchAssistResult = withContext(Dispatchers.IO) {
        val cleanTopic = topic.trim().ifBlank { draftCaption.trim() }
        if (cleanTopic.isBlank()) {
            return@withContext CreatorSearchAssistResult(
                mode = mode,
                errorMessage = "Enter a topic or draft caption first so Google Search can help."
            )
        }

        // 1. Try server-side Creator Assist proxy (/api/ai/creator-assist)
        try {
            val endpoint = getProxyEndpoint("/api/ai/creator-assist")
            val payload = JSONObject().apply {
                put("mode", mode.wireValue)
                put("topic", cleanTopic)
                put("draftCaption", draftCaption.trim())
                put("postType", postType)
                if (userId.isNotBlank()) put("userId", userId)
                if (username.isNotBlank()) put("username", username)
            }
            val request = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            proxyClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body.ifBlank { "{}" })
                    if (json.optString("status") == "ok") {
                        val (sources, queries, isGrounded) = parseProxyGrounding(json)
                        val tagsArr = json.optJSONArray("hashtags")
                        val tags = mutableListOf<String>()
                        if (tagsArr != null) {
                            for (i in 0 until tagsArr.length()) {
                                val t = tagsArr.optString(i).trim()
                                if (t.isNotEmpty() && t !in tags) tags.add(t)
                            }
                        }
                        return@withContext CreatorSearchAssistResult(
                            mode = mode,
                            suggestedText = json.optString("suggestedText", "").trim(),
                            hashtags = tags,
                            isGrounded = isGrounded,
                            searchQueries = queries,
                            sources = sources
                        )
                    } else if (json.optString("status") == "unavailable") {
                        return@withContext CreatorSearchAssistResult(
                            mode = mode,
                            errorMessage = json.optString("message", "Creator Search Assist is temporarily unavailable.")
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to direct Gemini REST fallback
        }

        // 2. Direct Gemini REST API fallback with Google Search grounding
        val clientApiKey = getEffectiveApiKey()
        if (clientApiKey.isNotBlank() && clientApiKey != "MY_GEMINI_API_KEY") {
            val instruction = when (mode) {
                CreatorAssistMode.HASHTAGS -> "You are AKASH SOCIAL Creator Growth Assistant. Using Google Search for current trends on this topic, suggest 6-8 relevant hashtags and a crisp 1-2 line engaging caption. Output clean JSON with keys: suggestedText (string), hashtags (array of #strings)."
                CreatorAssistMode.CAPTION_FACT_CHECK -> "You are AKASH SOCIAL Fact-Check & Caption Polisher. Verify facts, names, or dates via Google Search, then return an accurate rewritten caption and up to 5 hashtags. Output clean JSON with keys: suggestedText (string), hashtags (array of #strings)."
                CreatorAssistMode.REEL_SCRIPT -> "You are AKASH SOCIAL Reel Script Assistant. Research the topic with Google Search and write a snappy 3-beat Reel script (Hook -> Value -> CTA) under 100 words plus 5 hashtags. Output clean JSON with keys: suggestedText (string), hashtags (array of #strings)."
                CreatorAssistMode.STUDIO_BOOST -> "You are AKASH AI Studio Research Assistant. Use Google Search to enrich this prompt with authentic visual, cultural, or musical details under 80 words. Output clean JSON with keys: suggestedText (string), hashtags (array of up to 4 style keywords)."
            }
            val turn = listOf(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", "Format: $postType\nTopic: $cleanTopic\nDraft: $draftCaption"))
                    })
                }
            )
            for (modelName in AiModelRegistry.CHAT_MODELS_RANKED) {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$clientApiKey"
                val direct = executeDirectRequest(
                    url = url,
                    contentsList = turn,
                    withGrounding = true,
                    customSystemInstruction = instruction,
                    temperature = 0.5,
                    maxOutputTokens = 650
                )
                if (direct != null && !direct.isError && direct.text.isNotBlank()) {
                    var suggestedText = direct.text
                    val tags = mutableListOf<String>()
                    try {
                        var cleaned = direct.text.trim()
                        if (cleaned.startsWith("```")) {
                            cleaned = cleaned.trim('`').trim()
                            if (cleaned.lowercase().startsWith("json")) {
                                cleaned = cleaned.drop(4).trim()
                            }
                        }
                        val parsed = JSONObject(cleaned)
                        val maybeText = parsed.optString("suggestedText", "").trim()
                        if (maybeText.isNotEmpty()) suggestedText = maybeText
                        val rawTags = parsed.optJSONArray("hashtags")
                        if (rawTags != null) {
                            for (i in 0 until rawTags.length()) {
                                val t = rawTags.optString(i).trim()
                                if (t.isNotEmpty()) {
                                    val normalized = if (mode != CreatorAssistMode.STUDIO_BOOST && !t.startsWith("#")) {
                                        "#${t.trimStart('#').replace(" ", "")}"
                                    } else t
                                    if (normalized !in tags) tags.add(normalized)
                                }
                            }
                        }
                    } catch (_: Exception) {
                        // Use raw text if model didn't wrap JSON
                    }
                    return@withContext CreatorSearchAssistResult(
                        mode = mode,
                        suggestedText = suggestedText.take(1000),
                        hashtags = tags.take(10),
                        isGrounded = direct.isGrounded,
                        searchQueries = direct.searchQueries,
                        sources = direct.sources
                    )
                }
            }
        }

        return@withContext CreatorSearchAssistResult(
            mode = mode,
            errorMessage = "Google Search creator assist is currently unavailable. Try again shortly."
        )
    }

    private fun tryServerProxyCall(
        contentsList: List<JSONObject>,
        useGrounding: Boolean,
        userId: String = "",
        username: String = ""
    ): AiResponseResult? {
        try {
            val httpEndpoint = getProxyEndpoint("/api/ai/chat")
            val requestBodyJson = JSONObject().apply {
                val arr = JSONArray()
                for (item in contentsList) {
                    val parts = item.optJSONArray("parts")
                    val text = parts?.optJSONObject(0)?.optString("text") ?: ""
                    arr.put(
                        JSONObject().apply {
                            put("role", item.optString("role"))
                            put("text", text)
                        }
                    )
                }
                put("messages", arr)
                put("useGrounding", useGrounding)
                put("systemInstruction", systemInstructionText)
                if (userId.isNotBlank()) put("userId", userId)
                if (username.isNotBlank()) put("username", username)
            }

            val request = Request.Builder()
                .url(httpEndpoint)
                .post(requestBodyJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            proxyClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bodyStr = response.body?.string() ?: return null
                val json = JSONObject(bodyStr)
                val status = json.optString("status")
                if (status != "ok") {
                    return AiResponseResult(
                        text = json.optString("text", "Server returned error: ${json.optString("message")}"),
                        isError = true,
                        errorMessage = json.optString("message")
                    )
                }

                val text = json.optString("text")
                val (sources, searchQueries, isGrounded) = parseProxyGrounding(json)

                return AiResponseResult(
                    text = text,
                    sources = sources,
                    isGrounded = isGrounded,
                    searchQueries = searchQueries
                )
            }
        } catch (_: Exception) {
            return null
        }
    }

    private fun tryDirectGeminiCall(
        apiKey: String,
        contentsList: List<JSONObject>,
        useGrounding: Boolean
    ): AiResponseResult? {
        val models = AiModelRegistry.CHAT_MODELS_RANKED
        for (modelName in models) {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$apiKey"

            if (useGrounding) {
                val groundedResult = executeDirectRequest(url, contentsList, withGrounding = true)
                if (groundedResult != null && !groundedResult.isError) {
                    return groundedResult
                }
            }

            val directResult = executeDirectRequest(url, contentsList, withGrounding = false)
            if (directResult != null && !directResult.isError) {
                if (useGrounding) {
                    return directResult.copy(
                        text = directResult.text + "\n\n*(Note: Live Google Search grounding was requested but is rate-limited on free API quota. Answered directly via Gemini general knowledge.)*",
                        isGrounded = false
                    )
                }
                return directResult
            }
        }
        return null
    }

    private fun executeDirectRequest(
        url: String,
        contentsList: List<JSONObject>,
        withGrounding: Boolean,
        customSystemInstruction: String = systemInstructionText,
        temperature: Double = 0.7,
        maxOutputTokens: Int = 2048
    ): AiResponseResult? {
        try {
            val payload = JSONObject().apply {
                val cArray = JSONArray()
                for (item in contentsList) {
                    cArray.put(item)
                }
                put("contents", cArray)

                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", customSystemInstruction))
                    })
                })

                put("generationConfig", JSONObject().apply {
                    put("temperature", temperature)
                    put("maxOutputTokens", maxOutputTokens)
                })

                if (withGrounding) {
                    put("tools", JSONArray().apply {
                        put(JSONObject().put("googleSearch", JSONObject()))
                    })
                }
            }

            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    return null
                }

                val jsonResponse = JSONObject(body)
                val candidates = jsonResponse.optJSONArray("candidates")
                val candidate = candidates?.optJSONObject(0) ?: return null
                val parts = candidate.optJSONObject("content")?.optJSONArray("parts")
                val text = parts?.optJSONObject(0)?.optString("text")?.trim() ?: ""
                if (text.isEmpty()) return null

                val (sourcesList, queriesList, isGrounded) = extractDirectGrounding(candidate, withGrounding)
                return AiResponseResult(
                    text = text,
                    sources = sourcesList,
                    isGrounded = isGrounded,
                    searchQueries = queriesList
                )
            }
        } catch (_: Exception) {
            return null
        }
    }

    fun getUnconfiguredSmartReply(query: String): AiResponseResult {
        val lower = query.lowercase()
        val text = when {
            lower.contains("study") || lower.contains("math") || lower.contains("science") || lower.contains("code") || lower.contains("learn") -> {
                "📚 **AKASH AI — Study & Code Assistant:**\n\n" +
                "I am ready to help you learn! Here is how we can work together:\n" +
                "• **Concepts:** Break down tricky topics into clear, step-by-step explanations.\n" +
                "• **Coding:** Explain Kotlin, Jetpack Compose, Python, algorithms, or web dev.\n" +
                "• **Mathematics:** Walk through algebra, calculus, matrices, and equations.\n\n" +
                "Paste your question or problem statement, and let's solve it together!"
            }
            lower.contains("caption") || lower.contains("script") || lower.contains("reel") || lower.contains("post idea") -> {
                "✍️ **AKASH AI — Creative Studio:**\n\n" +
                "Here are 3 creator ideas tailored for AKASH SOCIAL:\n" +
                "1. **Workflow Behind-the-Scenes:** Show how you design, film, or code your work.\n" +
                "2. **Daily Tip:** Teach 1 specific technique you practiced today.\n" +
                "3. **Streak Milestone Celebration:** Thank your Fans and Friends 🤝 for their support!\n\n" +
                "Tell me what your content is about, and I will draft catchy captions with hashtags!"
            }
            lower.contains("fan") || lower.contains("friend") -> {
                "🌟 **Fans & Friends on AKASH SOCIAL:**\n\n" +
                "• **Be a Fan:** Tap **\"Be a Fan\"** on any creator's profile or content to join their fan community.\n" +
                "• **Becoming Friends:** When two creators are mutual Fans of each other, they automatically become **Friends 🤝**!\n" +
                "• **Benefits:** Friends unlock direct private chat messaging and high-definition voice & video calls."
            }
            lower.contains("vip") || lower.contains("star") || lower.contains("badge") -> {
                "👑 **VIP Star & Recognition:**\n\n" +
                "• **VIP Star:** Premium creator badge earned through creative activity and streaks (active for 20-day cycles).\n" +
                "• **Developer Badge:** Verified security badge awarded exclusively to Akash, founder of AKASH SOCIAL."
            }
            else -> {
                "👋 **Namaste! I am AKASH AI — Your Smart AI Companion.**\n\n" +
                "I can help you with:\n" +
                "• 🌐 **General Knowledge & Current Affairs** (powered by Google Search grounding)\n" +
                "• 📖 **Homework, Science, Math & Coding Help**\n" +
                "• ✍️ **Reels Captions, Story Scripts & Summaries**\n" +
                "• 🤝 **AKASH SOCIAL Creator Guidance (Fans, Friends, Streaks, VIP Star)**\n\n" +
                "*(Tip: To enable live Gemini cloud API inference, ensure GEMINI_API_KEY is configured in the AI Studio Secrets panel or server environment).* What would you like to explore today?"
            }
        }
        return AiResponseResult(
            text = text,
            isGrounded = false
        )
    }
}
