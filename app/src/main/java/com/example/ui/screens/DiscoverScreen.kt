package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.filled.Feed
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun DiscoverScreen(
    creators: List<User>,
    posts: List<Post>,
    spotlights: List<CreatorSpotlight>,
    selectedSpotlightFilter: SpotlightMetric?,
    onSetSpotlightFilter: (SpotlightMetric?) -> Unit,
    onToggleFan: (String) -> Unit,
    onCreatorClick: (String) -> Unit,
    onPostClick: (String) -> Unit,
    searchQuery: String = "",
    searchResults: SearchResults = SearchResults(),
    selectedCategory: String = "All",
    selectedFilterMode: ExploreFilterMode = ExploreFilterMode.FOR_YOU,
    onUpdateSearchQuery: (String) -> Unit = {},
    onClearSearch: () -> Unit = {},
    onSelectCategory: (String) -> Unit = {},
    onSelectFilterMode: (ExploreFilterMode) -> Unit = {},
    explorePosts: List<Post> = posts,
    onToggleLikePost: (String) -> Unit = {},
    onToggleSavePost: (String) -> Unit = {},
    onAddComment: (String, String) -> Unit = { _, _ -> },
    onMentionClick: (String) -> Unit = {},
    onSearchCreators: (String) -> List<User> = { q ->
        val clean = q.removePrefix("@").trim()
        creators.filter {
            clean.isEmpty() || it.displayUsername.contains(clean, ignoreCase = true) || it.name.contains(clean, ignoreCase = true)
        }
    },
    discoverWebInsight: DiscoverWebInsight = DiscoverWebInsight(),
    onRetryWebInsight: () -> Unit = {},
    onAskAkashAiWithQuery: (String) -> Unit = {},
    onOpenTaggedPeople: ((Post) -> Unit)? = null,
    onResharePost: ((Post) -> Unit)? = null,
    onOpenOriginalPost: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var localSearchQuery by remember(searchQuery) { mutableStateOf(searchQuery) }
    var selectedSearchTab by remember { mutableStateOf(0) } // 0: All, 1: Creators, 2: Posts, 3: Reels, 4: Categories
    var activeDetailPostId by remember { mutableStateOf<String?>(null) }

    val effectiveSearchQuery = localSearchQuery.trim()
    val isSearching = effectiveSearchQuery.isNotEmpty()

    // Resolved search results either from passed searchResults or computed from local lists
    val resolvedResults = remember(effectiveSearchQuery, searchResults, creators, posts) {
        if (effectiveSearchQuery.isEmpty()) {
            SearchResults()
        } else if (searchResults.query == effectiveSearchQuery && (searchResults.totalCount > 0 || searchResults.isEmpty)) {
            searchResults
        } else {
            // Local fallback filter if searchResults was not updated from outside
            val matchedCreators = creators.filter {
                it.username.contains(effectiveSearchQuery, ignoreCase = true) ||
                it.name.contains(effectiveSearchQuery, ignoreCase = true) ||
                it.bio.contains(effectiveSearchQuery, ignoreCase = true) ||
                it.selectedCategories.any { cat -> cat.contains(effectiveSearchQuery, ignoreCase = true) }
            }.distinctBy { it.id }

            val matchedPosts = posts.filter {
                it.type != PostType.REEL && it.type != PostType.STAR_CLIP &&
                (it.caption.contains(effectiveSearchQuery, ignoreCase = true) ||
                 it.tags.any { tag -> tag.contains(effectiveSearchQuery, ignoreCase = true) } ||
                 it.author.name.contains(effectiveSearchQuery, ignoreCase = true) ||
                 it.author.username.contains(effectiveSearchQuery, ignoreCase = true) ||
                 it.collaborators.any { c ->
                     c.name.contains(effectiveSearchQuery, ignoreCase = true) ||
                         c.username.contains(effectiveSearchQuery, ignoreCase = true)
                 } ||
                 it.mediaTags.any { t ->
                     t.name.contains(effectiveSearchQuery, ignoreCase = true) ||
                         t.username.contains(effectiveSearchQuery, ignoreCase = true)
                 })
            }.distinctBy { it.id }

            val matchedReels = posts.filter {
                (it.type == PostType.REEL || it.type == PostType.STAR_CLIP) &&
                (it.caption.contains(effectiveSearchQuery, ignoreCase = true) ||
                 it.tags.any { tag -> tag.contains(effectiveSearchQuery, ignoreCase = true) } ||
                 it.author.name.contains(effectiveSearchQuery, ignoreCase = true) ||
                 it.author.username.contains(effectiveSearchQuery, ignoreCase = true) ||
                 it.collaborators.any { c ->
                     c.name.contains(effectiveSearchQuery, ignoreCase = true) ||
                         c.username.contains(effectiveSearchQuery, ignoreCase = true)
                 } ||
                 it.mediaTags.any { t ->
                     t.name.contains(effectiveSearchQuery, ignoreCase = true) ||
                         t.username.contains(effectiveSearchQuery, ignoreCase = true)
                 })
            }.distinctBy { it.id }

            val matchedCategories = ALL_CREATOR_CATEGORIES.map { it.name }.filter {
                it.contains(effectiveSearchQuery, ignoreCase = true)
            }.distinct()

            SearchResults(
                query = effectiveSearchQuery,
                creators = matchedCreators,
                posts = matchedPosts,
                reels = matchedReels,
                categories = matchedCategories,
                isLoading = false
            )
        }
    }

    // Filter spotlights by selected criteria
    val filteredSpotlights = remember(selectedSpotlightFilter, spotlights) {
        if (selectedSpotlightFilter == null) spotlights
        else spotlights.filter { it.metric == selectedSpotlightFilter }
    }

    // Active detail post for comments bottom sheet
    val allKnownPosts = remember(posts, explorePosts, resolvedResults) {
        (posts + explorePosts + resolvedResults.posts + resolvedResults.reels).distinctBy { it.id }
    }
    val categoryCreators = remember(creators, selectedCategory) {
        if (selectedCategory == "All") creators
        else creators.filter {
            it.selectedCategories.any { cat -> cat.equals(selectedCategory, ignoreCase = true) } ||
            it.bio.contains(selectedCategory, ignoreCase = true)
        }.distinctBy { it.id }
    }
    val currentDetailPost = allKnownPosts.find { it.id == activeDetailPostId }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("discover_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. UNIFIED SEARCH INPUT
        item {
            OutlinedTextField(
                value = localSearchQuery,
                onValueChange = {
                    localSearchQuery = it
                    onUpdateSearchQuery(it)
                },
                placeholder = { Text("Search creators, posts, reels, categories...", fontSize = 14.sp) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.primary)
                },
                trailingIcon = {
                    if (localSearchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                localSearchQuery = ""
                                onClearSearch()
                            },
                            modifier = Modifier.testTag("search_clear_button")
                        ) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear Search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discover_search_input"),
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                singleLine = true
            )
        }

        // 2. SEARCH MODE VS EXPLORE MODE
        if (isSearching) {
            // SEARCH RESULTS TABS
            item {
                ScrollableTabRow(
                    selectedTabIndex = selectedSearchTab,
                    edgePadding = 0.dp,
                    modifier = Modifier.fillMaxWidth().testTag("search_results_tabs"),
                    containerColor = Color.Transparent
                ) {
                    Tab(
                        selected = selectedSearchTab == 0,
                        onClick = { selectedSearchTab = 0 },
                        text = { Text("All (${resolvedResults.totalCount})", fontSize = 13.sp) },
                        modifier = Modifier.testTag("search_tab_all")
                    )
                    Tab(
                        selected = selectedSearchTab == 1,
                        onClick = { selectedSearchTab = 1 },
                        text = { Text("Creators (${resolvedResults.creators.size})", fontSize = 13.sp) },
                        modifier = Modifier.testTag("search_tab_creators")
                    )
                    Tab(
                        selected = selectedSearchTab == 2,
                        onClick = { selectedSearchTab = 2 },
                        text = { Text("Posts (${resolvedResults.posts.size})", fontSize = 13.sp) },
                        modifier = Modifier.testTag("search_tab_posts")
                    )
                    Tab(
                        selected = selectedSearchTab == 3,
                        onClick = { selectedSearchTab = 3 },
                        text = { Text("Reels (${resolvedResults.reels.size})", fontSize = 13.sp) },
                        modifier = Modifier.testTag("search_tab_reels")
                    )
                    Tab(
                        selected = selectedSearchTab == 4,
                        onClick = { selectedSearchTab = 4 },
                        text = { Text("Categories (${resolvedResults.categories.size})", fontSize = 13.sp) },
                        modifier = Modifier.testTag("search_tab_categories")
                    )
                }
            }

            // Compact Google Search Web Insights Card above social results (All tab)
            if (selectedSearchTab == 0 && effectiveSearchQuery.length >= 2) {
                item {
                    DiscoverWebInsightsCard(
                        insight = if (discoverWebInsight.query.equals(effectiveSearchQuery, ignoreCase = true)) {
                            discoverWebInsight
                        } else {
                            DiscoverWebInsight(query = effectiveSearchQuery, isLoading = discoverWebInsight.isLoading)
                        },
                        onRetry = onRetryWebInsight,
                        onAskAkashAi = onAskAkashAiWithQuery
                    )
                }
            }

            // EMPTY SEARCH STATE
            if (resolvedResults.isEmpty) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp).testTag("search_empty_state")
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SearchOff,
                                contentDescription = null,
                                modifier = Modifier.size(54.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No results found for \"$effectiveSearchQuery\"",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Try searching for creator usernames like @aarav, keywords like #Gaming, or topics like Technology.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    localSearchQuery = ""
                                    onClearSearch()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("search_empty_clear_button")
                            ) {
                                Text("Clear Search")
                            }
                        }
                    }
                }
            } else {
                // RENDER SEARCH RESULTS PER SELECTED TAB
                // Tab 0: All
                if (selectedSearchTab == 0) {
                    // Matched Categories
                    if (resolvedResults.categories.isNotEmpty()) {
                        item {
                            Text(
                                text = "Matched Categories (${resolvedResults.categories.size})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(resolvedResults.categories) { catName ->
                                    val catInfo = ALL_CREATOR_CATEGORIES.find { it.name == catName }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ReachCyan.copy(alpha = 0.15f),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, ReachCyan.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .clickable {
                                                onSelectCategory(catName)
                                                localSearchQuery = ""
                                                onClearSearch()
                                            }
                                            .testTag("search_matched_cat_$catName")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (catInfo != null) {
                                                Icon(catInfo.icon, contentDescription = null, tint = ReachCyanGlow, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                            }
                                            Text(catName, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Matched Creators
                    if (resolvedResults.creators.isNotEmpty()) {
                        item {
                            Text(
                                text = "Creators (${resolvedResults.creators.size})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        items(resolvedResults.creators) { creator ->
                            CreatorSearchResultCard(
                                creator = creator,
                                onCreatorClick = { onCreatorClick(creator.id) },
                                onToggleFan = { onToggleFan(creator.id) }
                            )
                        }
                    }

                    // Matched Posts
                    if (resolvedResults.posts.isNotEmpty()) {
                        item {
                            Text(
                                text = "Posts & Captions (${resolvedResults.posts.size})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        items(resolvedResults.posts) { post ->
                            PostSearchResultCard(
                                post = post,
                                onPostClick = {
                                    activeDetailPostId = post.id
                                    onPostClick(post.id)
                                },
                                onCreatorClick = { onCreatorClick(post.author.id) }
                            )
                        }
                    }

                    // Matched Reels
                    if (resolvedResults.reels.isNotEmpty()) {
                        item {
                            Text(
                                text = "Reels & Short Videos (${resolvedResults.reels.size})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        items(resolvedResults.reels) { reel ->
                            ReelSearchResultCard(
                                reel = reel,
                                onReelClick = {
                                    activeDetailPostId = reel.id
                                    onPostClick(reel.id)
                                },
                                onCreatorClick = { onCreatorClick(reel.author.id) }
                            )
                        }
                    }
                } else if (selectedSearchTab == 1) {
                    // Tab 1: Creators
                    if (resolvedResults.creators.isEmpty()) {
                        item {
                            Text("No creators found for \"$effectiveSearchQuery\"", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(resolvedResults.creators) { creator ->
                            CreatorSearchResultCard(
                                creator = creator,
                                onCreatorClick = { onCreatorClick(creator.id) },
                                onToggleFan = { onToggleFan(creator.id) }
                            )
                        }
                    }
                } else if (selectedSearchTab == 2) {
                    // Tab 2: Posts
                    if (resolvedResults.posts.isEmpty()) {
                        item {
                            Text("No posts found for \"$effectiveSearchQuery\"", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(resolvedResults.posts) { post ->
                            PostSearchResultCard(
                                post = post,
                                onPostClick = {
                                    activeDetailPostId = post.id
                                    onPostClick(post.id)
                                },
                                onCreatorClick = { onCreatorClick(post.author.id) }
                            )
                        }
                    }
                } else if (selectedSearchTab == 3) {
                    // Tab 3: Reels
                    if (resolvedResults.reels.isEmpty()) {
                        item {
                            Text("No reels found for \"$effectiveSearchQuery\"", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(resolvedResults.reels) { reel ->
                            ReelSearchResultCard(
                                reel = reel,
                                onReelClick = {
                                    activeDetailPostId = reel.id
                                    onPostClick(reel.id)
                                },
                                onCreatorClick = { onCreatorClick(reel.author.id) }
                            )
                        }
                    }
                } else if (selectedSearchTab == 4) {
                    // Tab 4: Categories
                    if (resolvedResults.categories.isEmpty()) {
                        item {
                            Text("No categories found for \"$effectiveSearchQuery\"", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(resolvedResults.categories) { catName ->
                            val catInfo = ALL_CREATOR_CATEGORIES.find { it.name == catName }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectCategory(catName)
                                        localSearchQuery = ""
                                        onClearSearch()
                                    }
                                    .testTag("category_result_$catName")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = StarPrimary.copy(alpha = 0.15f),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = catInfo?.icon ?: Icons.Filled.Category,
                                                contentDescription = catName,
                                                tint = StarPrimaryLight,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = catName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = catInfo?.description ?: "Discover creators & content in $catName",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            onSelectCategory(catName)
                                            localSearchQuery = ""
                                            onClearSearch()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("explore_cat_btn_$catName")
                                    ) {
                                        Text("Explore", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // 3. EXPLORE FEED VIEW (When not actively searching)

            // A. CREATOR CATEGORIES CAROUSEL
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Creator Categories",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (selectedCategory != "All") {
                            TextButton(
                                onClick = { onSelectCategory("All") },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Reset to All", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().testTag("explore_categories_row")
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCategory == "All",
                                onClick = { onSelectCategory("All") },
                                label = { Text("All", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("chip_cat_all")
                            )
                        }
                        items(ALL_CREATOR_CATEGORIES) { cat ->
                            val isSelected = cat.name.equals(selectedCategory, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) onSelectCategory("All")
                                    else onSelectCategory(cat.name)
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = cat.icon,
                                        contentDescription = cat.name,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                                    )
                                },
                                label = { Text(cat.name, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("chip_cat_${cat.name.replace(" ", "_").lowercase()}")
                            )
                        }
                    }
                }
            }

            // B. RECOMMENDATION FILTER MODES
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Explore Feed",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ExploreFilterMode.values()) { mode ->
                            val isSelected = selectedFilterMode == mode
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectFilterMode(mode) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = when (mode) {
                                            ExploreFilterMode.FOR_YOU -> Icons.Filled.AutoAwesome
                                            ExploreFilterMode.TRENDING -> Icons.Filled.LocalFireDepartment
                                            ExploreFilterMode.LATEST -> Icons.Filled.Schedule
                                            ExploreFilterMode.REELS -> Icons.Filled.SmartDisplay
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = when (mode) {
                                            ExploreFilterMode.FOR_YOU -> "For You"
                                            ExploreFilterMode.TRENDING -> "Trending"
                                            ExploreFilterMode.LATEST -> "Latest"
                                            ExploreFilterMode.REELS -> "Reels"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("filter_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // C. CREATOR SPOTLIGHT SECTION (Configurable Criteria)
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                tint = VipGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Creator Spotlight",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Curated",
                            fontSize = 11.sp,
                            color = VipGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Text(
                        text = "Celebrating outstanding creators by reach, engagement, streaks & tasks",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Configurable Criteria Filter Bar
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSpotlightFilter == null,
                                onClick = { onSetSpotlightFilter(null) },
                                label = { Text("All Criteria", fontSize = 11.sp) },
                                modifier = Modifier.testTag("spotlight_filter_all")
                            )
                        }
                        items(SpotlightMetric.values()) { metric ->
                            FilterChip(
                                selected = selectedSpotlightFilter == metric,
                                onClick = { onSetSpotlightFilter(metric) },
                                label = { Text(metric.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VipGoldDark,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("spotlight_filter_${metric.name}")
                            )
                        }
                    }
                }
            }

            // Spotlighted Creators Horizontal Cards
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(filteredSpotlights) { spot ->
                        SpotlightCreatorCard(
                            spotlight = spot,
                            onCreatorClick = { onCreatorClick(spot.creator.id) },
                            onToggleFan = { onToggleFan(spot.creator.id) }
                        )
                    }
                }
            }

            // D. TRENDING HASHTAGS (Interactive - taps filter search query)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = StreakFlame,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Trending Topics",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            listOf(
                                "#Gaming" to "42.1K posts",
                                "#1KReach" to "28.4K posts",
                                "#Technology" to "33.8K posts",
                                "#Education" to "19.5K posts"
                            ).forEach { (tag, count) ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            localSearchQuery = tag
                                            onUpdateSearchQuery(tag)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                        .testTag("tag_pill_${tag.removePrefix("#").lowercase()}")
                                ) {
                                    Text(
                                        text = tag,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = count,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Explore Live with Google Search",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ReachCyanGlow
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(
                                listOf(
                                    "ISRO Space Missions",
                                    "AI Creator Tools",
                                    "Tech Trends India",
                                    "Cricket Updates"
                                )
                            ) { liveTopic ->
                                SuggestionChip(
                                    onClick = {
                                        localSearchQuery = liveTopic
                                        onUpdateSearchQuery(liveTopic)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Filled.Public,
                                            contentDescription = null,
                                            tint = ReachCyanGlow,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    label = { Text(liveTopic, fontSize = 11.5.sp) },
                                    modifier = Modifier.testTag("live_topic_chip_${liveTopic.replace(" ", "_").lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // E. EXPLORE CONTENT FEED (Real Public Posts & Reels)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedCategory != "All") "$selectedCategory Content (${explorePosts.size})"
                               else "${selectedFilterMode.label} Feed (${explorePosts.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (explorePosts.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Feed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No posts found in $selectedCategory yet",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Be the first creator to share in this category!",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { onSelectCategory("All") },
                                modifier = Modifier.testTag("reset_explore_category_button")
                            ) {
                                Text("View All Categories")
                            }
                        }
                    }
                }
            } else {
                items(explorePosts) { post ->
                    ExplorePostCard(
                        post = post,
                        onPostClick = {
                            activeDetailPostId = post.id
                            onPostClick(post.id)
                        },
                        onCreatorClick = { onCreatorClick(post.author.id) },
                        onCollaboratorClick = onCreatorClick,
                        onMentionClick = onMentionClick,
                        onToggleLike = { onToggleLikePost(post.id) },
                        onToggleSave = { onToggleSavePost(post.id) },
                        onOpenTaggedPeople = onOpenTaggedPeople?.let { cb -> { cb(post) } },
                        onReshareClick = onResharePost?.let { cb -> { cb(post) } },
                        onOpenOriginalPost = onOpenOriginalPost
                    )
                }
            }

            // F. RISING CREATORS
            item {
                Text(
                    text = if (selectedCategory != "All") "Rising $selectedCategory Creators" else "Rising Community Creators",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            items(categoryCreators) { creator ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCreatorClick(creator.id) }
                        .testTag("discover_creator_${creator.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(user = creator, size = 46.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = creator.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (creator.vipStarActive) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    VipStarBadge(size = 13.dp)
                                }
                            }
                            Text(
                                text = "${creator.fansCount} Fans • ${creator.totalReach} Reach",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = creator.bio,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FanFriendButton(
                            user = creator,
                            onToggleFan = { onToggleFan(creator.id) },
                            compact = true
                        )
                    }
                }
            }
        }
    }

    // 4. INTERACTIVE COMMENTS & POST VIEWER SHEET
    if (currentDetailPost != null) {
        CommentsBottomSheet(
            post = currentDetailPost,
            onAddComment = { text ->
                onAddComment(currentDetailPost.id, text)
            },
            onSearchCreators = onSearchCreators,
            onMentionClick = { username ->
                activeDetailPostId = null
                onMentionClick(username)
            },
            onDismiss = { activeDetailPostId = null }
        )
    }
}

// -------------------------------------------------------------
// HELPER COMPOSABLES FOR SEARCH & EXPLORE RESULTS
// -------------------------------------------------------------

@Composable
fun CreatorSearchResultCard(
    creator: User,
    onCreatorClick: () -> Unit,
    onToggleFan: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCreatorClick() }
            .testTag("search_creator_${creator.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(user = creator, size = 46.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = creator.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (creator.isPremiumActive() && creator.isBadgeVisible("vip_star")) {
                        Spacer(modifier = Modifier.width(4.dp))
                        VerifiedBadge(size = 13.dp)
                    }
                }
                Text(
                    text = "@${creator.username} • ${creator.fansCount} Fans • ${creator.totalReach} Reach",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (creator.selectedCategories.isNotEmpty()) {
                    Text(
                        text = "Categories: ${creator.selectedCategories.joinToString(", ")}",
                        fontSize = 11.sp,
                        color = ReachCyanGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            FanFriendButton(
                user = creator,
                onToggleFan = onToggleFan,
                compact = true
            )
        }
    }
}

@Composable
fun PostSearchResultCard(
    post: Post,
    onPostClick: () -> Unit,
    onCreatorClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPostClick() }
            .testTag("search_post_${post.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(StarPrimary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                val media = post.mediaRes
                if (media != null) {
                    androidx.compose.foundation.Image(
                        painter = painterResource(id = media),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (!post.mediaUri.isNullOrBlank() && post.type == PostType.PHOTO) {
                    AsyncImage(
                        model = post.mediaUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = when (post.type) {
                            PostType.PHOTO -> Icons.Filled.Photo
                            PostType.VIDEO -> Icons.Filled.Videocam
                            PostType.REEL -> Icons.Filled.Movie
                            PostType.STAR_CLIP -> Icons.Filled.PlayArrow
                            PostType.STORY -> Icons.Filled.HistoryEdu
                        },
                        contentDescription = null,
                        tint = StarPrimaryLight,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (post.isSharedCollaboration) {
                            "${post.author.name} & ${post.collaborators.first().name}"
                        } else {
                            post.author.name
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = StarPrimary.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = if (post.effectiveMediaUris.size > 1) "${post.effectiveMediaUris.size} PHOTOS" else post.type.name,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarPrimaryLight,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    if (post.isSharedCollaboration) {
                        Spacer(modifier = Modifier.width(4.dp))
                        CollabAttributionBadge(compact = true)
                    }
                }
                Text(
                    text = post.caption,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${post.likesCount} likes • ${post.comments.size} comments • ${post.reachCount} reach",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ReelSearchResultCard(
    reel: Post,
    onReelClick: () -> Unit,
    onCreatorClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, VipGold.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onReelClick() }
            .testTag("search_reel_${reel.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                val media = reel.mediaRes
                if (media != null) {
                    androidx.compose.foundation.Image(
                        painter = painterResource(id = media),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Play Reel",
                        tint = VipGold,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (reel.isSharedCollaboration) {
                            "${reel.author.name} & ${reel.collaborators.first().name}"
                        } else {
                            reel.author.name
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = VipGoldDark.copy(alpha = 0.3f)
                    ) {
                        Text(
                            text = if (reel.durationSeconds > 0) "${reel.durationSeconds}s Reel" else "Reel",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = VipGold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    if (reel.isSharedCollaboration) {
                        Spacer(modifier = Modifier.width(4.dp))
                        CollabAttributionBadge(compact = true)
                    }
                }
                Text(
                    text = reel.caption,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${reel.reachCount} reach • ${reel.likesCount} likes",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ExplorePostCard(
    post: Post,
    onPostClick: () -> Unit,
    onCreatorClick: () -> Unit,
    onCollaboratorClick: (String) -> Unit = { onCreatorClick() },
    onMentionClick: (String) -> Unit = {},
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onOpenTaggedPeople: (() -> Unit)? = null,
    onReshareClick: (() -> Unit)? = null,
    onOpenOriginalPost: ((String) -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("explore_post_${post.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header: Author info (or equal 50/50 collab header)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (post.isSharedCollaboration) {
                    CollaboratorHeaderRow(
                        post = post,
                        onCreatorClick = onCollaboratorClick,
                        darkSurface = false,
                        showBadge = true,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onCreatorClick() },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(user = post.author, size = 40.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = post.author.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (post.author.isPremiumActive() && post.author.isBadgeVisible("vip_star")) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    VerifiedBadge(size = 13.dp)
                                }
                            }
                            Text(
                                text = "@${post.author.username}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when (post.type) {
                        PostType.REEL -> VipGoldDark.copy(alpha = 0.3f)
                        PostType.STAR_CLIP -> ReachCyan.copy(alpha = 0.2f)
                        else -> StarPrimary.copy(alpha = 0.15f)
                    }
                ) {
                    Text(
                        text = if (post.effectiveMediaUris.size > 1 && post.type == PostType.PHOTO) "CAROUSEL" else post.type.name,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (post.type) {
                            PostType.REEL -> VipGold
                            PostType.STAR_CLIP -> ReachCyanGlow
                            else -> StarPrimaryLight
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Caption with clickable @mentions
            ClickableMentionText(
                text = post.caption,
                onMentionClick = onMentionClick,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )

            // Tags
            if (post.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = post.tags.joinToString(" ") { if (it.startsWith("#")) it else "#$it" },
                    fontSize = 12.sp,
                    color = StarPrimaryLight,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Reshare attribution card if this is a Feed reshare
            post.reshareAttribution?.let { attr ->
                Spacer(modifier = Modifier.height(10.dp))
                ReshareAttributionCard(
                    attribution = attr,
                    onOpenOriginalPost = { origId -> onOpenOriginalPost?.invoke(origId) },
                    onCreatorClick = onCollaboratorClick
                )
            }

            // Media Container
            Spacer(modifier = Modifier.height(10.dp))
            if (post.type == PostType.PHOTO && post.effectiveMediaUris.isNotEmpty()) {
                TaggedMediaFrame(
                    postId = post.id,
                    mediaUris = post.effectiveMediaUris,
                    mediaTags = post.mediaTags,
                    onCreatorClick = onCollaboratorClick,
                    onOpenTaggedList = { onOpenTaggedPeople?.invoke() },
                    height = 190.dp,
                    modifier = Modifier.testTag("explore_post_media_${post.id}")
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onPostClick() }
                        .testTag("explore_post_media_${post.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    val media = post.mediaRes
                    if (media != null) {
                        androidx.compose.foundation.Image(
                            painter = painterResource(id = media),
                            contentDescription = post.caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (!post.mediaUri.isNullOrBlank() && post.type == PostType.PHOTO) {
                        AsyncImage(
                            model = post.mediaUri,
                            contentDescription = post.caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                    // Stylized placeholder for post without media
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = when (post.type) {
                                PostType.REEL, PostType.STAR_CLIP -> Icons.Filled.Movie
                                PostType.VIDEO -> Icons.Filled.Videocam
                                else -> Icons.Filled.Photo
                            },
                            contentDescription = null,
                            tint = StarPrimaryLight,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "AKASH SOCIAL Content",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // If Reel, show Play Overlay
                if (post.type == PostType.REEL || post.type == PostType.STAR_CLIP) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Row: Like, Comment, Save
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Like button
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { onToggleLike() }
                            .testTag("post_like_${post.id}")
                    ) {
                        Icon(
                            imageVector = if (post.isLikedByCurrentUser) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (post.isLikedByCurrentUser) Color.Red else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${post.likesCount}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Comment button
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { onPostClick() }
                            .testTag("post_comment_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Comment",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${post.comments.size}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (onReshareClick != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { onReshareClick() }
                                .testTag("explore_reshare_${post.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Repeat,
                                contentDescription = "Reshare",
                                tint = StarPrimaryLight,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Reshare",
                                fontSize = 12.sp,
                                color = StarPrimaryLight,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Reach Indicator
                Text(
                    text = "${post.reachCount} reach",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun SpotlightCreatorCard(
    spotlight: CreatorSpotlight,
    onCreatorClick: () -> Unit,
    onToggleFan: () -> Unit
) {
    val creator = spotlight.creator
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(256.dp)
            .clickable { onCreatorClick() }
            .testTag("spotlight_card_${spotlight.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Metric Badge
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = spotlight.metric.badgeText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(user = creator, size = 44.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = creator.name,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "@${creator.username}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = spotlight.reasonWhyFeatured,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                lineHeight = 16.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = StreakFlame,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${creator.streakDays}d Streak",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StreakFlame
                    )
                }

                FanFriendButton(
                    user = creator,
                    onToggleFan = onToggleFan,
                    compact = true
                )
            }
        }
    }
}
