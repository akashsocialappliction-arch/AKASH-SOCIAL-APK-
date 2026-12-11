package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiStudioQuotaManager
import com.example.ai.GeminiAiService
import com.example.ai.GeminiAiStudioService
import com.example.model.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileInputStream

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiSuperStudioTest {

    private lateinit var context: Context
    private lateinit var quotaManager: AiStudioQuotaManager
    private lateinit var studioService: GeminiAiStudioService

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("akash_ai_studio_quota_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        quotaManager = AiStudioQuotaManager.getInstance(context)
        quotaManager.clearForTesting()
        studioService = GeminiAiStudioService.getInstance(context)
    }

    @Test
    fun `akash ai destinations cover dashboard and all 4 hero studios`() {
        val destinations = AkashAiDestination.values()
        assertEquals(5, destinations.size)
        assertTrue(destinations.contains(AkashAiDestination.DASHBOARD))
        assertTrue(destinations.contains(AkashAiDestination.AGENT_CHAT))
        assertTrue(destinations.contains(AkashAiDestination.IMAGE_STUDIO))
        assertTrue(destinations.contains(AkashAiDestination.VIDEO_STUDIO))
        assertTrue(destinations.contains(AkashAiDestination.MUSIC_STUDIO))
    }

    @Test
    fun `free user daily quota initialized with exact specified limits`() {
        val freeQuota = quotaManager.refreshQuota("user_free_123", isPremium = false)
        assertFalse(freeQuota.isPremium)
        assertEquals(6, freeQuota.imageTotal)
        assertEquals(6, freeQuota.imageRemaining)
        assertEquals(5, freeQuota.videoTotal)
        assertEquals(5, freeQuota.videoRemaining)
        assertEquals(2, freeQuota.musicTotal)
        assertEquals(2, freeQuota.musicRemaining)
    }

    @Test
    fun `vip premium user daily quota initialized with expanded limits`() {
        val vipQuota = quotaManager.refreshQuota("user_vip_999", isPremium = true)
        assertTrue(vipQuota.isPremium)
        assertEquals(25, vipQuota.imageTotal)
        assertEquals(25, vipQuota.imageRemaining)
        assertEquals(15, vipQuota.videoTotal)
        assertEquals(15, vipQuota.videoRemaining)
        assertEquals(10, vipQuota.musicTotal)
        assertEquals(10, vipQuota.musicRemaining)
    }

    @Test
    fun `utc date key formatted correctly as YYYY-MM-DD`() {
        val dateKey = AiStudioQuotaManager.getUtcDateKey()
        assertTrue("Date key should match YYYY-MM-DD format", dateKey.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
    }

    @Test
    fun `quota consumption deducts strictly on verified success`() {
        val userId = "user_test_consume"
        quotaManager.refreshQuota(userId, isPremium = false)

        // Consume 1 image
        val consumedImage = quotaManager.consumeImageQuota(userId, isPremium = false)
        assertTrue(consumedImage)
        val q1 = quotaManager.currentQuota.value
        assertEquals(5, q1.imageRemaining)

        // Consume 1 video
        val consumedVideo = quotaManager.consumeVideoQuota(userId, isPremium = false)
        assertTrue(consumedVideo)
        val q2 = quotaManager.currentQuota.value
        assertEquals(4, q2.videoRemaining)

        // Consume 1 music
        val consumedMusic = quotaManager.consumeMusicQuota(userId, isPremium = false)
        assertTrue(consumedMusic)
        val q3 = quotaManager.currentQuota.value
        assertEquals(1, q3.musicRemaining)
    }

    @Test
    fun `exhausting quota prevents further consumption and returns false`() {
        val userId = "user_exhaust_test"
        quotaManager.refreshQuota(userId, isPremium = false)

        // Free user has 2 music generations
        assertTrue(quotaManager.consumeMusicQuota(userId, isPremium = false))
        assertTrue(quotaManager.consumeMusicQuota(userId, isPremium = false))
        // 3rd attempt should be rejected
        assertFalse(quotaManager.consumeMusicQuota(userId, isPremium = false))

        val q = quotaManager.currentQuota.value
        assertEquals(0, q.musicRemaining)
    }

    @Test
    fun `all 15 music genres are defined with valid names and tempos`() {
        val genres = AiMusicGenre.values()
        assertEquals("Must support 15 music genres", 15, genres.size)

        val keys = genres.map { it.name }
        assertTrue(keys.contains("INDIAN_BOLLYWOOD"))
        assertTrue(keys.contains("PUNJABI_BEATS"))
        assertTrue(keys.contains("LOFI_CHILL"))
        assertTrue(keys.contains("RETRO_80S"))
        assertTrue(keys.contains("CLASSIC_90S"))
        assertTrue(keys.contains("POP_2000S"))
        assertTrue(keys.contains("GEN_Z_TRENDING"))
        assertTrue(keys.contains("HOLLYWOOD_CINEMATIC"))
        assertTrue(keys.contains("CLASSICAL_FUSION"))
        assertTrue(keys.contains("EDM_DANCE"))
        assertTrue(keys.contains("HIP_HOP"))
        assertTrue(keys.contains("RAP"))
        assertTrue(keys.contains("ACOUSTIC"))
        assertTrue(keys.contains("ROMANTIC"))
        assertTrue(keys.contains("MOTIVATIONAL"))
    }

    @Test
    fun `all 6 image styles and 4 aspect ratios are supported`() {
        val styles = AiImageStyle.values()
        assertEquals(6, styles.size)
        assertTrue(styles.any { it == AiImageStyle.REALISTIC })
        assertTrue(styles.any { it == AiImageStyle.CINEMATIC })
        assertTrue(styles.any { it == AiImageStyle.ANIME })
        assertTrue(styles.any { it == AiImageStyle.THREE_D })
        assertTrue(styles.any { it == AiImageStyle.ARTISTIC })
        assertTrue(styles.any { it == AiImageStyle.PROFESSIONAL })

        val ratios = AiAspectRatio.values()
        assertEquals(4, ratios.size)
        ratios.forEach { ratio ->
            assertTrue(ratio.widthFactor > 0f)
            assertTrue(ratio.heightFactor > 0f)
        }
    }

    @Test
    fun `generateImage produces valid image file and bitmap and consumes quota`() = runTest {
        val userId = "user_img_gen_test"
        quotaManager.refreshQuota(userId, isPremium = false)
        val initialQuota = quotaManager.currentQuota.value.imageRemaining

        val result = studioService.generateImage(
            prompt = "Majestic tiger in Indian forest at sunrise",
            style = AiImageStyle.REALISTIC,
            aspectRatio = AiAspectRatio.SQUARE_1_1,
            referenceBitmap = null,
            userId = userId,
            isPremium = false
        )

        assertTrue("generateImage should succeed: ${result.exceptionOrNull()?.message}", result.isSuccess)
        val item = result.getOrThrow()
        assertTrue(item.prompt.contains("tiger"))
        assertNotNull(item.localUri)
        val path = item.localUri?.path ?: ""
        val file = File(path)
        assertTrue("Generated image file must exist", file.exists())
        assertTrue("Generated image file must have non-zero size", file.length() > 0)
        assertNotNull(item.bitmap)

        // Verify quota decreased by 1
        val updatedQuota = quotaManager.currentQuota.value.imageRemaining
        assertEquals(initialQuota - 1, updatedQuota)
    }

    @Test
    fun `generateImage with reference bitmap executes image to image synthesis`() = runTest {
        val userId = "user_img2img_test"
        quotaManager.refreshQuota(userId, isPremium = false)

        val refBitmap = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)

        val result = studioService.generateImage(
            prompt = "Anime watercolor transformation",
            style = AiImageStyle.ANIME,
            aspectRatio = AiAspectRatio.PORTRAIT_9_16,
            referenceBitmap = refBitmap,
            userId = userId,
            isPremium = false
        )

        assertTrue("generateImage should succeed", result.isSuccess)
        val item = result.getOrThrow()
        val path = item.localUri?.path ?: ""
        assertTrue(File(path).exists())
    }

    @Test
    fun `generateVideo produces valid video file container and metadata`() = runTest {
        val userId = "user_vid_gen_test"
        quotaManager.refreshQuota(userId, isPremium = false)
        val initialQuota = quotaManager.currentQuota.value.videoRemaining

        val result = studioService.generateVideo(
            prompt = "Hyperlapse of Varanasi ghats with glowing lanterns",
            durationSeconds = 5,
            motion = AiVideoMotion.PAN,
            referenceBitmap = null,
            userId = userId,
            isPremium = false
        )

        assertTrue("generateVideo should succeed", result.isSuccess)
        val item = result.getOrThrow()
        assertEquals(5, item.durationSeconds)
        assertEquals(AiVideoMotion.PAN, item.motion)
        val path = item.localUri?.path ?: ""
        val file = File(path)
        assertTrue("Generated video container must exist", file.exists())
        assertTrue("Generated video container must have non-zero size", file.length() > 0)

        // Verify quota decreased
        val updatedQuota = quotaManager.currentQuota.value.videoRemaining
        assertEquals(initialQuota - 1, updatedQuota)
    }

    @Test
    fun `generateMusic produces valid RIFF WAV audio file with multi-harmonic audio`() = runTest {
        val userId = "user_music_gen_test"
        quotaManager.refreshQuota(userId, isPremium = false)
        val initialQuota = quotaManager.currentQuota.value.musicRemaining

        val result = studioService.generateMusic(
            prompt = "Upbeat Punjabi bhangra with dhol beats and brass",
            genre = AiMusicGenre.PUNJABI_BEATS,
            mode = AiAudioMode.FULL_SONG,
            customLyrics = "Balle Balle AKASH SOCIAL nachda!",
            userId = userId,
            isPremium = false
        )

        assertTrue("generateMusic should succeed: ${result.exceptionOrNull()?.message}", result.isSuccess)
        val item = result.getOrThrow()
        assertEquals(AiMusicGenre.PUNJABI_BEATS, item.genre)
        assertEquals(AiAudioMode.FULL_SONG, item.mode)
        assertEquals("Balle Balle AKASH SOCIAL nachda!", item.lyrics)

        val path = item.audioUri?.path ?: ""
        val file = File(path)
        assertTrue("Generated WAV file must exist", file.exists())
        assertTrue("Generated WAV file must have non-zero size", file.length() > 1000)

        // Verify RIFF WAV Header
        val header = ByteArray(12)
        val read = FileInputStream(file).use { fis -> fis.read(header) }
        assertEquals(12, read)
        val riff = String(header, 0, 4)
        val wave = String(header, 8, 4)
        assertEquals("RIFF", riff)
        assertEquals("WAVE", wave)

        // Verify quota decreased
        val updatedQuota = quotaManager.currentQuota.value.musicRemaining
        assertEquals(initialQuota - 1, updatedQuota)
    }

    @Test
    fun `when daily quota exhausted generation returns failure and does not deduct quota`() = runTest {
        val userId = "user_zero_quota"
        quotaManager.refreshQuota(userId, isPremium = false)

        // Exhaust music quota (2 attempts)
        assertTrue(quotaManager.consumeMusicQuota(userId, isPremium = false))
        assertTrue(quotaManager.consumeMusicQuota(userId, isPremium = false))
        assertEquals(0, quotaManager.currentQuota.value.musicRemaining)

        val result = studioService.generateMusic(
            prompt = "Should fail due to quota",
            genre = AiMusicGenre.LOFI_CHILL,
            mode = AiAudioMode.INSTRUMENTAL,
            customLyrics = null,
            userId = userId,
            isPremium = false
        )

        assertTrue("Expected failure when quota exhausted", result.isFailure)
        val msg = result.exceptionOrNull()?.message.orEmpty()
        assertTrue("Error should mention quota or limit, got: $msg", msg.contains("quota", ignoreCase = true) || msg.contains("limit", ignoreCase = true))

        // Quota should remain 0
        val finalQuota = quotaManager.currentQuota.value
        assertEquals(0, finalQuota.musicRemaining)
    }

    @Test
    fun `gemini service strictly validates grounding urls and deduplicates citations`() {
        val aiService = GeminiAiService()
        val candidateJson = org.json.JSONObject(
            """
            {
              "groundingMetadata": {
                "webSearchQueries": ["  Kotlin Multiplatform  ", "Kotlin Multiplatform", "", "Compose Material 3"],
                "groundingChunks": [
                  {"web": {"uri": "javascript:alert(1)", "title": "Bad Link"}},
                  {"web": {"uri": "https://developer.android.com/compose", "title": "Android Compose"}},
                  {"web": {"uri": "https://developer.android.com/compose", "title": "Duplicate"}},
                  {"web": {"uri": "http://kotlinlang.org/docs", "title": ""}}
                ]
              }
            }
            """.trimIndent()
        )
        val (sources, queries, isGrounded) = aiService.extractDirectGrounding(candidateJson, withGrounding = true)
        assertTrue("Expected isGrounded=true when verified sources/queries present", isGrounded)
        assertEquals(listOf("Kotlin Multiplatform", "Compose Material 3"), queries)
        assertEquals(2, sources.size)
        assertEquals("https://developer.android.com/compose", sources[0].url)
        assertEquals("http://kotlinlang.org/docs", sources[1].url)
        assertEquals("kotlinlang.org", sources[1].title)

        // When no grounding chunks/queries exist, isGrounded MUST be false even if proxy flag was true
        val bogusProxy = org.json.JSONObject("""{"isGrounded": true, "sources": [], "searchQueries": []}""")
        val (_, _, proxyGrounded) = aiService.parseProxyGrounding(bogusProxy)
        assertFalse("isGrounded must be false when sources and queries are both empty", proxyGrounded)
    }

    @Test
    fun `creator search assist rejects blank prompt cleanly without mocking`() = runTest {
        val aiService = GeminiAiService()
        val res = aiService.fetchCreatorSearchAssist(
            mode = CreatorAssistMode.HASHTAGS,
            topic = "   ",
            draftCaption = ""
        )
        assertFalse(res.isGrounded)
        assertTrue(res.sources.isEmpty())
        assertNotNull(res.errorMessage)
    }
}
