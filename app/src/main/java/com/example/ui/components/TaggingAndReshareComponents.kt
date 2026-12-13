package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.model.*
import com.example.ui.theme.*
import kotlin.math.roundToInt

/**
 * Floating positioned @username tag pins rendered inside the bounds of an image or carousel page.
 */
@Composable
fun MediaTagPinsOverlay(
    mediaTags: List<MediaTag>,
    pageIndex: Int,
    visible: Boolean,
    onCreatorClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onRemovePin: ((MediaTag) -> Unit)? = null
) {
    val pageTags = remember(mediaTags, pageIndex) {
        mediaTags.filter { it.mediaIndex == pageIndex }
    }
    if (pageTags.isEmpty()) return

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        pageTags.forEachIndexed { idx, tag ->
            val fx = (tag.xFraction ?: (0.25f + (idx % 3) * 0.24f)).coerceIn(0.12f, 0.88f)
            val fy = (tag.yFraction ?: (0.45f + (idx / 3) * 0.14f)).coerceIn(0.14f, 0.86f)
            val offsetX = (fx * containerWidthPx).roundToInt() - 72
            val offsetY = (fy * containerHeightPx).roundToInt() - 28

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn() + scaleIn(
                    initialScale = 0.8f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier.offset {
                    IntOffset(
                        x = offsetX.coerceIn(12, (containerWidthPx.toInt() - 160).coerceAtLeast(12)),
                        y = offsetY.coerceIn(12, (containerHeightPx.toInt() - 64).coerceAtLeast(12))
                    )
                }
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.84f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onCreatorClick(tag.userId) }
                        .testTag("media_tag_pin_${tag.userId}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "@${tag.username.removePrefix("@")}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (onRemovePin != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove @${tag.username} tag",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable { onRemovePin(tag) }
                                    .testTag("pin_tag_remove_${tag.userId}")
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Bottom-left compact person badge showing how many creators are tagged in this media.
 */
@Composable
fun TaggedPeopleIndicatorPill(
    tagCount: Int,
    pinsVisible: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTagValue: String = "tagged_indicator_pill"
) {
    if (tagCount <= 0) return
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (pinsVisible) StarPrimary.copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.72f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.25f)),
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .wrapContentSize(Alignment.BottomStart)
            .testTag(testTagValue)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = "View $tagCount tagged people",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (tagCount == 1) "1 tagged" else "$tagCount tagged",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Interactive single or multi-photo frame that renders tap-to-reveal tag pins plus a direct sheet button.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaggedMediaFrame(
    postId: String,
    mediaUris: List<String>,
    mediaTags: List<MediaTag>,
    onCreatorClick: (String) -> Unit,
    onOpenTaggedList: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 320.dp
) {
    val cleanUris = remember(mediaUris) { mediaUris.filter { it.isNotBlank() }.distinct() }
    if (cleanUris.isEmpty()) return

    var showPins by remember(postId) { mutableStateOf(false) }
    val pagerState = rememberPagerState(pageCount = { cleanUris.size })
    val currentPage = pagerState.currentPage
    val currentPageHasPinnedCoords = remember(mediaTags, currentPage) {
        mediaTags.any { it.mediaIndex == currentPage && it.xFraction != null && it.yFraction != null }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .testTag(if (cleanUris.size > 1) "carousel_media_pager" else "carousel_single_media")
    ) {
        if (cleanUris.size == 1) {
            AsyncImage(
                model = cleanUris.first(),
                contentDescription = "Post media",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(enabled = mediaTags.isNotEmpty()) {
                        if (currentPageHasPinnedCoords) showPins = !showPins else onOpenTaggedList()
                    }
            )
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                AsyncImage(
                    model = cleanUris[page],
                    contentDescription = "Carousel photo ${page + 1} of ${cleanUris.size}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(enabled = mediaTags.isNotEmpty()) {
                            if (currentPageHasPinnedCoords) showPins = !showPins else onOpenTaggedList()
                        }
                        .testTag("carousel_page_$page")
                )
            }

            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .testTag("carousel_page_indicator")
            ) {
                Text(
                    text = "${currentPage + 1}/${cleanUris.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                repeat(cleanUris.size) { idx ->
                    val selected = currentPage == idx
                    Box(
                        modifier = Modifier
                            .size(if (selected) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color.White else Color.White.copy(alpha = 0.45f))
                    )
                }
            }
        }

        if (mediaTags.isNotEmpty()) {
            MediaTagPinsOverlay(
                mediaTags = mediaTags,
                pageIndex = currentPage,
                visible = showPins,
                onCreatorClick = onCreatorClick
            )

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TaggedPeopleIndicatorPill(
                    tagCount = mediaTags.size,
                    pinsVisible = showPins,
                    onClick = {
                        if (currentPageHasPinnedCoords) {
                            showPins = !showPins
                        } else {
                            onOpenTaggedList()
                        }
                    },
                    testTagValue = "tagged_indicator_pill_$postId"
                )
                if (showPins || !currentPageHasPinnedCoords) {
                    Surface(
                        onClick = onOpenTaggedList,
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .testTag("tagged_view_all_pill_$postId")
                    ) {
                        Text(
                            text = "Details",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reshare attribution card embedded inside reshared Feed posts and Stories.
 */
@Composable
fun ReshareAttributionCard(
    attribution: ReshareAttribution,
    onOpenOriginalPost: (String) -> Unit,
    onCreatorClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    darkSurface: Boolean = false
) {
    val bgColor = if (darkSurface) Color.Black.copy(alpha = 0.56f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val borderColor = if (darkSurface) ReachCyanGlow.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
    val primaryColor = if (darkSurface) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryColor = if (darkSurface) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(0.9.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onOpenOriginalPost(attribution.postId) }
            .testTag("reshare_attribution_card_${attribution.postId}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!attribution.mediaPreviewUri.isNullOrBlank()) {
                AsyncImage(
                    model = attribution.mediaPreviewUri,
                    contentDescription = "Original post thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Repeat,
                        contentDescription = "Reshared post",
                        tint = if (darkSurface) ReachCyanGlow else StarPrimaryLight,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Reshared from @${attribution.authorUsername.removePrefix("@")}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (darkSurface) ReachCyanGlow else StarPrimaryLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onCreatorClick(attribution.authorId) }
                    )
                }
                if (attribution.captionPreview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = attribution.captionPreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = primaryColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${attribution.authorName} • ${attribution.postType.name.lowercase().replaceFirstChar { it.uppercase() }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = "Open original post",
                tint = secondaryColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Searchable registered-creator sheet to tag people (and optionally anchor to a photo pin coordinate).
 */
@Composable
fun TagPeopleSheet(
    title: String = "Tag People",
    isRegisteredUser: Boolean,
    candidatesProvider: (String) -> List<User>,
    currentTags: List<MediaTag>,
    hasPhotoMedia: Boolean = false,
    pendingPinMediaIndex: Int = 0,
    pendingPinX: Float? = null,
    pendingPinY: Float? = null,
    onToggleTag: (User, Int, Float?, Float?) -> Unit,
    onRemoveTagUser: (String) -> Unit,
    onOpenPinEditor: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var searchQuery by remember { mutableStateOf("") }
    val taggedIds = remember(currentTags) { currentTags.map { it.userId }.toSet() }
    val candidates by remember(searchQuery, currentTags) {
        derivedStateOf { candidatesProvider(searchQuery) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 48.dp)
                .testTag("tag_people_sheet"),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("tag_picker_close_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close tag people")
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tagged creators are notified instantly",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (hasPhotoMedia && onOpenPinEditor != null) {
                        OutlinedButton(
                            onClick = onOpenPinEditor,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .padding(end = 6.dp)
                                .testTag("open_pin_tag_editor_button")
                        ) {
                            Icon(Icons.Filled.PinDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pin Photo")
                        }
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tag_picker_done_button")
                    ) {
                        Text("Done")
                    }
                }

                if (pendingPinX != null && pendingPinY != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StarPrimary.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, StarPrimaryLight.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = StarPrimaryLight,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Select a creator below to place pin on Photo ${pendingPinMediaIndex + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (currentTags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(currentTags, key = { it.userId }) { tag ->
                            InputChip(
                                selected = true,
                                onClick = { onRemoveTagUser(tag.userId) },
                                label = { Text("@${tag.username.removePrefix("@")}") },
                                trailingIcon = {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remove @${tag.username}",
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("selected_tag_chip_${tag.userId}")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!isRegisteredUser) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .testTag("tag_guest_restricted_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Registered account required",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sign in with a registered creator account to tag people.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search @username or name to tag...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search creators") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tag_search_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (candidates.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.PersonAdd,
                                contentDescription = "No matching creators",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(42.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No matching creators found",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(candidates, key = { it.id }) { creator ->
                            val isTagged = creator.id in taggedIds
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    0.8.dp,
                                    if (isTagged) StarPrimaryLight.copy(alpha = 0.6f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tag_candidate_row_${creator.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(user = creator, size = 44.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = creator.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (creator.isVerified || creator.vipStarActive) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                VerifiedBadge(size = 14.dp)
                                            }
                                        }
                                        Text(
                                            text = "@${creator.displayUsername} • ${creator.fansCount} Fans",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    if (isTagged) {
                                        FilledTonalButton(
                                            onClick = { onToggleTag(creator, pendingPinMediaIndex, pendingPinX, pendingPinY) },
                                            enabled = isRegisteredUser,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("tag_toggle_button_${creator.id}")
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Tagged")
                                        }
                                    } else {
                                        Button(
                                            onClick = { onToggleTag(creator, pendingPinMediaIndex, pendingPinX, pendingPinY) },
                                            enabled = isRegisteredUser,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("tag_toggle_button_${creator.id}")
                                        ) {
                                            Text("Tag")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive tap-on-photo pin tagger dialog supporting single photos and multi-photo carousels.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoPinTagEditorDialog(
    mediaUris: List<String>,
    initialTags: List<MediaTag>,
    isRegisteredUser: Boolean,
    candidatesProvider: (String) -> List<User>,
    buildTagForUser: (User, Int, Float?, Float?) -> MediaTag,
    onSaveTags: (List<MediaTag>) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val cleanUris = remember(mediaUris) { mediaUris.filter { it.isNotBlank() }.distinct() }
    var workingTags by remember(initialTags) { mutableStateOf(initialTags) }
    var pendingPinCoords by remember { mutableStateOf<Triple<Int, Float, Float>?>(null) }
    var showPickerForPin by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("photo_pin_tag_editor_dialog"),
            color = Color.Black
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pin_editor_close_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close photo tagger", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tap Photo to Tag People",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap anywhere on the photo to place a @mention pin",
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Button(
                        onClick = { onSaveTags(workingTags) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("pin_editor_save_button")
                    ) {
                        Text("Save (${workingTags.size})")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (cleanUris.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Add a photo first to place visual pins", color = Color.White.copy(alpha = 0.7f))
                    }
                } else {
                    val pagerState = rememberPagerState(pageCount = { cleanUris.size })
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(page, isRegisteredUser) {
                                        detectTapGestures { offset ->
                                            if (!isRegisteredUser) return@detectTapGestures
                                            val w = size.width.toFloat().coerceAtLeast(1f)
                                            val h = size.height.toFloat().coerceAtLeast(1f)
                                            val fx = (offset.x / w).coerceIn(0.08f, 0.92f)
                                            val fy = (offset.y / h).coerceIn(0.08f, 0.92f)
                                            pendingPinCoords = Triple(page, fx, fy)
                                            showPickerForPin = true
                                        }
                                    }
                                    .testTag("pin_editor_photo_canvas_$page")
                            ) {
                                AsyncImage(
                                    model = cleanUris[page],
                                    contentDescription = "Tap to tag photo ${page + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                MediaTagPinsOverlay(
                                    mediaTags = workingTags,
                                    pageIndex = page,
                                    visible = true,
                                    onCreatorClick = {},
                                    onRemovePin = { target ->
                                        workingTags = workingTags.filterNot { it.userId == target.userId }
                                    }
                                )
                            }
                        }

                        if (cleanUris.size > 1) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "${pagerState.currentPage + 1}/${cleanUris.size}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                pendingPinCoords = Triple(pagerState.currentPage, 0.5f, 0.5f)
                                showPickerForPin = true
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("pin_editor_add_from_list_button")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Person Tag")
                        }
                        if (workingTags.isNotEmpty()) {
                            Text(
                                text = "${workingTags.size} tagged",
                                color = ReachCyanGlow,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPickerForPin) {
        val coords = pendingPinCoords
        TagPeopleSheet(
            title = "Select Person for Pin",
            isRegisteredUser = isRegisteredUser,
            candidatesProvider = candidatesProvider,
            currentTags = workingTags,
            hasPhotoMedia = false,
            pendingPinMediaIndex = coords?.first ?: 0,
            pendingPinX = coords?.second,
            pendingPinY = coords?.third,
            onToggleTag = { creator, idx, fx, fy ->
                val newTag = buildTagForUser(creator, idx, fx, fy)
                workingTags = workingTags.filterNot { it.userId == creator.id } + newTag
                showPickerForPin = false
                pendingPinCoords = null
            },
            onRemoveTagUser = { uid ->
                workingTags = workingTags.filterNot { it.userId == uid }
            },
            onDismiss = {
                showPickerForPin = false
                pendingPinCoords = null
            }
        )
    }
}

/**
 * Sheet showing everyone tagged in a Post, Reel, or Story with one-tap Reshare & Remove My Tag controls.
 */
@Composable
fun TaggedUsersModalSheet(
    post: Post,
    currentUserId: String,
    canReshare: Boolean,
    creatorLookup: (String) -> User?,
    onCreatorClick: (String) -> Unit,
    onReshareClick: (Post) -> Unit,
    onRemoveMyTag: (String) -> Unit,
    onEditTags: ((Post) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val amITagged = remember(post, currentUserId) { post.isUserTagged(currentUserId) }
    val isAuthor = post.authorId == currentUserId

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 32.dp)
                .testTag("tagged_users_sheet_${post.id}"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalOffer,
                        contentDescription = null,
                        tint = StarPrimaryLight
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "In This ${if (post.isStory) "Story" else if (post.type == PostType.REEL) "Reel" else "Post"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (isAuthor && onEditTags != null) {
                        TextButton(
                            onClick = { onEditTags(post) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tagged_sheet_edit_tags_button")
                        ) {
                            Text("Edit Tags")
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("tagged_sheet_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close tagged list")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (post.mediaTags.isEmpty()) {
                    Text(
                        text = "No people tagged yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(post.mediaTags, key = { it.userId }) { tag ->
                            val resolved = creatorLookup(tag.userId)
                            val displayName = resolved?.name ?: tag.name.ifBlank { tag.username }
                            val displayHandle = resolved?.displayUsername ?: tag.username.removePrefix("@")
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onDismiss()
                                        onCreatorClick(tag.userId)
                                    }
                                    .testTag("tagged_user_row_${tag.userId}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MiniCreatorAvatar(
                                        name = displayName,
                                        avatarUri = resolved?.avatarUri ?: tag.avatarUri,
                                        size = 40.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (tag.isVerified || tag.hasVipStar || resolved?.isVerified == true) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                VerifiedBadge(size = 13.dp)
                                            }
                                        }
                                        Text(
                                            text = "@$displayHandle" + if (tag.userId == currentUserId) " • You" else "",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.ChevronRight,
                                        contentDescription = "Open profile",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (amITagged) {
                    Spacer(modifier = Modifier.height(14.dp))
                    if (canReshare) {
                        Button(
                            onClick = { onReshareClick(post) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("tagged_sheet_reshare_button")
                        ) {
                            Icon(Icons.Filled.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Reshare to Story or Feed")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedButton(
                        onClick = { onRemoveMyTag(post.id) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("tagged_sheet_remove_my_tag_button")
                    ) {
                        Icon(Icons.Filled.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Remove My Tag")
                    }
                }
            }
        }
    }
}

/**
 * Reshare sheet enabling users to reshare public/visible content to a 24h Story OR to the main Feed.
 */
@Composable
fun ReshareActionSheet(
    sourcePost: Post,
    canReshareResult: Result<Unit>,
    errorMessage: String?,
    onReshareToStory: (caption: String, audience: StoryAudience) -> Unit,
    onReshareToFeed: (caption: String, privacy: PostPrivacy) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var quoteCaption by remember(sourcePost.id) { mutableStateOf("") }
    var storyAudience by remember(sourcePost.id) { mutableStateOf(StoryAudience.FANS_FRIENDS) }
    var feedPrivacy by remember(sourcePost.id) { mutableStateOf(PostPrivacy.PUBLIC) }
    val allowed = canReshareResult.isSuccess
    val restrictionMsg = canReshareResult.exceptionOrNull()?.message ?: errorMessage

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 24.dp)
                .testTag("reshare_action_sheet_${sourcePost.id}"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Repeat, contentDescription = null, tint = StarPrimaryLight)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reshare Content",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("reshare_sheet_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close reshare")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                ReshareAttributionCard(
                    attribution = ReshareAttribution(
                        postId = sourcePost.id,
                        authorId = sourcePost.authorId,
                        authorName = sourcePost.authorName,
                        authorUsername = sourcePost.authorUsername,
                        postType = sourcePost.type,
                        captionPreview = sourcePost.caption.take(120),
                        mediaPreviewUri = sourcePost.thumbnailUri ?: sourcePost.mediaUri ?: sourcePost.effectiveMediaUris.firstOrNull()
                    ),
                    onOpenOriginalPost = {},
                    onCreatorClick = {}
                )

                if (!allowed && !restrictionMsg.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reshare_privacy_blocked_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = restrictionMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                } else if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = quoteCaption,
                    onValueChange = { quoteCaption = it },
                    label = { Text("Add a thought (optional)") },
                    placeholder = { Text("Say something about this...") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = allowed,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reshare_caption_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Destination 1: Reshare to Story
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StarPrimary.copy(alpha = 0.08f),
                    border = BorderStroke(0.9.dp, StarPrimaryLight.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Add to Your Story (24h)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(StoryAudience.FANS_FRIENDS, StoryAudience.PUBLIC).forEach { aud ->
                                FilterChip(
                                    selected = storyAudience == aud,
                                    onClick = { storyAudience = aud },
                                    label = { Text(if (aud == StoryAudience.PUBLIC) "Worldwide" else "Fans & Friends") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onReshareToStory(quoteCaption, storyAudience) },
                            enabled = allowed,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("reshare_to_story_button")
                        ) {
                            Icon(Icons.Filled.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Share to Story")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Destination 2: Reshare to Feed
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ReachCyan.copy(alpha = 0.08f),
                    border = BorderStroke(0.9.dp, ReachCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Reshare to Main Feed",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PostPrivacy.entries.forEach { option ->
                                FilterChip(
                                    selected = feedPrivacy == option,
                                    onClick = { feedPrivacy = option },
                                    label = {
                                        Text(
                                            when (option) {
                                                PostPrivacy.PUBLIC -> "Public"
                                                PostPrivacy.PRIVATE -> "Friends"
                                                PostPrivacy.CLOSE_FRIENDS -> "Close Friends"
                                            }
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = { onReshareToFeed(quoteCaption, feedPrivacy) },
                            enabled = allowed,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("reshare_to_feed_button")
                        ) {
                            Icon(Icons.Filled.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Post to Feed")
                        }
                    }
                }
            }
        }
    }
}
