package com.example.camera

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import org.json.JSONObject
import java.security.MessageDigest

/**
 * All 12 professional effect categories mandated by AKASH SOCIAL Camera Effects Studio.
 */
enum class EffectCategory(val displayName: String, val emoji: String) {
    TRENDING("Trending", "🔥"),
    CINEMATIC("Cinematic", "🎬"),
    AESTHETIC("Aesthetic", "🌸"),
    VINTAGE("Vintage", "📻"),
    PORTRAIT("Portrait", "👤"),
    NATURE("Nature", "🌿"),
    NEON("Neon", "⚡"),
    GLOW("Glow", "✨"),
    FILM("Film", "🎞️"),
    BLACK_AND_WHITE("Black & White", "🌓"),
    COLOR_GRADING("Color Grading", "🎨"),
    CREATIVE("Creative", "🔮");

    companion object {
        fun fromString(value: String): EffectCategory {
            return entries.find { it.name.equals(value, ignoreCase = true) || it.displayName.equals(value, ignoreCase = true) }
                ?: TRENDING
        }
    }
}

/**
 * Fine-grained image adjustment parameters for real-time live preview and photo/video post-processing.
 */
data class EffectAdjustment(
    val brightness: Float = 0f,       // -1.0 to 1.0 (0 is neutral)
    val contrast: Float = 1f,         // 0.0 to 2.0 (1 is neutral)
    val saturation: Float = 1f,       // 0.0 to 2.0 (1 is neutral)
    val exposure: Float = 0f,         // -1.0 to 1.0 (0 is neutral)
    val warmth: Float = 0f,           // -1.0 (cool blue) to 1.0 (warm amber)
    val sharpness: Float = 0f,        // 0.0 to 1.0
    val blur: Float = 0f,             // 0.0 to 1.0
    val vignette: Float = 0f,         // 0.0 to 1.0 (edge darkening)
    val tintColorHex: String = "#00000000", // Hex color overlay with alpha
    val intensity: Float = 1f         // 0.0 to 1.0 master intensity multiplier
) {
    /**
     * Converts adjustments into a hardware-accelerated 4x5 ColorMatrix for Jetpack Compose live viewfinder rendering.
     */
    fun toColorMatrix(): ColorMatrix {
        val eff = intensity.coerceIn(0f, 1f)

        // 1. Contrast calculation
        val c = 1f + (contrast - 1f) * eff
        val cOffset = (1f - c) * 128f

        // 2. Brightness & Exposure combined
        val b = ((brightness * 100f) + (exposure * 80f)) * eff

        // 3. Warmth adjustment (amber vs blue shift)
        val rWarmth = (warmth * 30f * eff)
        val bWarmth = (-warmth * 30f * eff)

        // 4. Base matrix with Contrast + Brightness + Warmth
        val array = floatArrayOf(
            c,  0f, 0f, 0f, cOffset + b + rWarmth,
            0f, c,  0f, 0f, cOffset + b,
            0f, 0f, c,  0f, cOffset + b + bWarmth,
            0f, 0f, 0f, 1f, 0f
        )
        val matrix = ColorMatrix(array)

        // 5. Saturation calculation (lerp towards luminance grayscale)
        if (saturation != 1f && eff > 0f) {
            val satMatrix = ColorMatrix()
            val satValue = 1f + (saturation - 1f) * eff
            satMatrix.setToSaturation(satValue.coerceAtLeast(0f))
            matrix.timesAssign(satMatrix)
        }

        return matrix
    }

    fun toJson(): JSONObject {
        val obj = JSONObject()
        obj.put("brightness", brightness.toDouble())
        obj.put("contrast", contrast.toDouble())
        obj.put("saturation", saturation.toDouble())
        obj.put("exposure", exposure.toDouble())
        obj.put("warmth", warmth.toDouble())
        obj.put("sharpness", sharpness.toDouble())
        obj.put("blur", blur.toDouble())
        obj.put("vignette", vignette.toDouble())
        obj.put("tintColorHex", tintColorHex)
        obj.put("intensity", intensity.toDouble())
        return obj
    }

    companion object {
        val NEUTRAL = EffectAdjustment()

        fun fromJson(obj: JSONObject): EffectAdjustment {
            return EffectAdjustment(
                brightness = obj.optDouble("brightness", 0.0).toFloat(),
                contrast = obj.optDouble("contrast", 1.0).toFloat(),
                saturation = obj.optDouble("saturation", 1.0).toFloat(),
                exposure = obj.optDouble("exposure", 0.0).toFloat(),
                warmth = obj.optDouble("warmth", 0.0).toFloat(),
                sharpness = obj.optDouble("sharpness", 0.0).toFloat(),
                blur = obj.optDouble("blur", 0.0).toFloat(),
                vignette = obj.optDouble("vignette", 0.0).toFloat(),
                tintColorHex = obj.optString("tintColorHex", "#00000000"),
                intensity = obj.optDouble("intensity", 1.0).toFloat()
            )
        }
    }
}

/**
 * Camera Effect representation inside the effects studio.
 */
data class CameraEffect(
    val id: String,
    val name: String,
    val category: EffectCategory,
    val description: String,
    val adjustment: EffectAdjustment,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false,
    val authorId: String = "",
    val authorName: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val version: Int = 1,
    val packId: String? = null
)

/**
 * Documented, versioned preset format used for device import/export and cross-device cloud synchronization.
 */
data class EffectPreset(
    val id: String,
    val name: String,
    val category: EffectCategory,
    val adjustment: EffectAdjustment,
    val authorId: String,
    val authorName: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val version: Int = 1,
    val formatVersion: String = "1.0",
    val checksum: String = ""
) {
    /**
     * Exports this preset into a standardized, validated JSON payload.
     */
    fun toJsonString(): String {
        val root = JSONObject()
        root.put("format", "AKASH_SOCIAL_PRESET")
        root.put("formatVersion", formatVersion)
        root.put("id", id)
        root.put("name", name)
        root.put("category", category.name)
        root.put("adjustment", adjustment.toJson())
        root.put("authorId", authorId)
        root.put("authorName", authorName)
        root.put("createdAtMs", createdAtMs)
        root.put("updatedAtMs", updatedAtMs)
        root.put("version", version)

        val computedChecksum = calculateChecksum(name, category.name, authorId, updatedAtMs)
        root.put("checksum", computedChecksum)
        return root.toString(2)
    }

    companion object {
        const val MAX_FILE_SIZE_BYTES = 1024 * 1024 // 1 MB safety ceiling

        fun calculateChecksum(name: String, category: String, authorId: String, timestamp: Long): String {
            val raw = "$name:$category:$authorId:$timestamp:akash_salt_2026"
            val digest = MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest(raw.toByteArray(Charsets.UTF_8))
            return hashBytes.joinToString("") { "%02x".format(it) }
        }

        /**
         * Validates and imports an incoming preset file with strict security and schema checks.
         * Returns Result.success or Result.failure with human-readable error reasons.
         */
        fun fromJsonString(jsonString: String): Result<EffectPreset> {
            if (jsonString.length > MAX_FILE_SIZE_BYTES) {
                return Result.failure(IllegalArgumentException("Preset file exceeds maximum allowed size (1MB)."))
            }

            return try {
                val root = JSONObject(jsonString)
                val format = root.optString("format")
                if (format != "AKASH_SOCIAL_PRESET") {
                    return Result.failure(IllegalArgumentException("Unsupported preset file header: '$format'. Expected 'AKASH_SOCIAL_PRESET'."))
                }

                val id = root.getString("id")
                val name = root.getString("name").trim()
                if (name.isEmpty() || name.length > 60) {
                    return Result.failure(IllegalArgumentException("Invalid preset name length (must be 1-60 characters)."))
                }

                val category = EffectCategory.fromString(root.optString("category", EffectCategory.CREATIVE.name))
                val adjObj = root.getJSONObject("adjustment")
                val adjustment = EffectAdjustment.fromJson(adjObj)
                val authorId = root.optString("authorId", "unknown")
                val authorName = root.optString("authorName", "Creator")
                val createdAtMs = root.optLong("createdAtMs", System.currentTimeMillis())
                val updatedAtMs = root.optLong("updatedAtMs", System.currentTimeMillis())
                val version = root.optInt("version", 1)
                val formatVersion = root.optString("formatVersion", "1.0")
                val checksum = root.optString("checksum", "")

                // Integrity check
                val expectedChecksum = calculateChecksum(name, category.name, authorId, updatedAtMs)
                if (checksum.isNotBlank() && checksum != expectedChecksum) {
                    return Result.failure(IllegalArgumentException("Preset checksum verification failed: file appears corrupted or tampered."))
                }

                val preset = EffectPreset(
                    id = id,
                    name = name,
                    category = category,
                    adjustment = adjustment,
                    authorId = authorId,
                    authorName = authorName,
                    createdAtMs = createdAtMs,
                    updatedAtMs = updatedAtMs,
                    version = version,
                    formatVersion = formatVersion,
                    checksum = expectedChecksum
                )
                Result.success(preset)
            } catch (e: Exception) {
                Result.failure(IllegalArgumentException("Corrupted or invalid preset structure: ${e.message}"))
            }
        }
    }
}

/**
 * Downloadable Effect Pack containing curated thematic filters.
 */
data class EffectPack(
    val id: String,
    val name: String,
    val category: EffectCategory,
    val description: String,
    val effectCount: Int,
    val sizeBytes: Long,
    val isDownloaded: Boolean = false,
    val downloadProgress: Float = 0f,
    val effects: List<CameraEffect> = emptyList()
)

/**
 * Cross-device Cloud Sync status representation.
 */
sealed class CloudSyncState {
    object Idle : CloudSyncState()
    object Syncing : CloudSyncState()
    data class Synced(val lastSyncTimeMs: Long) : CloudSyncState()
    object Offline : CloudSyncState()
    data class Error(val message: String) : CloudSyncState()
}
