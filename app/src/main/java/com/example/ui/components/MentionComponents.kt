package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.User
import com.example.ui.theme.ReachCyanGlow
import com.example.ui.theme.StarPrimary
import com.example.ui.theme.StarPrimaryLight

private val ACTIVE_MENTION_REGEX = Regex("(?:^|\\s)@([A-Za-z0-9_.]*)$")
private val MENTION_TOKEN_REGEX = Regex("@([A-Za-z0-9_.]+)")
private val ACTIVE_HASHTAG_REGEX = Regex("(?:^|\\s)#([A-Za-z0-9_]*)$")
private val HASHTAG_TOKEN_REGEX = Regex("#([A-Za-z0-9_]+)")

/**
 * Returns the active trailing `@query` prefix being typed (e.g. "aar" for "Hi @aar", or "" for "@"),
 * or null if the text does not currently end inside an @mention token.
 */
fun extractActiveMentionQuery(text: String): String? {
    val match = ACTIVE_MENTION_REGEX.find(text) ?: return null
    return match.groupValues.getOrNull(1)
}

/**
 * Replaces the active trailing `@query` token with `@cleanUsername ` cleanly.
 */
fun insertMentionIntoText(text: String, username: String): String {
    val cleanUsername = username.removePrefix("@").trim()
    ACTIVE_MENTION_REGEX.find(text) ?: return if (text.isBlank()) "@$cleanUsername " else "$text @$cleanUsername "
    val atIdx = text.lastIndexOf('@')
    if (atIdx < 0) return "$text @$cleanUsername "
    return text.substring(0, atIdx) + "@$cleanUsername "
}

/**
 * Extracts all unique normalized usernames mentioned with `@` in [text].
 */
fun parseMentionUsernamesFromText(text: String): List<String> {
    return MENTION_TOKEN_REGEX.findAll(text)
        .map { it.groupValues[1].trim() }
        .filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }
        .toList()
}

/**
 * Returns the active trailing `#query` prefix being typed (e.g. "des" for "Art #des", or "" for "#"),
 * or null if the text does not currently end inside a #hashtag token.
 */
fun extractActiveHashtagQuery(text: String): String? {
    val match = ACTIVE_HASHTAG_REGEX.find(text) ?: return null
    return match.groupValues.getOrNull(1)
}

/**
 * Replaces the active trailing `#query` token with `#cleanTag ` cleanly.
 */
fun insertHashtagIntoText(text: String, tag: String): String {
    val cleanTag = tag.removePrefix("#").trim()
    ACTIVE_HASHTAG_REGEX.find(text) ?: return if (text.isBlank()) "#$cleanTag " else "${text.trimEnd()} #$cleanTag "
    val hashIdx = text.lastIndexOf('#')
    if (hashIdx < 0) return "${text.trimEnd()} #$cleanTag "
    return text.substring(0, hashIdx) + "#$cleanTag "
}

/**
 * Extracts all unique normalized `#hashtags` from [text].
 */
fun parseHashtagsFromText(text: String): List<String> {
    return HASHTAG_TOKEN_REGEX.findAll(text)
        .map { "#${it.groupValues[1].trim()}" }
        .filter { it.length > 1 }
        .distinctBy { it.lowercase() }
        .toList()
}

@Composable
fun HashtagSuggestionsCard(
    query: String,
    suggestions: List<String>,
    onSelectHashtag: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cleanQuery = query.removePrefix("#").trim()
    val customOption = if (cleanQuery.isNotBlank() && suggestions.none { it.equals("#$cleanQuery", ignoreCase = true) }) {
        "#$cleanQuery"
    } else null

    if (suggestions.isEmpty() && customOption == null) return

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, com.example.ui.theme.ReachCyan.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hashtag_suggestions_card")
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ReachCyanGlow
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (cleanQuery.isBlank()) "Trending Hashtags" else "Hashtags matching \"#$cleanQuery\"",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = ReachCyanGlow
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            if (customOption != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectHashtag(customOption) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("hashtag_suggestion_create_custom"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add $customOption",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ReachCyanGlow
                    )
                }
            }

            suggestions.take(5).forEach { tag ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectHashtag(tag) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("hashtag_suggestion_${tag.removePrefix("#")}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = tag,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap to add",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun MentionSuggestionsCard(
    query: String,
    suggestions: List<User>,
    onSelectCreator: (User) -> Unit,
    modifier: Modifier = Modifier
) {
    if (suggestions.isEmpty()) return

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, StarPrimary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 210.dp)
            .testTag("mention_suggestions_card")
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.AlternateEmail,
                    contentDescription = null,
                    tint = ReachCyanGlow,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (query.isBlank()) "Suggest Creators to Mention" else "Creators matching \"@$query\"",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = ReachCyanGlow
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier.fillMaxWidth()
            ) {
                items(suggestions.take(6), key = { it.id }) { creator ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectCreator(creator) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("mention_suggestion_${creator.username.removePrefix("@")}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(user = creator, size = 34.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = creator.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (creator.vipStarActive) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    VipStarBadge(size = 11.dp)
                                }
                                if (creator.isVerified) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    VerifiedBadge(size = 11.dp)
                                }
                                if (creator.privacySettings.isPrivateAccount) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "Private Account",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                            Text(
                                text = "@${creator.displayUsername}",
                                fontSize = 11.5.sp,
                                color = StarPrimaryLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ClickableMentionText(
    text: String,
    onMentionClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    mentionColor: Color = StarPrimaryLight,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val matches = MENTION_TOKEN_REGEX.findAll(text).toList()
    if (matches.isEmpty()) {
        Text(
            text = text,
            style = style,
            maxLines = maxLines,
            overflow = overflow,
            modifier = modifier
        )
        return
    }

    val annotated = buildAnnotatedString {
        var lastIndex = 0
        for (match in matches) {
            if (match.range.first > lastIndex) {
                append(text.substring(lastIndex, match.range.first))
            }
            val fullToken = match.value
            val username = match.groupValues[1]
            withLink(
                LinkAnnotation.Clickable(
                    tag = "mention_$username",
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = mentionColor,
                            fontWeight = FontWeight.Bold
                        )
                    ),
                    linkInteractionListener = {
                        onMentionClick(username)
                    }
                )
            ) {
                append(fullToken)
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < text.length) {
            append(text.substring(lastIndex))
        }
    }

    Text(
        text = annotated,
        style = style,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier
    )
}
