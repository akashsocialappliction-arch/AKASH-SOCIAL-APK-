package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.camera.*
import com.example.ui.theme.*

/**
 * Camera Effects Studio UI Sheet.
 * Allows users to:
 * - Browse all 12 categories, Favorites, Custom Presets, and Downloadable Packs
 * - Adjust live parameters (Brightness, Contrast, Saturation, Exposure, Warmth, Vignette, Intensity)
 * - Create, duplicate, rename and delete custom presets
 * - Download expansion packs with progress feedback
 * - Export and Import presets
 * - View real-time cloud sync status
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraEffectsStudioSheet(
    repository: CameraEffectsRepository = CameraEffectsRepository.getInstance(LocalContext.current),
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val allEffects by repository.allEffects.collectAsState()
    val customPresets by repository.customPresets.collectAsState()
    val favoriteIds by repository.favoriteEffectIds.collectAsState()
    val downloadablePacks by repository.downloadablePacks.collectAsState()
    val activeEffect by repository.activeEffect.collectAsState()
    val liveAdjustment by repository.liveAdjustment.collectAsState()
    val syncState by repository.syncState.collectAsState()

    var selectedTab by remember { mutableStateOf<StudioTab>(StudioTab.Category(EffectCategory.TRENDING)) }
    var isSlidersExpanded by remember { mutableStateOf(false) }
    var isSavePresetDialogOpen by remember { mutableStateOf(false) }
    var isImportDialogOpen by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }
    var presetCategoryInput by remember { mutableStateOf(EffectCategory.CREATIVE) }
    var importJsonInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.testTag("camera_effects_studio_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            // --- Header: Title, Active Effect Name, Sync Status & Actions ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(StarPrimary, ReachCyanGlow))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Camera Effects Studio",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            // Cloud Sync Status Pill
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when (syncState) {
                                    is CloudSyncState.Syncing -> ReachCyan.copy(alpha = 0.2f)
                                    is CloudSyncState.Synced -> FriendEmerald.copy(alpha = 0.2f)
                                    is CloudSyncState.Offline -> Color.Gray.copy(alpha = 0.2f)
                                    is CloudSyncState.Error -> Color.Red.copy(alpha = 0.2f)
                                    else -> StarPrimary.copy(alpha = 0.15f)
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = when (syncState) {
                                            is CloudSyncState.Syncing -> Icons.Filled.Sync
                                            is CloudSyncState.Synced -> Icons.Filled.CloudDone
                                            is CloudSyncState.Offline -> Icons.Filled.CloudOff
                                            is CloudSyncState.Error -> Icons.Filled.ErrorOutline
                                            else -> Icons.Filled.Cloud
                                        },
                                        contentDescription = null,
                                        tint = when (syncState) {
                                            is CloudSyncState.Syncing -> ReachCyanGlow
                                            is CloudSyncState.Synced -> FriendEmeraldGlow
                                            is CloudSyncState.Offline -> Color.Gray
                                            is CloudSyncState.Error -> Color.Red
                                            else -> StarPrimaryLight
                                        },
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = when (syncState) {
                                            is CloudSyncState.Syncing -> "Syncing..."
                                            is CloudSyncState.Synced -> "Cloud Synced ✓"
                                            is CloudSyncState.Offline -> "Offline"
                                            is CloudSyncState.Error -> "Sync Error"
                                            else -> "Cloud Ready"
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when (syncState) {
                                            is CloudSyncState.Syncing -> ReachCyanGlow
                                            is CloudSyncState.Synced -> FriendEmeraldGlow
                                            is CloudSyncState.Offline -> Color.Gray
                                            is CloudSyncState.Error -> Color.Red
                                            else -> StarPrimaryLight
                                        }
                                    )
                                }
                            }
                        }

                        Text(
                            text = if (activeEffect != null) "Active: ${activeEffect!!.name} • ${(liveAdjustment.intensity * 100).toInt()}%" else "Select effect or build custom preset",
                            fontSize = 11.5.sp,
                            color = if (activeEffect != null) ReachCyanGlow else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Action controls: Sliders toggle & Import preset
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (activeEffect != null) {
                        IconButton(
                            onClick = { repository.selectEffect(null) },
                            modifier = Modifier.testTag("remove_active_effect_button")
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = "Remove Effect", tint = Color.Red)
                        }
                    }

                    IconButton(
                        onClick = { isSlidersExpanded = !isSlidersExpanded },
                        modifier = Modifier.testTag("toggle_adjustment_sliders_button")
                    ) {
                        Icon(
                            imageVector = if (isSlidersExpanded) Icons.Filled.Tune else Icons.Outlined.Tune,
                            contentDescription = "Adjust Sliders",
                            tint = if (isSlidersExpanded) ReachCyanGlow else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = { isImportDialogOpen = true },
                        modifier = Modifier.testTag("import_preset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = "Import Preset",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // --- Fine-Grained Adjustment Sliders Panel (When toggled) ---
            AnimatedVisibility(visible = isSlidersExpanded) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Effect Fine-Tuning",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(
                                    onClick = { repository.resetAdjustments() },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text("Reset", fontSize = 11.sp)
                                }
                                Button(
                                    onClick = {
                                        presetNameInput = activeEffect?.name?.let { "$it Custom" } ?: "My Custom Look"
                                        isSavePresetDialogOpen = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp).testTag("open_save_preset_dialog_button")
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Save Preset", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Sliders: Intensity, Brightness, Contrast, Saturation, Warmth, Vignette
                        AdjustmentSliderRow(
                            label = "Master Intensity",
                            value = liveAdjustment.intensity,
                            valueRange = 0f..1f,
                            onValueChange = { repository.updateLiveIntensity(it) }
                        )

                        AdjustmentSliderRow(
                            label = "Brightness",
                            value = liveAdjustment.brightness,
                            valueRange = -0.5f..0.5f,
                            onValueChange = { repository.updateLiveAdjustment(liveAdjustment.copy(brightness = it)) }
                        )

                        AdjustmentSliderRow(
                            label = "Contrast",
                            value = liveAdjustment.contrast,
                            valueRange = 0.5f..1.8f,
                            onValueChange = { repository.updateLiveAdjustment(liveAdjustment.copy(contrast = it)) }
                        )

                        AdjustmentSliderRow(
                            label = "Saturation",
                            value = liveAdjustment.saturation,
                            valueRange = 0f..2f,
                            onValueChange = { repository.updateLiveAdjustment(liveAdjustment.copy(saturation = it)) }
                        )

                        AdjustmentSliderRow(
                            label = "Warmth",
                            value = liveAdjustment.warmth,
                            valueRange = -0.8f..0.8f,
                            onValueChange = { repository.updateLiveAdjustment(liveAdjustment.copy(warmth = it)) }
                        )

                        AdjustmentSliderRow(
                            label = "Vignette",
                            value = liveAdjustment.vignette,
                            valueRange = 0f..0.8f,
                            onValueChange = { repository.updateLiveAdjustment(liveAdjustment.copy(vignette = it)) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // --- Horizontal Category Tabs Bar ---
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Built-in categories
                items(EffectCategory.entries) { cat ->
                    val isSelected = selectedTab == StudioTab.Category(cat)
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedTab = StudioTab.Category(cat) },
                        label = { Text("${cat.emoji} ${cat.displayName}", fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StarPrimary.copy(alpha = 0.25f),
                            selectedLabelColor = StarPrimaryLight
                        ),
                        modifier = Modifier.testTag("category_tab_${cat.name.lowercase()}")
                    )
                }

                // Favorites Tab
                item {
                    val isFavSelected = selectedTab == StudioTab.Favorites
                    FilterChip(
                        selected = isFavSelected,
                        onClick = { selectedTab = StudioTab.Favorites },
                        leadingIcon = {
                            Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        label = { Text("Favorites (${favoriteIds.size})", fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VipGold.copy(alpha = 0.25f),
                            selectedLabelColor = VipGold,
                            selectedLeadingIconColor = VipGold
                        ),
                        modifier = Modifier.testTag("category_tab_favorites")
                    )
                }

                // Custom Presets Tab
                item {
                    val isCustomSelected = selectedTab == StudioTab.Custom
                    FilterChip(
                        selected = isCustomSelected,
                        onClick = { selectedTab = StudioTab.Custom },
                        leadingIcon = {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        label = { Text("Custom (${customPresets.size})", fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ReachCyan.copy(alpha = 0.25f),
                            selectedLabelColor = ReachCyanGlow,
                            selectedLeadingIconColor = ReachCyanGlow
                        ),
                        modifier = Modifier.testTag("category_tab_custom")
                    )
                }

                // Downloadable Packs Tab
                item {
                    val isPacksSelected = selectedTab == StudioTab.Packs
                    FilterChip(
                        selected = isPacksSelected,
                        onClick = { selectedTab = StudioTab.Packs },
                        leadingIcon = {
                            Icon(Icons.Filled.Inventory2, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        label = { Text("Packs (${downloadablePacks.size})", fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF8B5CF6).copy(alpha = 0.25f),
                            selectedLabelColor = Color(0xFFC084FC),
                            selectedLeadingIconColor = Color(0xFFC084FC)
                        ),
                        modifier = Modifier.testTag("category_tab_packs")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // --- Effects Grid / List for Current Selected Tab ---
            when (val tab = selectedTab) {
                is StudioTab.Packs -> {
                    // Downloadable Packs List
                    PacksListView(
                        packs = downloadablePacks,
                        onDownload = { packId -> repository.downloadPack(packId) },
                        onRemove = { packId -> repository.removeDownloadedPack(packId) }
                    )
                }
                else -> {
                    val displayedEffects = remember(tab, allEffects, customPresets, favoriteIds) {
                        when (tab) {
                            is StudioTab.Category -> allEffects.filter { it.category == tab.category }
                            is StudioTab.Favorites -> allEffects.filter { favoriteIds.contains(it.id) }
                            is StudioTab.Custom -> allEffects.filter { it.isCustom }
                            else -> allEffects
                        }
                    }

                    if (displayedEffects.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (tab == StudioTab.Favorites) "No favorite effects yet ⭐" else "No custom presets created yet",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Adjust sliders above and tap 'Save Preset' to create your own",
                                    fontSize = 11.sp,
                                    color = ReachCyanGlow
                                )
                            }
                        }
                    } else {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // "None / Original" Option at start
                            item {
                                EffectCardThumbnail(
                                    name = "Original",
                                    emoji = "⭕",
                                    isSelected = activeEffect == null,
                                    isFavorite = false,
                                    onSelect = { repository.selectEffect(null) },
                                    onToggleFavorite = null,
                                    testTag = "effect_card_original"
                                )
                            }

                            items(displayedEffects, key = { it.id }) { effect ->
                                val isSelected = activeEffect?.id == effect.id
                                val isFav = favoriteIds.contains(effect.id)
                                EffectCardThumbnail(
                                    name = effect.name,
                                    emoji = effect.category.emoji,
                                    isSelected = isSelected,
                                    isFavorite = isFav,
                                    isCustom = effect.isCustom,
                                    onSelect = { repository.selectEffect(effect) },
                                    onToggleFavorite = { repository.toggleFavoriteEffect(effect.id) },
                                    onExport = if (effect.isCustom) {
                                        {
                                            repository.exportPresetToString(effect.id).getOrNull()?.let { jsonStr ->
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/json"
                                                    putExtra(Intent.EXTRA_SUBJECT, "AKASH SOCIAL Preset - ${effect.name}")
                                                    putExtra(Intent.EXTRA_TEXT, jsonStr)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share Preset"))
                                            }
                                        }
                                    } else null,
                                    onDelete = if (effect.isCustom) {
                                        { repository.deleteCustomPreset(effect.id) }
                                    } else null,
                                    testTag = "effect_card_${effect.id}"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Save Custom Preset Dialog ---
    if (isSavePresetDialogOpen) {
        AlertDialog(
            onDismissRequest = { isSavePresetDialogOpen = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StarPrimaryLight)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Custom Preset", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = presetNameInput,
                        onValueChange = { presetNameInput = it },
                        label = { Text("Preset Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("custom_preset_name_input")
                    )

                    Text("Preset Category", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(EffectCategory.entries) { cat ->
                            FilterChip(
                                selected = presetCategoryInput == cat,
                                onClick = { presetCategoryInput = cat },
                                label = { Text("${cat.emoji} ${cat.displayName}", fontSize = 10.5.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val res = repository.createCustomPreset(
                            name = presetNameInput,
                            category = presetCategoryInput,
                            adjustment = liveAdjustment
                        )
                        if (res.isSuccess) {
                            Toast.makeText(context, "Preset saved and synced! ✓", Toast.LENGTH_SHORT).show()
                            isSavePresetDialogOpen = false
                        } else {
                            Toast.makeText(context, res.exceptionOrNull()?.message ?: "Error saving preset", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.testTag("confirm_save_preset_button")
                ) {
                    Text("Save & Sync")
                }
            },
            dismissButton = {
                TextButton(onClick = { isSavePresetDialogOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // --- Import Preset Dialog ---
    if (isImportDialogOpen) {
        AlertDialog(
            onDismissRequest = { isImportDialogOpen = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.FileDownload, contentDescription = null, tint = ReachCyanGlow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import .akashpreset", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Paste JSON preset code exported from another device or shared by friends:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = importJsonInput,
                        onValueChange = { importJsonInput = it },
                        placeholder = { Text("{\"format\":\"AKASH_SOCIAL_PRESET\"...}") },
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().height(140.dp).testTag("import_preset_json_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val res = repository.importPresetFromString(importJsonInput)
                        if (res.isSuccess) {
                            Toast.makeText(context, "Preset imported successfully! ✓", Toast.LENGTH_SHORT).show()
                            isImportDialogOpen = false
                            importJsonInput = ""
                        } else {
                            Toast.makeText(context, res.exceptionOrNull()?.message ?: "Import failed", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.testTag("confirm_import_preset_button")
                ) {
                    Text("Import Preset")
                }
            },
            dismissButton = {
                TextButton(onClick = { isImportDialogOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private sealed class StudioTab {
    data class Category(val category: EffectCategory) : StudioTab()
    object Favorites : StudioTab()
    object Custom : StudioTab()
    object Packs : StudioTab()
}

@Composable
private fun AdjustmentSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(105.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = String.format("%.2f", value),
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(36.dp),
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun EffectCardThumbnail(
    name: String,
    emoji: String,
    isSelected: Boolean,
    isFavorite: Boolean,
    isCustom: Boolean = false,
    onSelect: () -> Unit,
    onToggleFavorite: (() -> Unit)?,
    onExport: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    testTag: String
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) StarPrimary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        border = androidx.compose.foundation.BorderStroke(
            if (isSelected) 1.25.dp else 0.75.dp,
            if (isSelected) StarPrimaryLight else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .width(105.dp)
            .clickable(onClick = onSelect)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = emoji, fontSize = 16.sp)
                if (onToggleFavorite != null) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) VipGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = name,
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
                color = if (isSelected) StarPrimaryLight else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            if (isCustom && (onExport != null || onDelete != null)) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onExport != null) {
                        IconButton(onClick = onExport, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Filled.Share, contentDescription = "Export", tint = ReachCyanGlow, modifier = Modifier.size(12.dp))
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PacksListView(
    packs: List<EffectPack>,
    onDownload: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        packs.forEach { pack ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("pack_item_${pack.id}")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = pack.name, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            Text(text = pack.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        if (pack.isDownloaded) {
                            TextButton(onClick = { onRemove(pack.id) }) {
                                Text("Uninstall", color = Color.Red, fontSize = 11.sp)
                            }
                        } else {
                            Button(
                                onClick = { onDownload(pack.id) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Get (${pack.sizeBytes / 1024} KB)", fontSize = 11.sp)
                            }
                        }
                    }

                    if (!pack.isDownloaded && pack.downloadProgress > 0f) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { pack.downloadProgress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
