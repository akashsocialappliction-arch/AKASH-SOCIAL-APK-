package com.example.media

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import com.example.model.HardwareMediaCapabilities

/**
 * Queries genuine Android MediaCodecList encoder capabilities instead of claiming
 * static or universal 4K HDR hardware export support across all devices.
 */
object MediaCapabilitiesHelper {

    fun probeDeviceVideoCapabilities(): HardwareMediaCapabilities {
        return try {
            val codecList = MediaCodecList(MediaCodecList.ALL_CODECS)
            val codecInfos = codecList.codecInfos ?: emptyArray()
            val encoders4k = mutableListOf<String>()
            val encodersHdr = mutableListOf<String>()

            val hdrProfiles = setOf(
                MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10,
                MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10
            ) + if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setOf(MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10Plus)
            } else {
                emptySet()
            }

            for (info in codecInfos) {
                if (!info.isEncoder) continue
                for (type in info.supportedTypes) {
                    val mime = type.lowercase()
                    if (mime != MediaFormat.MIMETYPE_VIDEO_HEVC.lowercase() &&
                        mime != MediaFormat.MIMETYPE_VIDEO_AVC.lowercase()
                    ) {
                        continue
                    }
                    val caps = try {
                        info.getCapabilitiesForType(type)
                    } catch (_: Exception) {
                        null
                    } ?: continue

                    val videoCaps = caps.videoCapabilities
                    val supportsUhd = videoCaps?.isSizeSupported(3840, 2160) == true
                    if (supportsUhd && info.name !in encoders4k) {
                        encoders4k.add(info.name)
                    }

                    if (mime == MediaFormat.MIMETYPE_VIDEO_HEVC.lowercase()) {
                        val hasHdrProfile = caps.profileLevels?.any { it.profile in hdrProfiles } == true
                        if (hasHdrProfile && supportsUhd && info.name !in encodersHdr) {
                            encodersHdr.add(info.name)
                        }
                    }
                }
            }

            val summary = buildString {
                if (encoders4k.isNotEmpty()) {
                    append("Device hardware/codec supports 3840×2160 encoding")
                } else {
                    append("Device codec list does not report 3840×2160 encoding (max 1080p recommended)")
                }
                append(" • ")
                if (encodersHdr.isNotEmpty()) {
                    append("10-bit HEVC HDR codec present (${encodersHdr.first()}); in-app uploads preserve original source streams up to 100 MB.")
                } else {
                    append("No 10-bit HEVC HDR encoder detected on this device; standard SDR export active.")
                }
            }

            HardwareMediaCapabilities(
                supports4kResolution = encoders4k.isNotEmpty(),
                supportsHevc10BitHdr = encodersHdr.isNotEmpty(),
                encoderNames4k = encoders4k,
                encoderNamesHdr = encodersHdr,
                pipelineSummary = summary
            )
        } catch (e: Exception) {
            HardwareMediaCapabilities(
                supports4kResolution = false,
                supportsHevc10BitHdr = false,
                pipelineSummary = "Unable to inspect MediaCodec encoders on this device; original-stream upload mode active."
            )
        }
    }
}
