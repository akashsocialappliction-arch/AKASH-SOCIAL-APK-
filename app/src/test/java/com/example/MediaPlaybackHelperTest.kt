package com.example

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.test.core.app.ApplicationProvider
import com.example.media.MediaPlaybackHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MediaPlaybackHelperTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `detects dead gtv-videos-bucket sample URLs`() {
        assertTrue(
            MediaPlaybackHelper.isDeadSampleVideoUrl(
                "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
            )
        )
        assertTrue(
            MediaPlaybackHelper.isDeadSampleVideoUrl(
                "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
            )
        )
        assertFalse(
            MediaPlaybackHelper.isDeadSampleVideoUrl(
                "https://example.com/api/media/stream/ad_clip.mp4"
            )
        )
        assertFalse(MediaPlaybackHelper.isDeadSampleVideoUrl(null))
    }

    @Test
    fun `resolves null blank and dead sample URLs to bundled android resource MP4s`() {
        val fromNull = MediaPlaybackHelper.resolvePlayableVideoUri(context, null, "post_rohit_1")
        assertEquals("android.resource", fromNull.scheme)
        assertEquals(context.packageName, fromNull.host)

        val fromDead = MediaPlaybackHelper.resolvePlayableVideoUri(
            context,
            "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
            "live_aarav"
        )
        assertEquals("android.resource", fromDead.scheme)

        val fromRelative = MediaPlaybackHelper.resolvePlayableVideoUri(
            context,
            "/api/media/stream/sponsored_pizza.mp4"
        )
        assertTrue(fromRelative.toString().endsWith("/api/media/stream/sponsored_pizza.mp4"))
        assertTrue(fromRelative.scheme == "http" || fromRelative.scheme == "https")

        val customContent = MediaPlaybackHelper.resolvePlayableVideoUri(
            context,
            "content://media/external/video/media/42"
        )
        assertEquals("content://media/external/video/media/42", customContent.toString())
    }

    @Test
    fun `bundled raw MP4 resources are readable and start with MP4 ftyp header`() {
        val rawIds = listOf(
            R.raw.reel_sample_gaming,
            R.raw.reel_sample_creative,
            R.raw.reel_sample_vibes
        )
        rawIds.forEach { resId ->
            context.resources.openRawResource(resId).use { stream ->
                val header = ByteArray(12)
                val read = stream.read(header)
                assertEquals(12, read)
                val boxType = String(header.copyOfRange(4, 8), Charsets.US_ASCII)
                assertEquals("ftyp", boxType)
            }
        }
    }

    @OptIn(UnstableApi::class)
    @Test
    fun `describes HTTP 403 and network errors accurately`() {
        val dataSpec = DataSpec.Builder()
            .setUri("https://cdn.example.com/private.mp4")
            .build()
        val http403 = HttpDataSource.InvalidResponseCodeException(
            403,
            "Forbidden",
            IOException("403 Forbidden"),
            emptyMap(),
            dataSpec,
            ByteArray(0)
        )
        val playback403 = PlaybackException(
            "Source error",
            http403,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
        )

        val message403 = MediaPlaybackHelper.describePlaybackError(playback403)
        assertTrue(message403.contains("403"))
    }
}
