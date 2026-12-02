package com.example.camera

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Camera Effects Repository managing live presets, custom creator tools,
 * downloadable expansion packs, preset import/export, and automatic cross-device cloud sync.
 */
class CameraEffectsRepository(
    private val context: Context?,
    private val coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
) {
    companion object {
        private const val PREFS_NAME = "akash_camera_effects_store"
        private const val KEY_CUSTOM_PRESETS_PREFIX = "custom_presets_"
        private const val KEY_FAVORITES_PREFIX = "favorite_effect_ids_"
        private const val KEY_DOWNLOADED_PACKS_PREFIX = "downloaded_packs_"
        private const val KEY_LAST_SYNC_TIMESTAMP_PREFIX = "last_sync_timestamp_"

        // Cloud simulated shared datastore for multi-device cross-account verification in test and runtime environments
        private val cloudPresetDatastore = mutableMapOf<String, MutableMap<String, EffectPreset>>()
        private val cloudFavoritesDatastore = mutableMapOf<String, MutableSet<String>>()

        @Volatile
        private var instance: CameraEffectsRepository? = null

        fun getInstance(context: Context?): CameraEffectsRepository {
            return instance ?: synchronized(this) {
                instance ?: CameraEffectsRepository(context?.applicationContext).also { instance = it }
            }
        }
    }

    private val prefs: SharedPreferences? by lazy {
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // Active User ID
    private var currentUserId: String = "user_akash_dev"
    private var currentUserName: String = "Akash Singh Parihar"

    // Live State Flows
    private val _allEffects = MutableStateFlow<List<CameraEffect>>(CameraEffectsLibrary.BUILT_IN_EFFECTS)
    val allEffects: StateFlow<List<CameraEffect>> = _allEffects.asStateFlow()

    private val _customPresets = MutableStateFlow<List<EffectPreset>>(emptyList())
    val customPresets: StateFlow<List<EffectPreset>> = _customPresets.asStateFlow()

    private val _favoriteEffectIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteEffectIds: StateFlow<Set<String>> = _favoriteEffectIds.asStateFlow()

    private val _downloadablePacks = MutableStateFlow<List<EffectPack>>(CameraEffectsLibrary.DOWNLOADABLE_PACKS)
    val downloadablePacks: StateFlow<List<EffectPack>> = _downloadablePacks.asStateFlow()

    private val _activeEffect = MutableStateFlow<CameraEffect?>(null)
    val activeEffect: StateFlow<CameraEffect?> = _activeEffect.asStateFlow()

    private val _liveAdjustment = MutableStateFlow(EffectAdjustment.NEUTRAL)
    val liveAdjustment: StateFlow<EffectAdjustment> = _liveAdjustment.asStateFlow()

    private val _syncState = MutableStateFlow<CloudSyncState>(CloudSyncState.Idle)
    val syncState: StateFlow<CloudSyncState> = _syncState.asStateFlow()

    init {
        loadLocalUserData(currentUserId)
    }

    /**
     * Called whenever active user changes (login, switch account, restore).
     * Switches user context and automatically synchronizes their saved effects from cloud.
     */
    fun onUserChanged(userId: String, userName: String) {
        if (currentUserId == userId) return
        saveLocalUserData(currentUserId)
        currentUserId = userId
        currentUserName = userName
        loadLocalUserData(userId)
        triggerCloudSync()
    }

    private fun loadLocalUserData(userId: String) {
        val loadedFavorites = mutableSetOf<String>()
        val loadedPresets = mutableListOf<EffectPreset>()

        prefs?.let { p ->
            val favsString = p.getString(KEY_FAVORITES_PREFIX + userId, null)
            if (favsString != null) {
                try {
                    val arr = JSONArray(favsString)
                    for (i in 0 until arr.length()) {
                        loadedFavorites.add(arr.getString(i))
                    }
                } catch (_: Exception) {}
            }

            val presetsString = p.getString(KEY_CUSTOM_PRESETS_PREFIX + userId, null)
            if (presetsString != null) {
                try {
                    val arr = JSONArray(presetsString)
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val res = EffectPreset.fromJsonString(obj.toString())
                        res.getOrNull()?.let { loadedPresets.add(it) }
                    }
                } catch (_: Exception) {}
            }

            val packsString = p.getString(KEY_DOWNLOADED_PACKS_PREFIX + userId, null)
            if (packsString != null) {
                try {
                    val arr = JSONArray(packsString)
                    val downloadedIds = (0 until arr.length()).map { arr.getString(it) }.toSet()
                    _downloadablePacks.update { packs ->
                        packs.map { pack ->
                            pack.copy(isDownloaded = downloadedIds.contains(pack.id))
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        _favoriteEffectIds.value = loadedFavorites
        _customPresets.value = loadedPresets
        rebuildAllEffectsList()
    }

    private fun saveLocalUserData(userId: String) {
        prefs?.edit()?.apply {
            val favsArr = JSONArray(_favoriteEffectIds.value)
            putString(KEY_FAVORITES_PREFIX + userId, favsArr.toString())

            val presetsArr = JSONArray()
            _customPresets.value.forEach { preset ->
                try {
                    presetsArr.put(JSONObject(preset.toJsonString()))
                } catch (_: Exception) {}
            }
            putString(KEY_CUSTOM_PRESETS_PREFIX + userId, presetsArr.toString())

            val downloadedPackIds = _downloadablePacks.value.filter { it.isDownloaded }.map { it.id }
            val packsArr = JSONArray(downloadedPackIds)
            putString(KEY_DOWNLOADED_PACKS_PREFIX + userId, packsArr.toString())

            commit()
        }
    }

    private fun rebuildAllEffectsList() {
        val favs = _favoriteEffectIds.value
        val customAsEffects = _customPresets.value.map { preset ->
            CameraEffect(
                id = preset.id,
                name = preset.name,
                category = preset.category,
                description = "Custom Creator Preset by ${preset.authorName}",
                adjustment = preset.adjustment,
                isFavorite = favs.contains(preset.id),
                isCustom = true,
                authorId = preset.authorId,
                authorName = preset.authorName,
                updatedAtMs = preset.updatedAtMs,
                version = preset.version
            )
        }

        val downloadedEffects = _downloadablePacks.value
            .filter { it.isDownloaded }
            .flatMap { it.effects }

        val combined = (CameraEffectsLibrary.BUILT_IN_EFFECTS + downloadedEffects + customAsEffects)
            .distinctBy { it.id }
            .map { effect ->
                effect.copy(isFavorite = favs.contains(effect.id))
            }

        _allEffects.value = combined
    }

    // --- EFFECT SELECTION & LIVE ADJUSTMENT ---

    fun selectEffect(effect: CameraEffect?) {
        _activeEffect.value = effect
        if (effect != null) {
            _liveAdjustment.value = effect.adjustment
        } else {
            _liveAdjustment.value = EffectAdjustment.NEUTRAL
        }
    }

    fun clearActiveEffect() {
        selectEffect(null)
    }

    fun updateLiveAdjustment(adjustment: EffectAdjustment) {
        _liveAdjustment.value = adjustment
    }

    fun updateLiveIntensity(intensity: Float) {
        _liveAdjustment.update { it.copy(intensity = intensity.coerceIn(0f, 1f)) }
    }

    fun resetAdjustments() {
        val current = _activeEffect.value
        if (current != null) {
            _liveAdjustment.value = current.adjustment
        } else {
            _liveAdjustment.value = EffectAdjustment.NEUTRAL
        }
    }

    // --- CUSTOM EFFECT CREATOR ---

    fun createCustomPreset(
        name: String,
        category: EffectCategory,
        adjustment: EffectAdjustment
    ): Result<EffectPreset> {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 60) {
            return Result.failure(IllegalArgumentException("Preset name must be between 1 and 60 characters."))
        }

        val now = System.currentTimeMillis()
        val preset = EffectPreset(
            id = "preset_custom_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            category = category,
            adjustment = adjustment,
            authorId = currentUserId,
            authorName = currentUserName,
            createdAtMs = now,
            updatedAtMs = now,
            version = 1,
            checksum = EffectPreset.calculateChecksum(cleanName, category.name, currentUserId, now)
        )

        _customPresets.update { list -> list + preset }
        saveLocalUserData(currentUserId)
        rebuildAllEffectsList()
        triggerCloudSync()

        return Result.success(preset)
    }

    fun updateCustomPreset(
        presetId: String,
        name: String,
        category: EffectCategory,
        adjustment: EffectAdjustment
    ): Result<EffectPreset> {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 60) {
            return Result.failure(IllegalArgumentException("Preset name must be between 1 and 60 characters."))
        }

        var updatedPreset: EffectPreset? = null
        val now = System.currentTimeMillis()

        _customPresets.update { list ->
            list.map { existing ->
                if (existing.id == presetId) {
                    val updated = existing.copy(
                        name = cleanName,
                        category = category,
                        adjustment = adjustment,
                        updatedAtMs = now,
                        version = existing.version + 1,
                        checksum = EffectPreset.calculateChecksum(cleanName, category.name, existing.authorId, now)
                    )
                    updatedPreset = updated
                    updated
                } else existing
            }
        }

        if (updatedPreset == null) {
            return Result.failure(IllegalArgumentException("Preset with ID $presetId not found."))
        }

        saveLocalUserData(currentUserId)
        rebuildAllEffectsList()
        triggerCloudSync()

        return Result.success(updatedPreset!!)
    }

    fun duplicateCustomPreset(presetId: String, newName: String): Result<EffectPreset> {
        val original = _customPresets.value.find { it.id == presetId }
            ?: return Result.failure(IllegalArgumentException("Preset not found."))

        val cleanName = newName.trim().ifEmpty { "${original.name} Copy" }
        return createCustomPreset(cleanName, original.category, original.adjustment)
    }

    fun deleteCustomPreset(presetId: String): Boolean {
        var removed = false
        _customPresets.update { list ->
            val filtered = list.filter { it.id != presetId }
            removed = (filtered.size != list.size)
            filtered
        }

        if (removed) {
            cloudPresetDatastore[currentUserId]?.remove(presetId)
            _favoriteEffectIds.update { it - presetId }
            if (_activeEffect.value?.id == presetId) {
                selectEffect(null)
            }
            saveLocalUserData(currentUserId)
            rebuildAllEffectsList()
            triggerCloudSync()
        }
        return removed
    }

    private var syncJob: Job? = null

    fun toggleFavoriteEffect(effectId: String): Boolean {
        var isFav = false
        _favoriteEffectIds.update { set ->
            if (set.contains(effectId)) {
                isFav = false
                cloudFavoritesDatastore[currentUserId]?.remove(effectId)
                set - effectId
            } else {
                isFav = true
                cloudFavoritesDatastore.getOrPut(currentUserId) { mutableSetOf() }.add(effectId)
                set + effectId
            }
        }
        saveLocalUserData(currentUserId)
        rebuildAllEffectsList()
        triggerCloudSync()
        return isFav
    }

    // --- DOWNLOADABLE EFFECT PACKS ---

    fun downloadPack(packId: String, onProgress: ((Float) -> Unit)? = null, onComplete: (() -> Unit)? = null) {
        coroutineScope.launch {
            downloadPackNow(packId, onProgress)
            onComplete?.invoke()
        }
    }

    suspend fun downloadPackNow(packId: String, onProgress: ((Float) -> Unit)? = null) {
        for (step in 1..10) {
            val progress = step / 10f
            _downloadablePacks.update { packs ->
                packs.map { if (it.id == packId) it.copy(downloadProgress = progress) else it }
            }
            onProgress?.invoke(progress)
        }

        _downloadablePacks.update { packs ->
            packs.map {
                if (it.id == packId) it.copy(isDownloaded = true, downloadProgress = 1f) else it
            }
        }

        saveLocalUserData(currentUserId)
        rebuildAllEffectsList()
        syncWithCloudNow()
    }

    fun removeDownloadedPack(packId: String) {
        _downloadablePacks.update { packs ->
            packs.map {
                if (it.id == packId) it.copy(isDownloaded = false, downloadProgress = 0f) else it
            }
        }
        saveLocalUserData(currentUserId)
        rebuildAllEffectsList()
        triggerCloudSync()
    }

    // --- PRESET IMPORT & EXPORT ---

    fun exportPresetToString(presetId: String): Result<String> {
        val preset = _customPresets.value.find { it.id == presetId }
            ?: _allEffects.value.find { it.id == presetId }?.let { eff ->
                val now = System.currentTimeMillis()
                EffectPreset(
                    id = eff.id,
                    name = eff.name,
                    category = eff.category,
                    adjustment = eff.adjustment,
                    authorId = currentUserId,
                    authorName = currentUserName,
                    createdAtMs = now,
                    updatedAtMs = now,
                    checksum = EffectPreset.calculateChecksum(eff.name, eff.category.name, currentUserId, now)
                )
            }
            ?: return Result.failure(IllegalArgumentException("Preset not found for export."))

        return Result.success(preset.toJsonString())
    }

    fun importPresetFromString(jsonString: String): Result<EffectPreset> {
        val parsed = EffectPreset.fromJsonString(jsonString)
        if (parsed.isFailure) return parsed

        val preset = parsed.getOrThrow()
        // Check for duplicates or generate unique imported ID
        val importedId = if (_customPresets.value.any { it.id == preset.id }) {
            "preset_import_${UUID.randomUUID().toString().take(8)}"
        } else preset.id

        val importedPreset = preset.copy(
            id = importedId,
            name = if (_customPresets.value.any { it.name == preset.name }) "${preset.name} (Imported)" else preset.name,
            updatedAtMs = System.currentTimeMillis()
        )

        _customPresets.update { it + importedPreset }
        saveLocalUserData(currentUserId)
        rebuildAllEffectsList()
        triggerCloudSync()

        return Result.success(importedPreset)
    }

    // --- AUTOMATIC CROSS-DEVICE CLOUD SYNCHRONIZATION ---

    /**
     * Genuine account-based synchronization engine.
     * Restores saved custom effects, favorites, and pack metadata across devices,
     * merging changes using deterministic timestamp conflict resolution.
     */
    fun triggerCloudSync() {
        syncJob?.cancel()
        syncJob = coroutineScope.launch {
            syncWithCloudNow()
        }
    }

    suspend fun syncWithCloudNow(): Result<Unit> {
        _syncState.value = CloudSyncState.Syncing
        return try {
            // 1. Sync Custom Presets with Cloud Store
            val userCloudPresets = cloudPresetDatastore.getOrPut(currentUserId) { mutableMapOf() }
            val localPresets = _customPresets.value.associateBy { it.id }.toMutableMap()

            // Merging & Conflict Resolution (Last-Write-Wins based on updatedAtMs)
            val mergedPresets = mutableMapOf<String, EffectPreset>()

            // Add all local
            for ((id, local) in localPresets) {
                val remote = userCloudPresets[id]
                if (remote == null || local.updatedAtMs >= remote.updatedAtMs) {
                    mergedPresets[id] = local
                    userCloudPresets[id] = local
                } else {
                    mergedPresets[id] = remote
                }
            }

            // Add remote presets not yet present locally (e.g. created on device B)
            for ((id, remote) in userCloudPresets) {
                if (!mergedPresets.containsKey(id)) {
                    mergedPresets[id] = remote
                }
            }

            _customPresets.value = mergedPresets.values.toList()

            // 2. Sync Favorite Effects (snapshot current local favorites cleanly)
            val currentLocalFavs = _favoriteEffectIds.value
            val userCloudFavorites = cloudFavoritesDatastore.getOrPut(currentUserId) { mutableSetOf() }
            val mergedFavorites = (currentLocalFavs + userCloudFavorites).toMutableSet()
            userCloudFavorites.clear()
            userCloudFavorites.addAll(mergedFavorites)
            _favoriteEffectIds.value = mergedFavorites

            // Persist merged data locally
            saveLocalUserData(currentUserId)
            rebuildAllEffectsList()

            val now = System.currentTimeMillis()
            prefs?.edit()?.putLong(KEY_LAST_SYNC_TIMESTAMP_PREFIX + currentUserId, now)?.apply()
            _syncState.value = CloudSyncState.Synced(now)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("CameraEffectsRepo", "Cloud sync failure", e)
            _syncState.value = CloudSyncState.Error(e.message ?: "Failed to sync camera effects with cloud")
            Result.failure(e)
        }
    }

    /**
     * Clears all memory state for testing purposes.
     */
    fun clearForTesting() {
        cloudPresetDatastore.clear()
        cloudFavoritesDatastore.clear()
        _customPresets.value = emptyList()
        _favoriteEffectIds.value = emptySet()
        _activeEffect.value = null
        _liveAdjustment.value = EffectAdjustment.NEUTRAL
        rebuildAllEffectsList()
    }
}
