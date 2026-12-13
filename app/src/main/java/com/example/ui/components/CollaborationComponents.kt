package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun MiniCreatorAvatar(
    name: String,
    avatarUri: String?,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    if (!avatarUri.isNullOrBlank()) {
        AsyncImage(
            model = avatarUri,
            contentDescription = "$name avatar",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(StarPrimary, ReachCyan)))
                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name.take(1).ifBlank { "C" }.uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.4f).sp
            )
        }
    }
}

@Composable
fun CollabAttributionBadge(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    darkSurface: Boolean = false
) {
    val bgColor = if (darkSurface) StarPrimary.copy(alpha = 0.35f) else StarPrimary.copy(alpha = 0.14f)
    val borderColor = if (darkSurface) ReachCyanGlow.copy(alpha = 0.65f) else StarPrimaryLight.copy(alpha = 0.45f)
    val contentColor = if (darkSurface) Color.White else StarPrimaryLight
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(0.75.dp, borderColor),
        modifier = modifier.testTag("collab_50_50_badge")
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 2.dp else 3.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Handshake,
                contentDescription = "50/50 Creator Collaboration",
                tint = if (darkSurface) ReachCyanGlow else StarPrimaryLight,
                modifier = Modifier.size(if (compact) 11.dp else 13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "50/50 Collab",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                fontSize = if (compact) 10.sp else 11.sp
            )
        }
    }
}

/**
 * Equal 50/50 creator attribution header with overlapping avatars and individually clickable handles.
 */
@Composable
fun CollaboratorHeaderRow(
    post: Post,
    onCreatorClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    darkSurface: Boolean = false,
    showBadge: Boolean = true
) {
    val collabs = post.collaborators
    val textPrimary = if (darkSurface) Color.White else MaterialTheme.colorScheme.onSurface
    val textSecondary = if (darkSurface) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier.testTag("collab_header_${post.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Overlapping dual / multi avatars
        Box(
            modifier = Modifier
                .width((36 + (collabs.take(2).size * 18)).dp)
                .height(38.dp)
        ) {
            MiniCreatorAvatar(
                name = post.authorName,
                avatarUri = post.authorAvatarUri,
                size = 36.dp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .clickable { onCreatorClick(post.authorId) }
                    .testTag("collab_avatar_primary_${post.authorId}")
            )
            collabs.take(2).forEachIndexed { idx, collab ->
                MiniCreatorAvatar(
                    name = collab.name,
                    avatarUri = collab.avatarUri,
                    size = 32.dp,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = ((idx + 1) * 18).dp)
                        .clickable { onCreatorClick(collab.userId) }
                        .testTag("collab_avatar_co_${collab.userId}")
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "@${post.authorUsername.removePrefix("@")}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clickable { onCreatorClick(post.authorId) }
                        .testTag("collab_handle_primary_${post.authorId}")
                )
                if (collabs.isNotEmpty()) {
                    Text(
                        text = " & ",
                        style = MaterialTheme.typography.labelLarge,
                        color = textSecondary
                    )
                    val firstCollab = collabs.first()
                    Text(
                        text = "@${firstCollab.username.removePrefix("@")}" +
                            if (collabs.size > 1) " +${collabs.size - 1}" else "",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (darkSurface) ReachCyanGlow else StarPrimaryLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable { onCreatorClick(firstCollab.userId) }
                            .testTag("collab_handle_co_${firstCollab.userId}")
                    )
                }
            }
            if (collabs.isNotEmpty() && showBadge) {
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CollabAttributionBadge(compact = true, darkSurface = darkSurface)
                    Text(
                        text = "Co-authored (${post.timestampText})",
                        style = MaterialTheme.typography.labelSmall,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CarouselMediaPager(
    mediaUris: List<String>,
    modifier: Modifier = Modifier,
    height: Dp = 320.dp
) {
    val cleanUris = remember(mediaUris) { mediaUris.filter { it.isNotBlank() }.distinct() }
    if (cleanUris.isEmpty()) return

    if (cleanUris.size == 1) {
        AsyncImage(
            model = cleanUris.first(),
            contentDescription = "Post media",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(14.dp))
                .testTag("carousel_single_media")
        )
        return
    }

    val pagerState = rememberPagerState(pageCount = { cleanUris.size })
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .testTag("carousel_media_pager")
    ) {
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
                text = "${pagerState.currentPage + 1}/${cleanUris.size}",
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
                val selected = pagerState.currentPage == idx
                Box(
                    modifier = Modifier
                        .size(if (selected) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (selected) Color.White else Color.White.copy(alpha = 0.45f))
                )
            }
        }
    }
}

@Composable
fun CollaboratorPickerSheet(
    title: String = "Invite Collaborator",
    isRegisteredUser: Boolean,
    candidatesProvider: (String) -> List<User>,
    selectedOrPendingIds: Set<String>,
    acceptedIds: Set<String> = emptySet(),
    pendingInviteByUserId: Map<String, PostCollaboration> = emptyMap(),
    onInviteOrSelect: (User) -> Unit,
    onCancelPendingInvite: ((PostCollaboration) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var searchQuery by remember { mutableStateOf("") }
    val candidates by remember(searchQuery, selectedOrPendingIds, acceptedIds) {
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
                .testTag("collaborator_picker_sheet"),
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
                            .testTag("collaborator_picker_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close collaborator picker"
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Co-authored 50/50 content appears on both profiles",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    CollabAttributionBadge(compact = true)
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!isRegisteredUser) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .testTag("collab_guest_restricted_banner")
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
                                text = "Sign in with a registered creator account to invite collaborators.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by @username or display name...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search creators"
                        )
                    },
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
                        .testTag("collaborator_search_input")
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
                                imageVector = Icons.Outlined.GroupAdd,
                                contentDescription = "No creators matched",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(42.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No matching creators found",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Try searching another @username or display name",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(candidates, key = { it.id }) { creator ->
                            val isAccepted = creator.id in acceptedIds
                            val pendingCollab = pendingInviteByUserId[creator.id]
                            val isPendingOrSelected = creator.id in selectedOrPendingIds || pendingCollab != null

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    0.8.dp,
                                    if (isAccepted || isPendingOrSelected) StarPrimaryLight.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("collab_candidate_row_${creator.id}")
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
                                        if (creator.bio.isNotBlank()) {
                                            Text(
                                                text = creator.bio,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    when {
                                        isAccepted -> {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = FriendEmerald.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = "Accepted",
                                                    color = FriendEmeraldGlow,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                        pendingCollab != null && onCancelPendingInvite != null -> {
                                            OutlinedButton(
                                                onClick = { onCancelPendingInvite(pendingCollab) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("collab_cancel_pending_${creator.id}")
                                            ) {
                                                Text("Cancel Invite")
                                            }
                                        }
                                        isPendingOrSelected -> {
                                            FilledTonalButton(
                                                onClick = { onInviteOrSelect(creator) },
                                                enabled = isRegisteredUser,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("collab_selected_button_${creator.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Check,
                                                    contentDescription = "Selected collaborator",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Pending")
                                            }
                                        }
                                        else -> {
                                            Button(
                                                onClick = { onInviteOrSelect(creator) },
                                                enabled = isRegisteredUser,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("collab_invite_button_${creator.id}")
                                            ) {
                                                Text("Invite")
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
}

@Composable
fun EditPostSheet(
    post: Post,
    postCollaborations: List<PostCollaboration>,
    isRegisteredUser: Boolean,
    candidatesProvider: (String) -> List<User>,
    onSaveEdit: (caption: String, privacy: PostPrivacy) -> Unit,
    onInviteCollaborator: (User) -> Unit,
    onCancelPendingInvite: (PostCollaboration) -> Unit,
    onDismiss: () -> Unit,
    onUpdatePostTags: ((List<MediaTag>) -> Unit)? = null
) {
    BackHandler(onBack = onDismiss)

    var caption by remember(post.id) { mutableStateOf(post.caption) }
    var privacy by remember(post.id) { mutableStateOf(post.privacy) }
    var workingTags by remember(post.id, post.mediaTags) { mutableStateOf(post.mediaTags) }
    var showPicker by remember { mutableStateOf(false) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showPinEditor by remember { mutableStateOf(false) }

    val pendingByUser = remember(postCollaborations) {
        postCollaborations
            .filter { it.status == CollaborationStatus.PENDING }
            .associateBy { it.invitedCreatorId }
    }
    val acceptedIds = remember(post, postCollaborations) {
        (post.collaborators.map { it.userId } +
            postCollaborations.filter { it.status == CollaborationStatus.ACCEPTED }.map { it.invitedCreatorId }).toSet()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 36.dp)
                .testTag("edit_post_sheet"),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("edit_post_close_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close edit post")
                    }
                    Text(
                        text = "Edit Post, Tags & Collaborators",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (onUpdatePostTags != null && workingTags != post.mediaTags) {
                                onUpdatePostTags(workingTags)
                            }
                            onSaveEdit(caption, privacy)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("edit_post_save_button")
                    ) {
                        Text("Save")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Caption") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_post_caption_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Audience Privacy",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PostPrivacy.entries.forEach { option ->
                        val selected = privacy == option
                        FilterChip(
                            selected = selected,
                            onClick = { privacy = option },
                            label = {
                                Text(
                                    when (option) {
                                        PostPrivacy.PUBLIC -> "Public"
                                        PostPrivacy.PRIVATE -> "Friends"
                                        PostPrivacy.CLOSE_FRIENDS -> "Close Friends"
                                    }
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("edit_post_privacy_${option.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tagged People Editor Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tagged People (${workingTags.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tag creators in this ${post.type.name.lowercase()} and notify them instantly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showTagPicker = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("edit_post_tag_people_button")
                    ) {
                        Icon(Icons.Filled.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tag People")
                    }
                }

                if (workingTags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    workingTags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StarPrimary.copy(alpha = 0.08f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MiniCreatorAvatar(name = tag.name.ifBlank { tag.username }, avatarUri = tag.avatarUri, size = 32.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "@${tag.username.removePrefix("@")}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { workingTags = workingTags.filterNot { it.userId == tag.userId } },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove @${tag.username} tag")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "50/50 Creator Collaborators",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Invite a registered creator or cancel pending invites.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showPicker = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("edit_post_add_collab_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Invite")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                post.collaborators.forEach { co ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FriendEmerald.copy(alpha = 0.1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniCreatorAvatar(name = co.name, avatarUri = co.avatarUri, size = 34.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(co.name, fontWeight = FontWeight.SemiBold)
                                Text("@${co.username.removePrefix("@")} • Active 50/50 Co-Creator", style = MaterialTheme.typography.labelSmall, color = FriendEmeraldGlow)
                            }
                        }
                    }
                }

                pendingByUser.values.forEach { pending ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniCreatorAvatar(
                                name = pending.invitedCreatorName,
                                avatarUri = pending.invitedCreatorAvatarUri,
                                size = 34.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pending.invitedCreatorName, fontWeight = FontWeight.SemiBold)
                                Text("@${pending.invitedCreatorUsername} • Pending Invitation", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(
                                onClick = { onCancelPendingInvite(pending) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("edit_post_cancel_invite_${pending.id}")
                            ) {
                                Text("Cancel", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        CollaboratorPickerSheet(
            title = "Invite Collaborator to Post",
            isRegisteredUser = isRegisteredUser,
            candidatesProvider = candidatesProvider,
            selectedOrPendingIds = pendingByUser.keys + acceptedIds,
            acceptedIds = acceptedIds,
            pendingInviteByUserId = pendingByUser,
            onInviteOrSelect = { creator ->
                onInviteCollaborator(creator)
                showPicker = false
            },
            onCancelPendingInvite = onCancelPendingInvite,
            onDismiss = { showPicker = false }
        )
    }

    if (showTagPicker) {
        TagPeopleSheet(
            title = "Tag People in Post",
            isRegisteredUser = isRegisteredUser,
            candidatesProvider = candidatesProvider,
            currentTags = workingTags,
            hasPhotoMedia = post.type == PostType.PHOTO && post.effectiveMediaUris.isNotEmpty(),
            onToggleTag = { creator, mediaIdx, fx, fy ->
                val exists = workingTags.any { it.userId == creator.id }
                workingTags = if (exists && fx == null) {
                    workingTags.filterNot { it.userId == creator.id }
                } else {
                    workingTags.filterNot { it.userId == creator.id } + MediaTag(
                        userId = creator.id,
                        username = creator.displayUsername,
                        name = creator.name,
                        avatarUri = creator.avatarUri,
                        avatarRes = creator.avatarDrawableRes,
                        isVerified = creator.isVerified,
                        hasVipStar = creator.vipStarActive,
                        mediaIndex = mediaIdx,
                        xFraction = fx,
                        yFraction = fy,
                        taggedByUserId = post.authorId
                    )
                }
            },
            onRemoveTagUser = { uid -> workingTags = workingTags.filterNot { it.userId == uid } },
            onOpenPinEditor = {
                showTagPicker = false
                showPinEditor = true
            },
            onDismiss = { showTagPicker = false }
        )
    }

    if (showPinEditor) {
        PhotoPinTagEditorDialog(
            mediaUris = post.effectiveMediaUris,
            initialTags = workingTags,
            isRegisteredUser = isRegisteredUser,
            candidatesProvider = candidatesProvider,
            buildTagForUser = { creator, idx, fx, fy ->
                MediaTag(
                    userId = creator.id,
                    username = creator.displayUsername,
                    name = creator.name,
                    avatarUri = creator.avatarUri,
                    avatarRes = creator.avatarDrawableRes,
                    isVerified = creator.isVerified,
                    hasVipStar = creator.vipStarActive,
                    mediaIndex = idx,
                    xFraction = fx,
                    yFraction = fy,
                    taggedByUserId = post.authorId
                )
            },
            onSaveTags = { updated ->
                workingTags = updated
                showPinEditor = false
            },
            onDismiss = { showPinEditor = false }
        )
    }
}
