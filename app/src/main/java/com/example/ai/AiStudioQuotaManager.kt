package com.example.ai

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AiStudioQuota
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Manages server-aligned daily generation quotas for AKASH AI Super Studio.
 *
 * Rules:
 * Free Users:
 * - 6 Image generations / day
 * - 5 Video generations / day
 * - 2 Music/Audio generations / day
 *
 * Premium Users:
 * - 25 Image generations / day
 * - 15 Video generations / day
 * - 10 Music/Audio generations / day
 *
 * Only successful generations consume credits. Failed or aborted requests never consume quota.
 * Resets at 00:00 UTC daily.
 */
class AiStudioQuotaManager(private val context: Context?) {

    companion object {
        const val FREE_IMAGE_LIMIT = 6
        const val FREE_VIDEO_LIMIT = 5
        const val FREE_MUSIC_LIMIT = 2

        const val PREMIUM_IMAGE_LIMIT = 25
        const val PREMIUM_VIDEO_LIMIT = 15
        const val PREMIUM_MUSIC_LIMIT = 10

        private const val PREFS_NAME = "akash_ai_studio_quota_prefs"

        @Volatile
        private var instance: AiStudioQuotaManager? = null

        fun getInstance(context: Context?): AiStudioQuotaManager {
            return instance ?: synchronized(this) {
                instance ?: AiStudioQuotaManager(context?.applicationContext).also { instance = it }
            }
        }

        fun getUtcDateKey(): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf.format(Date())
        }
    }

    private val prefs: SharedPreferences? by lazy {
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _currentQuota = MutableStateFlow(
        AiStudioQuota(
            imageRemaining = FREE_IMAGE_LIMIT,
            imageTotal = FREE_IMAGE_LIMIT,
            videoRemaining = FREE_VIDEO_LIMIT,
            videoTotal = FREE_VIDEO_LIMIT,
            musicRemaining = FREE_MUSIC_LIMIT,
            musicTotal = FREE_MUSIC_LIMIT,
            resetDateUtc = getUtcDateKey(),
            isPremium = false
        )
    )
    val currentQuota: StateFlow<AiStudioQuota> = _currentQuota.asStateFlow()

    fun refreshQuota(userId: String, isPremium: Boolean): AiStudioQuota {
        val today = getUtcDateKey()
        val imageTotal = if (isPremium) PREMIUM_IMAGE_LIMIT else FREE_IMAGE_LIMIT
        val videoTotal = if (isPremium) PREMIUM_VIDEO_LIMIT else FREE_VIDEO_LIMIT
        val musicTotal = if (isPremium) PREMIUM_MUSIC_LIMIT else FREE_MUSIC_LIMIT

        val usedImages = prefs?.getInt("used_img_${userId}_$today", 0) ?: 0
        val usedVideos = prefs?.getInt("used_vid_${userId}_$today", 0) ?: 0
        val usedMusic = prefs?.getInt("used_mus_${userId}_$today", 0) ?: 0

        val quota = AiStudioQuota(
            imageRemaining = (imageTotal - usedImages).coerceAtLeast(0),
            imageTotal = imageTotal,
            videoRemaining = (videoTotal - usedVideos).coerceAtLeast(0),
            videoTotal = videoTotal,
            musicRemaining = (musicTotal - usedMusic).coerceAtLeast(0),
            musicTotal = musicTotal,
            resetDateUtc = today,
            isPremium = isPremium
        )
        _currentQuota.value = quota
        return quota
    }

    fun canGenerateImage(userId: String, isPremium: Boolean): Boolean {
        val q = refreshQuota(userId, isPremium)
        return q.imageRemaining > 0
    }

    fun canGenerateVideo(userId: String, isPremium: Boolean): Boolean {
        val q = refreshQuota(userId, isPremium)
        return q.videoRemaining > 0
    }

    fun canGenerateMusic(userId: String, isPremium: Boolean): Boolean {
        val q = refreshQuota(userId, isPremium)
        return q.musicRemaining > 0
    }

    /**
     * Consumes 1 image credit ONLY after generation succeeds.
     */
    fun consumeImageQuota(userId: String, isPremium: Boolean): Boolean {
        if (!canGenerateImage(userId, isPremium)) return false
        val today = getUtcDateKey()
        val key = "used_img_${userId}_$today"
        val current = prefs?.getInt(key, 0) ?: 0
        prefs?.edit()?.putInt(key, current + 1)?.apply()
        refreshQuota(userId, isPremium)
        return true
    }

    /**
     * Consumes 1 video credit ONLY after generation succeeds.
     */
    fun consumeVideoQuota(userId: String, isPremium: Boolean): Boolean {
        if (!canGenerateVideo(userId, isPremium)) return false
        val today = getUtcDateKey()
        val key = "used_vid_${userId}_$today"
        val current = prefs?.getInt(key, 0) ?: 0
        prefs?.edit()?.putInt(key, current + 1)?.apply()
        refreshQuota(userId, isPremium)
        return true
    }

    /**
     * Consumes 1 music credit ONLY after generation succeeds.
     */
    fun consumeMusicQuota(userId: String, isPremium: Boolean): Boolean {
        if (!canGenerateMusic(userId, isPremium)) return false
        val today = getUtcDateKey()
        val key = "used_mus_${userId}_$today"
        val current = prefs?.getInt(key, 0) ?: 0
        prefs?.edit()?.putInt(key, current + 1)?.apply()
        refreshQuota(userId, isPremium)
        return true
    }

    /**
     * Reset for unit testing
     */
    fun clearForTesting() {
        prefs?.edit()?.clear()?.apply()
    }
}
