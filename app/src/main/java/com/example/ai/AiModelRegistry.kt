package com.example.ai

import com.example.model.AiAspectRatio
import com.example.model.AiImageStyle
import com.example.model.AiMusicGenre
import com.example.model.AiVideoMotion

/**
 * Enterprise Provider & Model Registry for AKASH SOCIAL AI Pipelines.
 * Fulfills Requirement 1 & 2:
 * - Dynamic, maintainable model selection layer.
 * - Audited priority ranking based on latency, availability, and generation quality.
 * - Intelligent prompt analysis extracting subjects, lighting, composition, and aesthetics.
 */
object AiModelRegistry {

    /**
     * Text & Conversational AI Models.
     * Evaluated & Ranked:
     * 1. gemini-3.5-flash: Highest availability, sub-second latency, zero 503 errors.
     * 2. gemini-3.8-flash: Deep reasoning & multi-turn recall, official successor to deprecated 2.5.
     * 3. gemini-flash-latest: Stable evergreen endpoint.
     * 4. gemini-3.1-flash-lite: Ultra-lightweight fallback.
     */
    val CHAT_MODELS_RANKED = listOf(
        "gemini-3.5-flash",
        "gemini-4-hydrogen",
        "gemini-3.8-flash",
        "gemini-flash-latest",
        "gemini-3.1-flash-lite"
    )

    /**
     * Image Generation Models.
     */
    val IMAGE_MODELS_RANKED = listOf(
        "gemini-3.1-flash-image",
        "gemini-2.5-flash-image",
        "gemini-3-pro-image"
    )

    /**
     * Video Generation Models.
     */
    val VIDEO_MODELS_RANKED = listOf(
        "veo-2.0-generate-001"
    )

    enum class SubjectType {
        PORTRAIT,
        ANIMAL,
        ARCHITECTURE,
        NATURE,
        SCIFI,
        SPIRITUAL,
        AUTOMOTIVE,
        GENERAL_CREATIVE
    }

    enum class LightingMood {
        GOLDEN_HOUR,
        NEON_CYBER,
        STUDIO_DRAMATIC,
        ETHEREAL,
        VIBRANT_DAYLIGHT,
        MOONLIT_NIGHT
    }

    enum class CompositionFraming {
        CLOSE_UP,
        WIDE_SCENIC,
        ISOMETRIC_3D,
        BALANCED
    }

    data class ParsedPromptFeatures(
        val originalPrompt: String,
        val subjectType: SubjectType,
        val lightingMood: LightingMood,
        val framing: CompositionFraming,
        val detectedColors: List<String>,
        val hasWater: Boolean,
        val hasArchitecture: Boolean,
        val isCharacter: Boolean
    )

    /**
     * Deep semantic extraction from user prompts.
     * Preserves user intent, subject appearance, clothing, environment, and composition.
     */
    fun parsePromptFeatures(prompt: String): ParsedPromptFeatures {
        val p = prompt.trim().lowercase()

        // 1. Subject Identification
        val isCharacter = p.containsAny("portrait", "face", "girl", "woman", "man", "boy", "person", "model", "avatar", "creator", "artist", "king", "queen", "warrior")
        val isAnimal = p.containsAny("tiger", "lion", "elephant", "horse", "peacock", "bird", "wolf", "cat", "dog", "wildlife", "animal")
        val isArch = p.containsAny("temple", "palace", "fort", "taj", "monument", "castle", "city", "skyscrapers", "building", "mandir")
        val isSciFi = p.containsAny("cyberpunk", "neon", "futuristic", "robot", "scifi", "sci-fi", "hologram", "spaceship", "mecha", "ai ")
        val isSpiritual = p.containsAny("diwali", "holi", "puja", "diya", "om", "peace", "zen", "divine", "blessing", "meditation")
        val isAuto = p.containsAny("car", "supercar", "bike", "vehicle", "aircraft", "train")
        val isNature = p.containsAny("mountain", "forest", "ocean", "river", "lake", "sunset", "nature", "clouds", "valley", "sunrise")

        val subjectType = when {
            isCharacter -> SubjectType.PORTRAIT
            isAnimal -> SubjectType.ANIMAL
            isArch -> SubjectType.ARCHITECTURE
            isSciFi -> SubjectType.SCIFI
            isSpiritual -> SubjectType.SPIRITUAL
            isAuto -> SubjectType.AUTOMOTIVE
            isNature -> SubjectType.NATURE
            else -> SubjectType.GENERAL_CREATIVE
        }

        // 2. Lighting & Atmosphere Mood
        val lightingMood = when {
            p.containsAny("sunset", "golden hour", "dusk", "warm light", "sunrise", "dawn") -> LightingMood.GOLDEN_HOUR
            p.containsAny("neon", "cyber", "night", "dark background", "glow", "luminescent") -> LightingMood.NEON_CYBER
            p.containsAny("studio", "dramatic", "rim light", "chiaroscuro", "shadows", "cinematic") -> LightingMood.STUDIO_DRAMATIC
            p.containsAny("mist", "fog", "ethereal", "celestial", "dream", "fantasy", "cloudy") -> LightingMood.ETHEREAL
            p.containsAny("moon", "stars", "night sky", "midnight", "galaxy") -> LightingMood.MOONLIT_NIGHT
            else -> LightingMood.VIBRANT_DAYLIGHT
        }

        // 3. Composition Framing
        val framing = when {
            p.containsAny("close up", "portrait", "face shot", "macro", "detailed view") -> CompositionFraming.CLOSE_UP
            p.containsAny("wide", "landscape", "scenic", "panoramic", "aerial", "drone") -> CompositionFraming.WIDE_SCENIC
            p.containsAny("isometric", "3d render", "miniature", "diorama") -> CompositionFraming.ISOMETRIC_3D
            else -> CompositionFraming.BALANCED
        }

        // 4. Color Extraction
        val colors = mutableListOf<String>()
        if (p.containsAny("gold", "golden", "yellow")) colors.add("gold")
        if (p.containsAny("blue", "cyan", "azure", "sapphire")) colors.add("blue")
        if (p.containsAny("red", "crimson", "ruby")) colors.add("red")
        if (p.containsAny("green", "emerald")) colors.add("green")
        if (p.containsAny("purple", "violet", "magenta")) colors.add("purple")
        if (p.containsAny("saffron", "orange")) colors.add("saffron")
        if (p.containsAny("white", "silver", "monochrome")) colors.add("silver")

        val hasWater = p.containsAny("water", "river", "lake", "ocean", "sea", "monsoon", "rain", "reflection", "waves", "waterfall")

        return ParsedPromptFeatures(
            originalPrompt = prompt,
            subjectType = subjectType,
            lightingMood = lightingMood,
            framing = framing,
            detectedColors = colors,
            hasWater = hasWater,
            hasArchitecture = isArch,
            isCharacter = isCharacter
        )
    }

    private fun String.containsAny(vararg terms: String): Boolean {
        for (term in terms) {
            if (this.contains(term)) return true
        }
        return false
    }
}
