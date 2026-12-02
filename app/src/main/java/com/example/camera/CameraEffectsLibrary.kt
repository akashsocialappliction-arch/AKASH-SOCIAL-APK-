package com.example.camera

/**
 * Professional Built-in Camera Effects Library for AKASH SOCIAL.
 * Covers all 12 requested categories with realistic adjustments.
 */
object CameraEffectsLibrary {

    val BUILT_IN_EFFECTS: List<CameraEffect> = listOf(
        // 1. TRENDING 🔥
        CameraEffect(
            id = "eff_trending_nagod_sunset",
            name = "Nagod Sunset",
            category = EffectCategory.TRENDING,
            description = "Rich amber glow with boosted highlights, capturing the royal dusk of MP",
            adjustment = EffectAdjustment(
                brightness = 0.05f,
                contrast = 1.15f,
                saturation = 1.35f,
                exposure = 0.05f,
                warmth = 0.55f,
                vignette = 0.25f,
                tintColorHex = "#20FFA500"
            )
        ),
        CameraEffect(
            id = "eff_trending_viral_glow",
            name = "Viral Glow",
            category = EffectCategory.TRENDING,
            description = "High-key skin smoothing with luminous halo around light sources",
            adjustment = EffectAdjustment(
                brightness = 0.12f,
                contrast = 1.05f,
                saturation = 1.1f,
                exposure = 0.08f,
                warmth = 0.15f,
                blur = 0.05f
            )
        ),
        CameraEffect(
            id = "eff_trending_bollywood_dream",
            name = "Bollywood Dream",
            category = EffectCategory.TRENDING,
            description = "Vibrant Indian cinema colors with golden undertones and punchy reds",
            adjustment = EffectAdjustment(
                brightness = 0.08f,
                contrast = 1.25f,
                saturation = 1.45f,
                warmth = 0.40f,
                vignette = 0.20f
            )
        ),
        CameraEffect(
            id = "eff_trending_clean_studio",
            name = "Clean Studio",
            category = EffectCategory.TRENDING,
            description = "Crisp, balanced creator lighting perfect for daily Reels and Stories",
            adjustment = EffectAdjustment(
                brightness = 0.04f,
                contrast = 1.12f,
                saturation = 1.08f,
                sharpness = 0.35f
            )
        ),

        // 2. CINEMATIC 🎬
        CameraEffect(
            id = "eff_cine_teal_orange",
            name = "Teal & Orange",
            category = EffectCategory.CINEMATIC,
            description = "Iconic Hollywood blockbuster palette separating skin tones from backgrounds",
            adjustment = EffectAdjustment(
                brightness = -0.02f,
                contrast = 1.30f,
                saturation = 1.25f,
                warmth = 0.25f,
                vignette = 0.35f
            )
        ),
        CameraEffect(
            id = "eff_cine_anamorphic_blue",
            name = "Anamorphic Blue",
            category = EffectCategory.CINEMATIC,
            description = "Cool sci-fi cinema flare tones with crisp deep blues and high contrast",
            adjustment = EffectAdjustment(
                contrast = 1.28f,
                saturation = 0.95f,
                warmth = -0.45f,
                vignette = 0.30f
            )
        ),
        CameraEffect(
            id = "eff_cine_blockbuster",
            name = "Blockbuster",
            category = EffectCategory.CINEMATIC,
            description = "Heavy shadows, cinematic grain feeling, and dramatic dynamic range",
            adjustment = EffectAdjustment(
                brightness = -0.05f,
                contrast = 1.40f,
                saturation = 1.15f,
                exposure = -0.05f,
                vignette = 0.40f
            )
        ),
        CameraEffect(
            id = "eff_cine_dawn",
            name = "Sci-Fi Dawn",
            category = EffectCategory.CINEMATIC,
            description = "Futuristic neon-tinted cinematic look with surreal violet undertones",
            adjustment = EffectAdjustment(
                contrast = 1.22f,
                saturation = 1.30f,
                warmth = -0.20f,
                vignette = 0.25f,
                tintColorHex = "#186A0DAD"
            )
        ),

        // 3. AESTHETIC 🌸
        CameraEffect(
            id = "eff_aes_pastel_dream",
            name = "Pastel Dream",
            category = EffectCategory.AESTHETIC,
            description = "Soft, muted highlights with gentle cotton candy tones",
            adjustment = EffectAdjustment(
                brightness = 0.15f,
                contrast = 0.90f,
                saturation = 0.85f,
                warmth = 0.10f
            )
        ),
        CameraEffect(
            id = "eff_aes_soft_rose",
            name = "Soft Rose",
            category = EffectCategory.AESTHETIC,
            description = "Delicate pink blush ambiance for cozy aesthetic photography",
            adjustment = EffectAdjustment(
                brightness = 0.08f,
                contrast = 1.02f,
                saturation = 1.12f,
                warmth = 0.30f,
                tintColorHex = "#20FF69B4"
            )
        ),
        CameraEffect(
            id = "eff_aes_ethereal_cream",
            name = "Ethereal Cream",
            category = EffectCategory.AESTHETIC,
            description = "Warm creamy whites with gentle organic highlights",
            adjustment = EffectAdjustment(
                brightness = 0.10f,
                contrast = 0.95f,
                saturation = 0.90f,
                warmth = 0.35f
            )
        ),
        CameraEffect(
            id = "eff_aes_cyber_minimal",
            name = "Cyber Minimal",
            category = EffectCategory.AESTHETIC,
            description = "Ultra-clean desaturated background with sharp crisp accents",
            adjustment = EffectAdjustment(
                contrast = 1.18f,
                saturation = 0.70f,
                sharpness = 0.40f
            )
        ),

        // 4. VINTAGE 📻
        CameraEffect(
            id = "eff_vin_retro_70s",
            name = "Retro 70s",
            category = EffectCategory.VINTAGE,
            description = "Warm golden nostalgic film with faded blacks and rich yellow greens",
            adjustment = EffectAdjustment(
                brightness = 0.06f,
                contrast = 1.10f,
                saturation = 1.15f,
                warmth = 0.50f,
                vignette = 0.30f
            )
        ),
        CameraEffect(
            id = "eff_vin_1984",
            name = "Warm 1984",
            category = EffectCategory.VINTAGE,
            description = "Classic analog cassette era film tone with gentle color bleed",
            adjustment = EffectAdjustment(
                brightness = 0.03f,
                contrast = 1.05f,
                saturation = 0.92f,
                warmth = 0.42f,
                vignette = 0.35f
            )
        ),
        CameraEffect(
            id = "eff_vin_amber_memoir",
            name = "Amber Memoir",
            category = EffectCategory.VINTAGE,
            description = "Deep sepia-amber romance with aged paper texture effect",
            adjustment = EffectAdjustment(
                brightness = -0.04f,
                contrast = 1.12f,
                saturation = 0.65f,
                warmth = 0.65f,
                vignette = 0.45f
            )
        ),
        CameraEffect(
            id = "eff_vin_polaroid_fade",
            name = "Instant Polaroid",
            category = EffectCategory.VINTAGE,
            description = "Lifted blacks and faded greens reminiscent of classic instant photos",
            adjustment = EffectAdjustment(
                brightness = 0.08f,
                contrast = 0.88f,
                saturation = 0.90f,
                warmth = 0.22f,
                vignette = 0.25f
            )
        ),

        // 5. PORTRAIT 👤
        CameraEffect(
            id = "eff_por_studio_soft",
            name = "Studio Soft",
            category = EffectCategory.PORTRAIT,
            description = "Flattering portrait lighting with gentle diffused shadows and natural tones",
            adjustment = EffectAdjustment(
                brightness = 0.06f,
                contrast = 1.06f,
                saturation = 1.08f,
                warmth = 0.12f,
                sharpness = 0.20f
            )
        ),
        CameraEffect(
            id = "eff_por_glamour_warm",
            name = "Glamour Warm",
            category = EffectCategory.PORTRAIT,
            description = "Sun-kissed bronze skin tones for fashion and beauty Reels",
            adjustment = EffectAdjustment(
                brightness = 0.08f,
                contrast = 1.15f,
                saturation = 1.20f,
                warmth = 0.45f
            )
        ),
        CameraEffect(
            id = "eff_por_porcelain_glow",
            name = "Porcelain Glow",
            category = EffectCategory.PORTRAIT,
            description = "High-clarity soft focus aesthetic that evens out complexion",
            adjustment = EffectAdjustment(
                brightness = 0.14f,
                contrast = 0.98f,
                saturation = 0.95f,
                warmth = 0.08f
            )
        ),
        CameraEffect(
            id = "eff_por_dramatic_rembrandt",
            name = "Dramatic Sculpt",
            category = EffectCategory.PORTRAIT,
            description = "Chiaroscuro depth separating the face with sculpted rim light",
            adjustment = EffectAdjustment(
                brightness = -0.06f,
                contrast = 1.35f,
                saturation = 1.05f,
                vignette = 0.50f
            )
        ),

        // 6. NATURE 🌿
        CameraEffect(
            id = "eff_nat_emerald_lush",
            name = "Emerald Lush",
            category = EffectCategory.NATURE,
            description = "Deep saturated greens and rich earth tones for outdoor landscapes",
            adjustment = EffectAdjustment(
                contrast = 1.20f,
                saturation = 1.40f,
                warmth = -0.10f,
                sharpness = 0.30f
            )
        ),
        CameraEffect(
            id = "eff_nat_forest_mist",
            name = "Forest Mist",
            category = EffectCategory.NATURE,
            description = "Mystical desaturated cool green tones with soft atmospheric depth",
            adjustment = EffectAdjustment(
                brightness = 0.04f,
                contrast = 0.95f,
                saturation = 0.85f,
                warmth = -0.30f
            )
        ),
        CameraEffect(
            id = "eff_nat_golden_hour",
            name = "Golden Hour",
            category = EffectCategory.NATURE,
            description = "Warm late afternoon sun rays cascading across natural scenery",
            adjustment = EffectAdjustment(
                brightness = 0.08f,
                contrast = 1.18f,
                saturation = 1.30f,
                warmth = 0.60f,
                vignette = 0.20f
            )
        ),
        CameraEffect(
            id = "eff_nat_vivid_flora",
            name = "Vivid Flora",
            category = EffectCategory.NATURE,
            description = "Amplifies petals, flower blossoms and outdoor garden colors",
            adjustment = EffectAdjustment(
                brightness = 0.05f,
                contrast = 1.22f,
                saturation = 1.50f,
                sharpness = 0.25f
            )
        ),

        // 7. NEON ⚡
        CameraEffect(
            id = "eff_neo_tokyo_night",
            name = "Tokyo Night",
            category = EffectCategory.NEON,
            description = "Cyan and magenta neon reflections against dark urban streets",
            adjustment = EffectAdjustment(
                brightness = -0.08f,
                contrast = 1.45f,
                saturation = 1.50f,
                warmth = -0.35f,
                vignette = 0.40f,
                tintColorHex = "#2000FFFF"
            )
        ),
        CameraEffect(
            id = "eff_neo_cyberpunk_violet",
            name = "Cyberpunk Violet",
            category = EffectCategory.NEON,
            description = "Electric ultraviolet and deep hot pink glow for nighttime clips",
            adjustment = EffectAdjustment(
                brightness = -0.05f,
                contrast = 1.38f,
                saturation = 1.45f,
                vignette = 0.35f,
                tintColorHex = "#25C800FF"
            )
        ),
        CameraEffect(
            id = "eff_neo_electric_lime",
            name = "Electric Lime",
            category = EffectCategory.NEON,
            description = "Vibrant radioactive neon lime accents with hyper-contrast",
            adjustment = EffectAdjustment(
                contrast = 1.35f,
                saturation = 1.40f,
                warmth = -0.15f,
                tintColorHex = "#1800FF66"
            )
        ),
        CameraEffect(
            id = "eff_neo_synthwave",
            name = "Neon Synth",
            category = EffectCategory.NEON,
            description = "80s outrun grid aesthetic with glowing purple and orange contrast",
            adjustment = EffectAdjustment(
                contrast = 1.40f,
                saturation = 1.35f,
                warmth = 0.25f,
                vignette = 0.45f,
                tintColorHex = "#20FF007F"
            )
        ),

        // 8. GLOW ✨
        CameraEffect(
            id = "eff_glo_dreamy_bloom",
            name = "Dreamy Bloom",
            category = EffectCategory.GLOW,
            description = "Silky diffusion blooming across bright lights and highlights",
            adjustment = EffectAdjustment(
                brightness = 0.16f,
                contrast = 0.92f,
                saturation = 1.15f,
                blur = 0.08f
            )
        ),
        CameraEffect(
            id = "eff_glo_golden_aura",
            name = "Golden Aura",
            category = EffectCategory.GLOW,
            description = "Shimmering golden halos radiating with warm luminescence",
            adjustment = EffectAdjustment(
                brightness = 0.12f,
                contrast = 1.10f,
                saturation = 1.25f,
                warmth = 0.55f,
                vignette = 0.18f
            )
        ),
        CameraEffect(
            id = "eff_glo_angel_light",
            name = "Angel Light",
            category = EffectCategory.GLOW,
            description = "Subtle heavenly overexposure for ethereal creative stories",
            adjustment = EffectAdjustment(
                brightness = 0.20f,
                contrast = 0.88f,
                saturation = 0.95f,
                exposure = 0.12f
            )
        ),
        CameraEffect(
            id = "eff_glo_starlight",
            name = "Starlight",
            category = EffectCategory.GLOW,
            description = "Pinpoint luminance boost creating sparkling jewel highlights",
            adjustment = EffectAdjustment(
                brightness = 0.08f,
                contrast = 1.25f,
                saturation = 1.20f,
                sharpness = 0.45f
            )
        ),

        // 9. FILM 🎞️
        CameraEffect(
            id = "eff_flm_kodak_portra",
            name = "Kodak Portra 400",
            category = EffectCategory.FILM,
            description = "Legendary warm skin tones, gentle highlights and organic fine grain",
            adjustment = EffectAdjustment(
                brightness = 0.04f,
                contrast = 1.08f,
                saturation = 1.08f,
                warmth = 0.28f,
                vignette = 0.15f
            )
        ),
        CameraEffect(
            id = "eff_flm_fuji_pro",
            name = "Fuji Pro 400H",
            category = EffectCategory.FILM,
            description = "Cool pastel tones with soft cyans and romantic film curve",
            adjustment = EffectAdjustment(
                brightness = 0.06f,
                contrast = 1.04f,
                saturation = 0.96f,
                warmth = -0.25f
            )
        ),
        CameraEffect(
            id = "eff_flm_super_8",
            name = "Super 8 Vintage",
            category = EffectCategory.FILM,
            description = "Warm retro home-movie nostalgia with heavy vignette and color shift",
            adjustment = EffectAdjustment(
                brightness = -0.02f,
                contrast = 1.22f,
                saturation = 1.10f,
                warmth = 0.45f,
                vignette = 0.50f
            )
        ),
        CameraEffect(
            id = "eff_flm_cinestill",
            name = "Cinestill 800T",
            category = EffectCategory.FILM,
            description = "Tungsten balanced cinematic night film with red halation glow",
            adjustment = EffectAdjustment(
                brightness = -0.04f,
                contrast = 1.30f,
                saturation = 1.18f,
                warmth = -0.30f,
                vignette = 0.35f,
                tintColorHex = "#15FF2200"
            )
        ),

        // 10. BLACK & WHITE 🌓
        CameraEffect(
            id = "eff_bw_noir_high_contrast",
            name = "Noir High-Contrast",
            category = EffectCategory.BLACK_AND_WHITE,
            description = "Deep inky blacks and brilliant silvers inspired by classic detective films",
            adjustment = EffectAdjustment(
                contrast = 1.65f,
                saturation = 0.0f,
                vignette = 0.40f,
                sharpness = 0.30f
            )
        ),
        CameraEffect(
            id = "eff_bw_silver_tone",
            name = "Silver Tone",
            category = EffectCategory.BLACK_AND_WHITE,
            description = "Smooth continuous tonal gradations mimicking fine art darkroom prints",
            adjustment = EffectAdjustment(
                brightness = 0.04f,
                contrast = 1.15f,
                saturation = 0.0f
            )
        ),
        CameraEffect(
            id = "eff_bw_monochrome_classic",
            name = "Monochrome Classic",
            category = EffectCategory.BLACK_AND_WHITE,
            description = "Balanced natural black and white for daily street photography",
            adjustment = EffectAdjustment(
                contrast = 1.25f,
                saturation = 0.0f
            )
        ),
        CameraEffect(
            id = "eff_bw_ilford_hp5",
            name = "Ilford HP5",
            category = EffectCategory.BLACK_AND_WHITE,
            description = "Gritty photojournalism aesthetic with punchy midtone contrast",
            adjustment = EffectAdjustment(
                brightness = -0.03f,
                contrast = 1.40f,
                saturation = 0.0f,
                sharpness = 0.40f
            )
        ),

        // 11. COLOR GRADING 🎨
        CameraEffect(
            id = "eff_cgr_matrix_green",
            name = "Matrix Green",
            category = EffectCategory.COLOR_GRADING,
            description = "Digital code aesthetic with distinct green midtone wash",
            adjustment = EffectAdjustment(
                contrast = 1.25f,
                saturation = 1.10f,
                warmth = -0.10f,
                tintColorHex = "#2000FF55"
            )
        ),
        CameraEffect(
            id = "eff_cgr_moody_teal",
            name = "Moody Teal",
            category = EffectCategory.COLOR_GRADING,
            description = "Dark brooding Nordic atmosphere with rich muted blue tones",
            adjustment = EffectAdjustment(
                brightness = -0.08f,
                contrast = 1.30f,
                saturation = 0.85f,
                warmth = -0.40f,
                vignette = 0.35f
            )
        ),
        CameraEffect(
            id = "eff_cgr_hollywood_warm",
            name = "Hollywood Warm",
            category = EffectCategory.COLOR_GRADING,
            description = "Golden hour grading standard in major feature films",
            adjustment = EffectAdjustment(
                brightness = 0.04f,
                contrast = 1.18f,
                saturation = 1.22f,
                warmth = 0.38f
            )
        ),
        CameraEffect(
            id = "eff_cgr_sunset_bronze",
            name = "Sunset Bronze",
            category = EffectCategory.COLOR_GRADING,
            description = "Rich copper and bronze gradients with refined skin luster",
            adjustment = EffectAdjustment(
                brightness = 0.02f,
                contrast = 1.24f,
                saturation = 1.30f,
                warmth = 0.50f,
                vignette = 0.25f
            )
        ),

        // 12. CREATIVE 🔮
        CameraEffect(
            id = "eff_cre_duotone_electric",
            name = "Duotone Electric",
            category = EffectCategory.CREATIVE,
            description = "Punchy two-tone posterization for album artwork and high-fashion clips",
            adjustment = EffectAdjustment(
                contrast = 1.70f,
                saturation = 1.60f,
                tintColorHex = "#28FF00AA"
            )
        ),
        CameraEffect(
            id = "eff_cre_infrared_dream",
            name = "Infrared Dream",
            category = EffectCategory.CREATIVE,
            description = "Simulates false-color infrared photography turning greens into cotton pink",
            adjustment = EffectAdjustment(
                brightness = 0.12f,
                contrast = 1.30f,
                saturation = 1.50f,
                warmth = 0.40f,
                tintColorHex = "#20FF1493"
            )
        ),
        CameraEffect(
            id = "eff_cre_pop_art",
            name = "Pop Art Color",
            category = EffectCategory.CREATIVE,
            description = "Warhol-inspired hyper-saturated comic book punch",
            adjustment = EffectAdjustment(
                brightness = 0.05f,
                contrast = 1.50f,
                saturation = 1.85f,
                sharpness = 0.40f
            )
        ),
        CameraEffect(
            id = "eff_cre_thermal_glow",
            name = "Thermal Glitch",
            category = EffectCategory.CREATIVE,
            description = "High-tech thermal imaging color spectrum simulation",
            adjustment = EffectAdjustment(
                contrast = 1.60f,
                saturation = 1.75f,
                warmth = 0.30f,
                tintColorHex = "#2000E5FF"
            )
        )
    )

    /**
     * Downloadable expansion packs available for offline caching and installation.
     */
    val DOWNLOADABLE_PACKS: List<EffectPack> = listOf(
        EffectPack(
            id = "pack_nagod_golden",
            name = "Nagod Golden Heritage Pack",
            category = EffectCategory.TRENDING,
            description = "4 authentic Central Indian heritage presets curated for historic architecture, royal palaces and river sunsets.",
            effectCount = 4,
            sizeBytes = 245 * 1024L,
            effects = listOf(
                CameraEffect("pack_nagod_fort_gold", "Fort Gold", EffectCategory.TRENDING, "Aged sandstone golden hour warmth", EffectAdjustment(brightness = 0.06f, contrast = 1.20f, saturation = 1.25f, warmth = 0.50f)),
                CameraEffect("pack_nagod_royal_velvet", "Royal Velvet", EffectCategory.TRENDING, "Deep crimson and gold prestige", EffectAdjustment(contrast = 1.28f, saturation = 1.35f, warmth = 0.30f, vignette = 0.30f)),
                CameraEffect("pack_nagod_panna_green", "Panna Emerald", EffectCategory.TRENDING, "Lush diamond valley woodland greens", EffectAdjustment(contrast = 1.18f, saturation = 1.40f, warmth = -0.15f)),
                CameraEffect("pack_nagod_monsoon_mist", "Monsoon Mist", EffectCategory.TRENDING, "Subtle overcast monsoon cloud mood", EffectAdjustment(brightness = 0.04f, contrast = 0.98f, saturation = 0.90f, warmth = -0.20f))
            )
        ),
        EffectPack(
            id = "pack_cyberpunk_nights",
            name = "Cyberpunk City Nights Pack",
            category = EffectCategory.NEON,
            description = "4 heavy neon contrast filters for electric city nightscapes and moody vehicle reels.",
            effectCount = 4,
            sizeBytes = 312 * 1024L,
            effects = listOf(
                CameraEffect("pack_cyber_laser_red", "Laser Red", EffectCategory.NEON, "Stark crimson beams piercing dark alleys", EffectAdjustment(contrast = 1.45f, saturation = 1.50f, tintColorHex = "#25FF0033")),
                CameraEffect("pack_cyber_aqua_haze", "Aqua Haze", EffectCategory.NEON, "Cool turquoise mist with deep shadows", EffectAdjustment(contrast = 1.35f, saturation = 1.25f, warmth = -0.45f)),
                CameraEffect("pack_cyber_vapor_grid", "Vapor Grid", EffectCategory.NEON, "80s retro synthwave violet gradient", EffectAdjustment(contrast = 1.40f, saturation = 1.40f, tintColorHex = "#20A855F7")),
                CameraEffect("pack_cyber_matrix_rain", "Terminal Code", EffectCategory.NEON, "High-contrast phosphor green glow", EffectAdjustment(contrast = 1.50f, saturation = 1.30f, tintColorHex = "#2022C55E"))
            )
        ),
        EffectPack(
            id = "pack_bollywood_classics",
            name = "Bollywood Classics Pack",
            category = EffectCategory.CINEMATIC,
            description = "4 golden-era film aesthetics celebrating iconic cinematic musicals and vibrant color spectacles.",
            effectCount = 4,
            sizeBytes = 280 * 1024L,
            effects = listOf(
                CameraEffect("pack_bolly_sholay_dust", "Cinema Dust", EffectCategory.CINEMATIC, "Gritty 70s action western warmth", EffectAdjustment(contrast = 1.22f, saturation = 1.15f, warmth = 0.55f, vignette = 0.35f)),
                CameraEffect("pack_bolly_chandni_romance", "Chandni Dream", EffectCategory.CINEMATIC, "Soft-focus snow & chiffon romance", EffectAdjustment(brightness = 0.14f, contrast = 0.92f, saturation = 1.10f, blur = 0.06f)),
                CameraEffect("pack_bolly_rangeela_pop", "Rangeela Pop", EffectCategory.CINEMATIC, "Hyper-saturated 90s dance burst", EffectAdjustment(contrast = 1.35f, saturation = 1.60f, sharpness = 0.25f)),
                CameraEffect("pack_bolly_noir_guru", "Vintage Studio Noir", EffectCategory.CINEMATIC, "Chiaroscuro darkroom drama", EffectAdjustment(contrast = 1.55f, saturation = 0f, sharpness = 0.30f))
            )
        ),
        EffectPack(
            id = "pack_creator_minimalist",
            name = "Minimalist Creator Pro Pack",
            category = EffectCategory.AESTHETIC,
            description = "4 studio-standard creator looks for clean lifestyle, desk setups and tech reviews.",
            effectCount = 4,
            sizeBytes = 198 * 1024L,
            effects = listOf(
                CameraEffect("pack_min_scandi_white", "Scandi White", EffectCategory.AESTHETIC, "Crisp whites with zero orange cast", EffectAdjustment(brightness = 0.08f, contrast = 1.08f, saturation = 0.88f, warmth = -0.10f)),
                CameraEffect("pack_min_matte_black", "Matte Carbon", EffectCategory.AESTHETIC, "Stealthy lifted blacks for tech gadgets", EffectAdjustment(contrast = 1.25f, saturation = 0.75f, sharpness = 0.35f)),
                CameraEffect("pack_min_warm_latte", "Warm Latte", EffectCategory.AESTHETIC, "Cozy coffee shop beige undertones", EffectAdjustment(brightness = 0.05f, contrast = 1.02f, saturation = 0.95f, warmth = 0.32f)),
                CameraEffect("pack_min_sharp_studio", "Studio 4K", EffectCategory.AESTHETIC, "Ultra-sharp clean detail for reviews", EffectAdjustment(contrast = 1.15f, saturation = 1.05f, sharpness = 0.50f))
            )
        )
    )
}
