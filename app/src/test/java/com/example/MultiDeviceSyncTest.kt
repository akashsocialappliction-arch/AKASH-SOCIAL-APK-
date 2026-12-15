package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.GeminiAiService
import com.example.ai.GeminiAiStudioService
import com.example.calling.WebSocketSignalingService
import com.example.credits.UserCreditsManager
import com.example.data.StarPulseRepository
import com.example.media.VideoMediaRepository
import com.example.model.PostType
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MultiDeviceSyncTest {

    private lateinit var context: Context
    private lateinit var server: HttpServer
    private var baseUrl: String = ""
    private val recordedPaths = CopyOnWriteArrayList<String>()
    private val fanToggledUserIds = CopyOnWriteArrayList<String>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        StarPulseRepository.initContext(context)
        WebSocketSignalingService().initContext(context)
        StarPulseRepository.clearAllPersistedData(context)
        StarPulseRepository.isTestMode = true
        recordedPaths.clear()
        fanToggledUserIds.clear()

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        baseUrl = "http://127.0.0.1:$port"

        server.createContext("/") { exchange ->
            val path = exchange.requestURI.path
            recordedPaths.add("${exchange.requestMethod} $path")
            when (path) {
                "/api/auth/register" -> {
                    val body = JSONObject(readRequestBody(exchange).ifBlank { "{}" })
                    val uname = body.optString("username", "newuser")
                    val name = body.optString("name", uname)
                    val resp = JSONObject().apply {
                        put("status", "ok")
                        put("token", "tok_${uname}_abc")
                        put("user", JSONObject().apply {
                            put("id", "user_$uname")
                            put("username", uname)
                            put("name", name)
                            put("bio", "Creator on AKASH SOCIAL")
                            put("fansCount", 12)
                            put("friendsCount", 3)
                            put("reachScore", 420L)
                            put("isCreator", true)
                        })
                    }
                    sendJson(exchange, 200, resp.toString())
                }
                "/api/auth/login" -> {
                    val body = JSONObject(readRequestBody(exchange).ifBlank { "{}" })
                    val uname = body.optString("username", "")
                    val pw = body.optString("password", "")
                    if (pw != "correctPass1") {
                        sendJson(exchange, 401, JSONObject().put("status", "error").put("message", "Invalid username or password.").toString())
                    } else {
                        val resp = JSONObject().apply {
                            put("status", "ok")
                            put("token", "tok_login_$uname")
                            put("user", JSONObject().apply {
                                put("id", "user_$uname")
                                put("username", uname)
                                put("name", "Logged Creator")
                                put("bio", "Synced profile bio")
                                put("fansCount", 55)
                                put("friendsCount", 9)
                                put("isCreator", true)
                            })
                        }
                        sendJson(exchange, 200, resp.toString())
                    }
                }
                "/api/users/search" -> {
                    val users = JSONArray().apply {
                        put(JSONObject().apply {
                            put("id", "remote_creator_99")
                            put("username", "remote_riya")
                            put("name", "Riya Remote")
                            put("bio", "Lives on Device B")
                            put("fansCount", 240)
                            put("friendsCount", 18)
                            put("reachScore", 1900L)
                            put("isCreator", true)
                            put("isCurrentUserFan", false)
                            put("isFriend", false)
                        })
                    }
                    sendJson(exchange, 200, JSONObject().put("status", "ok").put("users", users).toString())
                }
                "/api/users/fan" -> {
                    val body = JSONObject(readRequestBody(exchange).ifBlank { "{}" })
                    val targetId = body.optString("targetUserId", "")
                    fanToggledUserIds.add(targetId)
                    sendJson(
                        exchange,
                        200,
                        JSONObject()
                            .put("status", "ok")
                            .put("isFan", true)
                            .put("isFriend", true)
                            .put("targetFansCount", 241)
                            .put("targetFriendsCount", 19)
                            .toString()
                    )
                }
                "/api/posts" -> {
                    if (exchange.requestMethod == "GET") {
                        val posts = JSONArray().apply {
                            put(JSONObject().apply {
                                put("id", "remote_post_99")
                                put("authorId", "remote_creator_99")
                                put("authorName", "Riya Remote")
                                put("authorUsername", "remote_riya")
                                put("type", "PHOTO")
                                put("caption", "Published from Device B!")
                                put("mediaUri", "/uploads/photo_b.jpg")
                                put("privacy", "PUBLIC")
                                put("reachCount", 310L)
                                put("viewsCount", 480L)
                                put("likesCount", 25)
                                put("commentsCount", 2)
                                put("sharesCount", 1)
                                put("savesCount", 4)
                                put("timestampMs", 1790000000000L)
                            })
                        }
                        sendJson(exchange, 200, JSONObject().put("status", "ok").put("posts", posts).toString())
                    } else {
                        sendJson(exchange, 200, JSONObject().put("status", "ok").toString())
                    }
                }
                "/api/stories" -> {
                    if (exchange.requestMethod == "GET") {
                        val stories = JSONArray().apply {
                            put(JSONObject().apply {
                                put("id", "remote_story_99")
                                put("authorId", "remote_creator_99")
                                put("authorName", "Riya Remote")
                                put("authorUsername", "remote_riya")
                                put("caption", "Device B Story")
                                put("mediaUri", "/uploads/story_b.jpg")
                                put("videoDurationSeconds", 15)
                                put("storyAudience", "PUBLIC")
                                put("storyExpiresAtMs", System.currentTimeMillis() + 3600_000L)
                            })
                        }
                        sendJson(exchange, 200, JSONObject().put("status", "ok").put("stories", stories).toString())
                    } else {
                        sendJson(exchange, 200, JSONObject().put("status", "ok").toString())
                    }
                }
                "/api/notes" -> {
                    val notes = JSONArray().apply {
                        put(JSONObject().apply {
                            put("id", "remote_note_99")
                            put("authorId", "remote_creator_99")
                            put("authorName", "Riya Remote")
                            put("authorUsername", "remote_riya")
                            put("text", "Remote creator note")
                            put("moodEmoji", "🔥")
                            put("timestampMs", System.currentTimeMillis())
                            put("expiresAtMs", System.currentTimeMillis() + 3600_000L)
                        })
                    }
                    sendJson(exchange, 200, JSONObject().put("status", "ok").put("notes", notes).toString())
                }
                "/api/messages/inbox" -> {
                    val threads = JSONArray().apply {
                        put(JSONObject().apply {
                            put("partnerId", "remote_creator_99")
                            put("partner", JSONObject().apply {
                                put("id", "remote_creator_99")
                                put("username", "remote_riya")
                                put("name", "Riya Remote")
                            })
                            put("messages", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("id", "dm_remote_1")
                                    put("senderId", "remote_creator_99")
                                    put("receiverId", "user_device_a")
                                    put("text", "Hello from Device B!")
                                    put("timestampText", "Just now")
                                    put("timestampMs", System.currentTimeMillis())
                                })
                            })
                        })
                    }
                    sendJson(exchange, 200, JSONObject().put("status", "ok").put("threads", threads).toString())
                }
                "/api/groups" -> {
                    sendJson(exchange, 200, JSONObject().put("status", "ok").put("groups", JSONArray()).toString())
                }
                "/api/collaborations/list" -> {
                    sendJson(exchange, 200, JSONObject().put("status", "ok").put("collaborations", JSONArray()).toString())
                }
                "/api/notifications/list" -> {
                    val notifs = JSONArray().apply {
                        put(JSONObject().apply {
                            put("id", "notif_remote_1")
                            put("type", "FAN_GAINED")
                            put("title", "New Fan!")
                            put("description", "Riya became your Fan")
                            put("timestampText", "Just now")
                            put("actorUserId", "remote_creator_99")
                            put("recipientUserId", "user_device_a")
                            put("isRead", false)
                        })
                    }
                    sendJson(exchange, 200, JSONObject().put("status", "ok").put("notifications", notifs).toString())
                }
                else -> sendJson(exchange, 200, JSONObject().put("status", "ok").toString())
            }
        }
        server.start()
    }

    @After
    fun tearDown() {
        try {
            server.stop(0)
        } catch (_: Exception) {}
        StarPulseRepository.overrideBaseUrl = null
        StarPulseRepository.clearAllPersistedData(context)
        context.getSharedPreferences("akash_calling_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        StarPulseRepository.isTestMode = false
    }

    @Test
    fun persisted_signaling_url_updates_all_http_clients_consistently() {
        val signaling = WebSocketSignalingService()
        signaling.setServerUrl("https://api.akashsocial.example:8443", persist = true)

        assertEquals(
            "wss://api.akashsocial.example:8443/ws",
            signaling.getServerUrl()
        )
        assertEquals(
            "https://api.akashsocial.example:8443/api/posts",
            WebSocketSignalingService.resolveHttpUrl(context, "/api/posts")
        )
        assertEquals(
            "https://api.akashsocial.example:8443/api/media/upload",
            VideoMediaRepository.resolveHttpEndpoint("/api/media/upload")
        )
        assertEquals(
            "https://api.akashsocial.example:8443/api/credits/consume",
            UserCreditsManager.getInstance(context).getProxyEndpoint("/api/credits/consume")
        )
        assertEquals(
            "https://api.akashsocial.example:8443/api/ai/chat",
            GeminiAiService().getProxyEndpoint("/api/ai/chat")
        )
        assertEquals(
            "https://api.akashsocial.example:8443/api/ai/search",
            GeminiAiStudioService(context).getProxyEndpoint("/api/ai/search")
        )
    }

    @Test
    fun async_auth_and_backend_sync_pull_remote_users_posts_stories_messages_and_fan_toggle() = runBlocking {
        StarPulseRepository.overrideBaseUrl = baseUrl
        val repo = StarPulseRepository()
        try {
            kotlinx.coroutines.withTimeout(15_000L) {
                // 1. Wrong password login returns failure cleanly
                val badLogin = repo.loginWithUsernameAndPasswordAsync("device_a", "wrongPass", rememberMe = true)
                assertTrue(badLogin.isFailure)

                // 2. Async registration connects to backend and hydrates user + token + synced content
                val regRes = repo.registerWithUsernameAndPasswordAsync("device_a", "correctPass1", listOf("Technology"))
                assertTrue("Expected async register to succeed: ${regRes.exceptionOrNull()?.message}", regRes.isSuccess)
                val me = regRes.getOrThrow()
                assertEquals("user_device_a", me.id)
                assertEquals("tok_device_a_abc", me.authToken)
                assertTrue(recordedPaths.any { it.contains("POST /api/auth/register") })

                // 3. Pulled remote creator, post (with resolved relative media URL), story, note, DM inbox, notification
                assertNotNull(repo.getUserById("remote_creator_99"))

                val remotePost = repo.posts.value.find { it.id == "remote_post_99" }
                assertNotNull("Expected remote post to be synced", remotePost)
                assertEquals(PostType.PHOTO, remotePost!!.type)
                assertEquals("$baseUrl/uploads/photo_b.jpg", remotePost.mediaUri)

                val remoteStory = repo.stories.value.find { it.id == "remote_story_99" }
                assertNotNull("Expected remote story to be synced", remoteStory)
                assertEquals("$baseUrl/uploads/story_b.jpg", remoteStory!!.mediaUri)

                assertTrue(repo.socialNotes.value.any { it.id == "remote_note_99" })
                val dmThread = repo.activeChatMessages.value["remote_creator_99"]
                assertNotNull("Expected synced DM inbox thread", dmThread)
                assertEquals("Hello from Device B!", dmThread!!.first().text)
                assertTrue(repo.notifications.value.any { it.id == "notif_remote_1" })

                // 4. Fan toggle triggers /api/users/fan on backend
                repo.toggleFan("remote_creator_99")
                val deadline = System.currentTimeMillis() + 3000L
                while (!fanToggledUserIds.contains("remote_creator_99") && System.currentTimeMillis() < deadline) {
                    kotlinx.coroutines.delay(40)
                }
                assertTrue("Expected POST /api/users/fan call", fanToggledUserIds.contains("remote_creator_99"))
            }
        } finally {
            repo.signalingService.disconnect()
        }
    }

    private fun readRequestBody(exchange: HttpExchange): String {
        return exchange.requestBody.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
    }

    private fun sendJson(exchange: HttpExchange, code: Int, jsonBody: String) {
        val bytes = jsonBody.toByteArray(StandardCharsets.UTF_8)
        exchange.responseHeaders.set("Content-Type", "application/json")
        exchange.sendResponseHeaders(code, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}
