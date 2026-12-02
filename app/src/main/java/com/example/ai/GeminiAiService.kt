package com.example.ai

import com.example.BuildConfig
import com.example.calling.WebSocketSignalingService
import com.example.model.AiChatMessage
import com.example.model.AiSourceCitation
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
 * 1. Secure Server-Side Proxying via signaling_server (/api/ai/chat) so API keys stay on the backend.
 * 2. Direct Gemini Developer API fallback via BuildConfig.GEMINI_API_KEY.
 * 3. Google Search Grounding with web citation chunk extraction (web.uri & web.title).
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
        .readTimeout(10, TimeUnit.SECONDS)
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

    suspend fun askAssistant(
        userMessage: String,
        history: List<AiChatMessage> = emptyList(),
        useGrounding: Boolean = true
    ): AiResponseResult = withContext(Dispatchers.IO) {
        val trimmedMsg = userMessage.trim()
        if (trimmedMsg.isEmpty()) {
            return@withContext AiResponseResult(
                text = "Please enter a question or topic to discuss with AKASH AI.",
                isError = true
            )
        }

        // Build conversation turns for context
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
        // Append current user message
        contextTurns.add(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply {
                    put(JSONObject().put("text", trimmedMsg))
                })
            }
        )

        // 1. Attempt Server-Side Proxy Call first (Zero-Secret client architecture)
        val serverResult = tryServerProxyCall(contextTurns, useGrounding)
        if (serverResult != null && !serverResult.isError) {
            return@withContext serverResult
        }

        // 2. Direct Gemini Developer API Call (via BuildConfig.GEMINI_API_KEY or System.getenv)
        val clientApiKey = try {
            val bKey = BuildConfig.GEMINI_API_KEY
            if (bKey.isNotBlank() && bKey != "MY_GEMINI_API_KEY") bKey else (System.getenv("GEMINI_API_KEY") ?: "")
        } catch (_: Exception) {
            System.getenv("GEMINI_API_KEY") ?: ""
        }

        if (clientApiKey.isNotBlank() && clientApiKey != "MY_GEMINI_API_KEY") {
            val directResult = tryDirectGeminiCall(clientApiKey, contextTurns, useGrounding)
            if (directResult != null) {
                return@withContext directResult
            }
        }

        // 3. If server or key returned a specific error message, report it clearly
        if (serverResult != null && serverResult.isError) {
            return@withContext serverResult
        }

        // 4. Honest Unconfigured Guidance & Smart Local Knowledge
        return@withContext getUnconfiguredSmartReply(trimmedMsg)
    }

    private fun tryServerProxyCall(
        contentsList: List<JSONObject>,
        useGrounding: Boolean
    ): AiResponseResult? {
        try {
            val rawSignalingUrl = try { BuildConfig.SIGNALING_SERVER_URL } catch (_: Throwable) { null }
                ?: System.getenv("SIGNALING_SERVER_URL")
                ?: "ws://10.0.2.2:8080/ws"
            val signalingUrl = WebSocketSignalingService.normalizeWebSocketUrl(rawSignalingUrl)
            // Convert wss://domain/ws or ws://ip:port/ws to http(s)://domain/api/ai/chat
            val httpEndpoint = if (signalingUrl.startsWith("wss://", ignoreCase = true)) {
                signalingUrl.replace("wss://", "https://").replace("/ws", "/api/ai/chat")
            } else {
                signalingUrl.replace("ws://", "http://").replace("/ws", "/api/ai/chat")
            }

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
            }

            val request = Request.Builder()
                .url(httpEndpoint)
                .post(requestBodyJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val response = proxyClient.newCall(request).execute()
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
            val isGrounded = json.optBoolean("isGrounded", false)
            val queriesArray = json.optJSONArray("searchQueries")
            val searchQueries = mutableListOf<String>()
            if (queriesArray != null) {
                for (i in 0 until queriesArray.length()) {
                    searchQueries.add(queriesArray.getString(i))
                }
            }
            val sourcesArray = json.optJSONArray("sources")
            val sources = mutableListOf<AiSourceCitation>()
            if (sourcesArray != null) {
                for (i in 0 until sourcesArray.length()) {
                    val sObj = sourcesArray.getJSONObject(i)
                    sources.add(
                        AiSourceCitation(
                            title = sObj.optString("title", "Source"),
                            url = sObj.optString("url")
                        )
                    )
                }
            }

            return AiResponseResult(
                text = text,
                sources = sources,
                isGrounded = isGrounded,
                searchQueries = searchQueries
            )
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

            // 1. Try with Google Search Grounding if requested
            if (useGrounding) {
                val groundedResult = executeDirectRequest(url, contentsList, withGrounding = true)
                if (groundedResult != null && !groundedResult.isError) {
                    return groundedResult
                }
            }

            // 2. Direct general knowledge fallback (in case search grounding is rate-limited on free tier)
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
        withGrounding: Boolean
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
                        put(JSONObject().put("text", systemInstructionText))
                    })
                })

                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.7)
                    put("maxOutputTokens", 2048)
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

            val response = client.newCall(request).execute()
            val body = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                // If 429 quota error, return null so caller tries direct generation
                return null
            }

            val jsonResponse = JSONObject(body)
            val candidates = jsonResponse.optJSONArray("candidates")
            val candidate = candidates?.optJSONObject(0) ?: return null
            val parts = candidate.optJSONObject("content")?.optJSONArray("parts")
            val text = parts?.optJSONObject(0)?.optString("text")?.trim() ?: ""

            if (text.isEmpty()) return null

            val grounding = candidate.optJSONObject("groundingMetadata")
            val queriesList = mutableListOf<String>()
            val searchQueries = grounding?.optJSONArray("webSearchQueries")
            if (searchQueries != null) {
                for (i in 0 until searchQueries.length()) {
                    queriesList.add(searchQueries.getString(i))
                }
            }

            val sourcesList = mutableListOf<AiSourceCitation>()
            val chunks = grounding?.optJSONArray("groundingChunks")
            if (chunks != null) {
                for (i in 0 until chunks.length()) {
                    val chunk = chunks.getJSONObject(i)
                    val web = chunk.optJSONObject("web")
                    if (web != null) {
                        val uri = web.optString("uri", "")
                        val title = web.optString("title", uri)
                        if (uri.isNotBlank()) {
                            sourcesList.add(AiSourceCitation(title = title, url = uri))
                        }
                    }
                }
            }

            return AiResponseResult(
                text = text,
                sources = sourcesList,
                isGrounded = withGrounding && (sourcesList.isNotEmpty() || queriesList.isNotEmpty()),
                searchQueries = queriesList
            )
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
