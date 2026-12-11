package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AiSourceCitation
import com.example.model.DiscoverWebInsight
import com.example.ui.theme.ReachCyan
import com.example.ui.theme.ReachCyanGlow
import com.example.ui.theme.StarPrimary

fun safeOpenWebUrl(context: Context, rawUrl: String) {
    val clean = rawUrl.trim()
    val lower = clean.lowercase()
    if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
        Toast.makeText(context, "Invalid web link", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Unable to open web link", Toast.LENGTH_SHORT).show()
    }
}

private fun domainFromUrl(url: String): String {
    return try {
        Uri.parse(url).host?.removePrefix("www.") ?: "Web"
    } catch (_: Exception) {
        "Web"
    }
}

/**
 * Shared Google Search attribution block rendering:
 * 1. Verified "Google Search Grounded" badge (when grounded)
 * 2. Horizontal Search Query pills ("Search: ...")
 * 3. Horizontal clickable Web Source chips opening external browser safely
 */
@Composable
fun SearchGroundingAttributionSection(
    isGrounded: Boolean,
    searchQueries: List<String>,
    sources: List<AiSourceCitation>,
    onOpenUrl: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val hasAttribution = isGrounded || searchQueries.isNotEmpty() || sources.isNotEmpty()
    if (!hasAttribution) return

    val context = LocalContext.current
    val openLink: (String) -> Unit = onOpenUrl ?: { url -> safeOpenWebUrl(context, url) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("search_grounding_attribution"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isGrounded) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ReachCyan.copy(alpha = 0.14f),
                border = BorderStroke(0.75.dp, ReachCyan.copy(alpha = 0.35f)),
                modifier = Modifier.testTag("google_search_grounded_badge")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Google Search Grounded",
                        tint = ReachCyanGlow,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Google Search Grounded",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ReachCyanGlow
                    )
                }
            }
        }

        if (searchQueries.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_queries_row")
            ) {
                itemsIndexed(searchQueries) { idx, q ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("search_query_pill_$idx")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Search: $q",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (sources.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_sources_row")
            ) {
                itemsIndexed(sources) { idx, src ->
                    val domain = domainFromUrl(src.url)
                    val label = if (src.title.equals(domain, ignoreCase = true) || src.title.isBlank()) {
                        domain
                    } else {
                        "$domain • ${src.title}"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.75.dp, ReachCyan.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { openLink(src.url) }
                            .testTag("search_source_chip_$idx")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open source ${src.title}",
                                tint = ReachCyanGlow,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 220.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact M3 summary card displayed above social search results on DiscoverScreen.
 */
@Composable
fun DiscoverWebInsightsCard(
    insight: DiscoverWebInsight,
    onRetry: () -> Unit,
    onAskAkashAi: (String) -> Unit,
    onOpenUrl: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (insight.query.length < 2) return
    val showCard = insight.isLoading || insight.summary.isNotBlank() || !insight.errorMessage.isNullOrBlank()
    if (!showCard) return

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        border = BorderStroke(
            0.75.dp,
            if (insight.isGrounded) ReachCyan.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("discover_web_insights_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.Public,
                        contentDescription = null,
                        tint = ReachCyanGlow,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Web Insights • \"${insight.query}\"",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            when {
                insight.isLoading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = ReachCyanGlow
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Searching Google for live insights...",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                insight.summary.isNotBlank() -> {
                    Text(
                        text = insight.summary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("discover_web_summary_text")
                    )

                    SearchGroundingAttributionSection(
                        isGrounded = insight.isGrounded,
                        searchQueries = insight.searchQueries,
                        sources = insight.sources,
                        onOpenUrl = onOpenUrl
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FilledTonalButton(
                            onClick = { onAskAkashAi("Tell me more about ${insight.query}") },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = StarPrimary.copy(alpha = 0.14f),
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("discover_ask_akash_ai_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ask AKASH AI", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                !insight.errorMessage.isNullOrBlank() -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = insight.errorMessage,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("discover_web_retry_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retry", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
