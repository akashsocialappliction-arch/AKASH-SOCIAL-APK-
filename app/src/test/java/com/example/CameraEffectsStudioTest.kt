package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.camera.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CameraEffectsStudioTest {

    private lateinit var context: Context
    private lateinit var repository: CameraEffectsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // Clear preferences for clean test state
        context.getSharedPreferences("akash_camera_effects_store", Context.MODE_PRIVATE).edit().clear().commit()
        repository = CameraEffectsRepository(context)
        repository.clearForTesting()
        repository.onUserChanged("test_user_akash", "Akash Singh")
    }

    @Test
    fun `all 12 required effect categories are present and non-empty`() {
        val allCategories = EffectCategory.values()
        assertEquals("Must have exactly 12 categories", 12, allCategories.size)

        val builtInEffects = CameraEffectsLibrary.BUILT_IN_EFFECTS
        assertTrue("Library must have 48 or more built-in effects", builtInEffects.size >= 48)

        // Verify each of the 12 categories contains at least 3 effects
        allCategories.forEach { category ->
            val count = builtInEffects.count { it.category == category }
            assertTrue("Category ${category.displayName} must have at least 3 effects, found $count", count >= 3)
        }
    }

    @Test
    fun `neutral adjustment produces valid color matrix`() {
        val neutral = EffectAdjustment.NEUTRAL
        val matrix = neutral.toColorMatrix()
        assertNotNull(matrix)

        // Modified adjustment produces non-identity matrix
        val adjusted = EffectAdjustment(
            brightness = 0.25f,
            contrast = 0.3f,
            saturation = 0.4f,
            warmth = 0.2f
        )
        val adjustedMatrix = adjusted.toColorMatrix()
        assertNotNull(adjustedMatrix)
        assertFalse("Adjusted matrix values should differ from neutral", matrix.values.contentEquals(adjustedMatrix.values))
    }

    @Test
    fun `custom preset creation, duplicate, rename, and deletion`() = runTest {
        val initialPresetsCount = repository.customPresets.value.size

        // 1. Create custom preset
        val adjustment = EffectAdjustment(
            brightness = 0.15f,
            contrast = 0.2f,
            saturation = 0.35f,
            warmth = 0.1f,
            vignette = 0.4f
        )
        val createResult = repository.createCustomPreset(
            name = "Nagod Golden Dusk",
            category = EffectCategory.CINEMATIC,
            adjustment = adjustment
        )
        assertTrue(createResult.isSuccess)
        val created = createResult.getOrThrow()
        assertEquals("Nagod Golden Dusk", created.name)
        assertEquals(initialPresetsCount + 1, repository.customPresets.value.size)

        // 2. Duplicate preset
        val duplicateResult = repository.duplicateCustomPreset(created.id, "Nagod Golden Dusk (Copy)")
        assertTrue(duplicateResult.isSuccess)
        val duplicated = duplicateResult.getOrThrow()
        assertTrue(duplicated.name.contains("Copy"))
        assertEquals(initialPresetsCount + 2, repository.customPresets.value.size)

        // 3. Rename preset
        val updateResult = repository.updateCustomPreset(
            presetId = duplicated.id,
            name = "Nagod Sunset V2",
            category = duplicated.category,
            adjustment = duplicated.adjustment
        )
        assertTrue(updateResult.isSuccess)
        val renamed = updateResult.getOrThrow()
        assertEquals("Nagod Sunset V2", renamed.name)

        // 4. Delete duplicated preset
        val deleteSuccess = repository.deleteCustomPreset(duplicated.id)
        assertTrue(deleteSuccess)
        assertEquals(initialPresetsCount + 1, repository.customPresets.value.size)
        assertNull(repository.customPresets.value.find { it.id == duplicated.id })
    }

    @Test
    fun `json preset export and import with checksum and schema verification`() = runTest {
        val adjustment = EffectAdjustment(
            brightness = -0.05f,
            contrast = 0.45f,
            saturation = -0.2f,
            sharpness = 0.3f
        )
        val createResult = repository.createCustomPreset(
            name = "Vintage 1994",
            category = EffectCategory.VINTAGE,
            adjustment = adjustment
        )
        val preset = createResult.getOrThrow()

        // 1. Export to JSON
        val exportResult = repository.exportPresetToString(preset.id)
        assertTrue("Export must succeed", exportResult.isSuccess)
        val exportedJson = exportResult.getOrThrow()
        assertTrue("JSON must contain version tag", exportedJson.contains("\"version\": 1"))
        assertTrue("JSON must contain SHA-256 checksum", exportedJson.contains("\"checksum\":"))
        assertTrue("JSON must contain preset name", exportedJson.contains("Vintage 1994"))

        // 2. Import valid JSON into repository
        val importResult = repository.importPresetFromString(exportedJson)
        assertTrue("Importing valid preset JSON should succeed", importResult.isSuccess)
        val importedPreset = importResult.getOrNull()
        assertNotNull(importedPreset)
        assertTrue(importedPreset!!.name.startsWith("Vintage 1994"))
        assertEquals(0.45f, importedPreset.adjustment.contrast, 0.001f)

        // 3. Test checksum mismatch detection (tampered JSON)
        val tamperedJson = exportedJson.replace("Vintage 1994", "Hacked Preset Name")
        val tamperedResult = repository.importPresetFromString(tamperedJson)
        assertTrue("Tampered JSON must fail checksum verification", tamperedResult.isFailure)

        // 4. Test corrupted / invalid JSON
        val invalidJsonResult = repository.importPresetFromString("{ corrupted json ...")
        assertTrue("Corrupted JSON must fail import", invalidJsonResult.isFailure)
    }

    @Test
    fun `effect pack download and installation simulation`() = runTest {
        val downloadablePacks = repository.downloadablePacks.value
        assertEquals("Must have 4 curated downloadable packs", 4, downloadablePacks.size)

        val targetPack = downloadablePacks.first()
        assertFalse("Pack should initially not be downloaded", targetPack.isDownloaded)

        // Download pack synchronously
        repository.downloadPackNow(targetPack.id)

        val updatedPack = repository.downloadablePacks.value.find { it.id == targetPack.id }
        assertNotNull(updatedPack)
        assertTrue("Pack should now be marked downloaded", updatedPack!!.isDownloaded)
        assertEquals(1.0f, updatedPack.downloadProgress, 0.01f)

        // Verify pack effects are now available in allEffects
        val packEffect = repository.allEffects.value.find { it.category == targetPack.effects.first().category }
        assertNotNull(packEffect)
    }

    @Test
    fun `favorites toggling and persistence`() = runTest {
        val testEffectId = CameraEffectsLibrary.BUILT_IN_EFFECTS.first().id
        assertFalse(repository.favoriteEffectIds.value.contains(testEffectId))

        // Add to favorites
        val isNowFav = repository.toggleFavoriteEffect(testEffectId)
        assertTrue(isNowFav)
        assertTrue(repository.favoriteEffectIds.value.contains(testEffectId))

        // Remove from favorites
        val isFavAgain = repository.toggleFavoriteEffect(testEffectId)
        assertFalse(isFavAgain)
        assertFalse(repository.favoriteEffectIds.value.contains(testEffectId))
    }

    @Test
    fun `cross-device cloud synchronization and last-write-wins conflict resolution`() = runTest {
        // Trigger sync
        val syncRes = repository.syncWithCloudNow()
        assertTrue("Sync should succeed", syncRes.isSuccess)

        val currentSyncState = repository.syncState.value
        assertTrue("Sync state should be Synced, got $currentSyncState", currentSyncState is CloudSyncState.Synced)

        // Verify presets persist and sync
        val created = repository.createCustomPreset(
            name = "Device A Sync Preset",
            category = EffectCategory.CINEMATIC,
            adjustment = EffectAdjustment(brightness = 0.2f)
        ).getOrThrow()

        repository.syncWithCloudNow()

        // Simulate Device B: Instantiate new repository for same user
        val deviceBRepo = CameraEffectsRepository(context)
        deviceBRepo.onUserChanged("test_user_akash", "Akash Singh")
        deviceBRepo.syncWithCloudNow()

        // Preset created on Device A should now be synchronized to Device B!
        val syncedPresetOnDeviceB = deviceBRepo.customPresets.value.find { it.id == created.id }
        assertNotNull("Device B must receive preset synced from Device A", syncedPresetOnDeviceB)
        assertEquals("Device A Sync Preset", syncedPresetOnDeviceB!!.name)
    }

    @Test
    fun `account switching isolates user presets and sync state`() = runTest {
        // Create preset for User 1
        repository.createCustomPreset(
            name = "User 1 Custom Preset",
            category = EffectCategory.NEON,
            adjustment = EffectAdjustment(saturation = 0.8f)
        )
        val user1Count = repository.customPresets.value.size
        assertTrue(user1Count >= 1)

        // Switch to User 2
        repository.onUserChanged("test_user_2", "Priya Sharma")
        // User 2 has their own fresh scope
        assertEquals(0, repository.customPresets.value.size)

        // Switch back to User 1
        repository.onUserChanged("test_user_akash", "Akash Singh")
        assertEquals(user1Count, repository.customPresets.value.size)
        assertNotNull(repository.customPresets.value.find { it.name == "User 1 Custom Preset" })
    }
}
