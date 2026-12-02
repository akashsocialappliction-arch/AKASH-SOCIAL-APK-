package com.example.model

import android.graphics.Bitmap
import android.net.Uri

enum class AkashAiDestination {
    DASHBOARD,
    AGENT_CHAT,
    IMAGE_STUDIO,
    VIDEO_STUDIO,
    MUSIC_STUDIO
}

enum class AiImageStyle(val displayName: String, val promptModifier: String) {
    REALISTIC("Realistic", "photorealistic, 8k resolution, authentic lighting, hyper-detailed, Hasselblad photography"),
    CINEMATIC("Cinematic", "cinematic lighting, anamorphic lens, 35mm film grain, dynamic color grading, dramatic composition"),
    ANIME("Anime", "modern anime style, vibrant colors, Makoto Shinkai aesthetic, clean linework, atmospheric lighting"),
    THREE_D("3D Render", "Unreal Engine 5 render, Octane render, raytraced subsurface scattering, smooth 3D surfaces"),
    ARTISTIC("Artistic", "masterpiece oil on canvas, expressive brush strokes, rich textured impasto, artistic composition"),
    PROFESSIONAL("Professional", "commercial studio lighting, clean background, sharp focus, magazine editorial quality");

    companion object {
        fun fromString(name: String): AiImageStyle =
            values().firstOrNull { it.name.equals(name, ignoreCase = true) } ?: REALISTIC
    }
}

enum class AiAspectRatio(val displayName: String, val ratioLabel: String, val widthFactor: Float, val heightFactor: Float) {
    SQUARE_1_1("1:1 Square", "1:1", 1f, 1f),
    PORTRAIT_9_16("9:16 Reel / Story", "9:16", 9f, 16f),
    LANDSCAPE_16_9("16:9 Cinema", "16:9", 16f, 9f),
    STANDARD_4_3("4:3 Classic", "4:3", 4f, 3f);

    companion object {
        fun fromString(name: String): AiAspectRatio =
            values().firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SQUARE_1_1
    }
}

data class GeneratedImageItem(
    val id: String,
    val prompt: String,
    val style: AiImageStyle,
    val aspectRatio: AiAspectRatio,
    val imageUrl: String? = null,
    val localUri: Uri? = null,
    val bitmap: Bitmap? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val authorId: String = "user_akash_dev",
    val isShared: Boolean = false
)

enum class AiVideoMotion(val displayName: String) {
    PAN("Cinematic Pan"),
    ORBIT("360° Orbit"),
    DRONE("Drone Zoom"),
    STATIC("Static Lens")
}

enum class AiVideoStatus {
    IDLE,
    QUEUED,
    PROCESSING,
    COMPLETED,
    FAILED
}

data class GeneratedVideoItem(
    val id: String,
    val prompt: String,
    val durationSeconds: Int = 5,
    val motion: AiVideoMotion = AiVideoMotion.PAN,
    val videoUrl: String? = null,
    val localUri: Uri? = null,
    val status: AiVideoStatus = AiVideoStatus.IDLE,
    val progress: Float = 0f,
    val statusMessage: String = "",
    val timestampMs: Long = System.currentTimeMillis(),
    val authorId: String = "user_akash_dev",
    val errorMessage: String? = null
)

enum class AiMusicGenre(val displayName: String, val bpm: Int, val description: String) {
    RETRO_80S("80s Retro Beats", 115, "Vintage synthwave, nostalgic drums, analog chorus"),
    CLASSIC_90S("90s Classic Beats", 92, "Golden era boom-bap, warm vinyl dust, soulful piano"),
    POP_2000S("2000s Pop & Dance", 126, "Punchy pop bass, bright staccato synths, dance hook"),
    GEN_Z_TRENDING("Gen-Z Trending", 135, "Hyper-pop energy, 808 glides, viral rhythm"),
    INDIAN_BOLLYWOOD("Bollywood Original", 100, "Rich dholak & tabla, melodic strings, festive warmth"),
    HOLLYWOOD_CINEMATIC("Hollywood Cinematic", 80, "Symphonic brass, epic percussion, dramatic orchestral sweep"),
    PUNJABI_BEATS("Punjabi Beats", 104, "High-energy dhol, tumbi riffs, vibrant bhangra groove"),
    CLASSICAL_FUSION("Classical Fusion", 88, "Sitar & flute harmonies fused with modern ambient pads"),
    LOFI_CHILL("Lo-Fi Chill", 78, "Relaxing dusty Rhodes keys, soft rain ambience, tape wobble"),
    EDM_DANCE("EDM Festival", 128, "Massive supersaw drop, energetic four-on-the-floor beat"),
    HIP_HOP("Hip-Hop Studio", 90, "Crisp trap hi-hats, deep sub-bass, atmospheric keys"),
    RAP("AI Rap Flow", 96, "Fast cadenced rhythmic beat tailored for vocal delivery"),
    ACOUSTIC("Acoustic Warmth", 85, "Organic nylon guitar plucks, gentle shaker, intimate mood"),
    ROMANTIC("Romantic Melodies", 72, "Soulful piano arpeggios, warm cello, tender acoustic tone"),
    MOTIVATIONAL("Motivational Anthem", 118, "Staccato strings, triumphant brass, ascending crescendo");

    companion object {
        fun fromString(name: String): AiMusicGenre =
            values().firstOrNull { it.name.equals(name, ignoreCase = true) } ?: LOFI_CHILL
    }
}

enum class AiAudioMode(val displayName: String) {
    FULL_SONG("Complete Original Song (Vocals & Beats)"),
    INSTRUMENTAL("Instrumental Beats"),
    RAP("AI Rap Generator"),
    VOICE_OVER("Voice-Over & Text-to-Speech"),
    SOUND_FX("Sound Effects")
}

data class GeneratedMusicItem(
    val id: String,
    val title: String,
    val prompt: String,
    val lyrics: String,
    val genre: AiMusicGenre,
    val mode: AiAudioMode,
    val durationSeconds: Int = 30,
    val audioUri: Uri? = null,
    val waveform: List<Float> = emptyList(),
    val isPlaying: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
    val authorId: String = "user_akash_dev"
)

data class AiStudioQuota(
    val imageRemaining: Int,
    val imageTotal: Int,
    val videoRemaining: Int,
    val videoTotal: Int,
    val musicRemaining: Int,
    val musicTotal: Int,
    val resetDateUtc: String,
    val isPremium: Boolean
)
