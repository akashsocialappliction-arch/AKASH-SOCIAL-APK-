package com.example.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.R
import kotlin.math.abs

/**
 * Centralized Media3 ExoPlayer builder and URI resolver for AKASH SOCIAL.
 * - Configures HTTP redirects and standard User-Agent headers to prevent 403/redirect failures.
 * - Automatically maps default/sunset sample URLs (e.g. gtv-videos-bucket/sample) to bundled
 *   offline-safe H.264/AAC MP4 resources in res/raw so playback never triggers HTTP 403 errors.
 */
object MediaPlaybackHelper {

    private const val MEDIA_USER_AGENT = "AkashSocial/2.0 (Android; Media3 ExoPlayer)"

    private val BUNDLED_SAMPLE_RES_IDS = intArrayOf(
        R.raw.reel_sample_gaming,
        R.raw.reel_sample_creative,
        R.raw.reel_sample_vibes
    )

    @OptIn(UnstableApi::class)
    fun createExoPlayer(context: Context): ExoPlayer {
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(MEDIA_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)

        val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
    }

    fun isDeadSampleVideoUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val normalized = rawUrl.trim().lowercase()
        return normalized.contains("gtv-videos-bucket/sample/")
    }

    fun getBundledSampleVideoUri(context: Context, key: String = ""): Uri {
        val idx = abs(key.hashCode()) % BUNDLED_SAMPLE_RES_IDS.size
        val resId = BUNDLED_SAMPLE_RES_IDS[idx]
        return Uri.parse("android.resource://${context.packageName}/$resId")
    }

    fun resolvePlayableVideoUri(
        context: Context,
        rawUri: String?,
        fallbackKey: String = ""
    ): Uri {
        val clean = rawUri?.trim().orEmpty()
        if (clean.isEmpty() || isDeadSampleVideoUrl(clean)) {
            return getBundledSampleVideoUri(context, fallbackKey.ifBlank { clean })
        }
        if (clean.startsWith("/")) {
            return Uri.parse(VideoMediaRepository.resolveHttpEndpoint(clean))
        }
        return Uri.parse(clean)
    }

    @OptIn(UnstableApi::class)
    fun describePlaybackError(error: PlaybackException): String {
        var cause: Throwable? = error.cause
        while (cause != null) {
            if (cause is HttpDataSource.InvalidResponseCodeException) {
                return when (cause.responseCode) {
                    403 -> "Media access denied (HTTP 403). Source may require authorization or be unavailable."
                    404 -> "Video file not found on server (HTTP 404)."
                    else -> "Media server returned HTTP ${cause.responseCode}."
                }
            }
            if (cause is HttpDataSource.HttpDataSourceException) {
                return "Unable to stream video. Check your network connection and retry."
            }
            cause = cause.cause
        }
        return "Video playback error: ${error.localizedMessage ?: "Network or format issue"}"
    }
}
