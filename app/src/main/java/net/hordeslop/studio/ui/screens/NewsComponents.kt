package net.hordeslop.studio.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hordeslop.studio.domain.IntentChooserHelper
import net.hordeslop.studio.domain.NewsImportance
import net.hordeslop.studio.domain.NewsItem
import net.hordeslop.studio.domain.NewsMarkdownParser
import net.hordeslop.studio.domain.NewsSource
import net.hordeslop.studio.domain.NewsTextSegment
import net.hordeslop.studio.domain.NewsUiState
import net.hordeslop.studio.domain.NewsUrlValidator
import net.hordeslop.studio.ui.components.HordeIconButton
import net.hordeslop.studio.ui.components.HordeModalDialog
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.theme.HordeColors
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

const val EXTRA_OPEN_NEWS_MODAL = "open_news_modal"

enum class NewsSourceFilter(val label: String, val testTag: String) {
    ALL("All", "news_filter_all"),
    AI_HORDE("AI Horde", "news_filter_ai_horde"),
    HORDE_SLOP_STUDIO("HordeSlop Studio", "news_filter_horde_slop_studio"),
}

fun filterNewsItems(items: List<NewsItem>, filter: NewsSourceFilter): List<NewsItem> =
    when (filter) {
        NewsSourceFilter.ALL -> items
        NewsSourceFilter.AI_HORDE -> items.filter { it.source == NewsSource.AI_HORDE }
        NewsSourceFilter.HORDE_SLOP_STUDIO -> items.filter { it.source == NewsSource.HORDE_SLOP_STUDIO }
    }

fun plainPreviewText(rawMarkdown: String): String =
    NewsMarkdownParser.parse(rawMarkdown).joinToString(separator = "") { segment ->
        when (segment) {
            is NewsTextSegment.PlainText -> segment.text
            is NewsTextSegment.Link -> segment.label
        }
    }.replace(Regex("""\s+"""), " ").trim()

fun openSafeNewsUrl(
    context: Context,
    rawUrl: String,
    onError: ((String) -> Unit)? = null,
): Boolean {
    if (!NewsUrlValidator.isSafeHttpUrl(rawUrl)) {
        onError?.invoke("Unsupported link address")
        return false
    }
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl.trim())).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
    }
    val launched = IntentChooserHelper.launchExternalChooser(
        context = context,
        targetIntent = intent,
        title = "Open link",
    )
    if (!launched) {
        onError?.invoke("No external browser available for link")
    }
    return launched
}

private data class NewsBadgeColors(
    val container: Color,
    val border: Color,
    val content: Color,
)

private fun sourceBadgeColors(source: NewsSource): NewsBadgeColors = when (source) {
    NewsSource.AI_HORDE -> NewsBadgeColors(
        container = HordeColors.TealContainer,
        border = HordeColors.TealPrimary.copy(alpha = 0.45f),
        content = HordeColors.TealSoft,
    )
    NewsSource.HORDE_SLOP_STUDIO -> NewsBadgeColors(
        container = HordeColors.ElevatedButton,
        border = HordeColors.BorderStrong,
        content = HordeColors.TextPrimary,
    )
}

private fun importanceBadgeColors(importance: NewsImportance): NewsBadgeColors = when (importance) {
    NewsImportance.CRISIS -> NewsBadgeColors(
        container = HordeColors.RoseZone.copy(alpha = 0.16f),
        border = HordeColors.RoseZone.copy(alpha = 0.45f),
        content = HordeColors.RoseText,
    )
    NewsImportance.WORKERS,
    NewsImportance.UPCOMING,
    -> NewsBadgeColors(
        container = HordeColors.AmberZone.copy(alpha = 0.16f),
        border = HordeColors.AmberZone.copy(alpha = 0.40f),
        content = HordeColors.AmberText,
    )
    NewsImportance.INFORMATION,
    NewsImportance.INTEGRATION,
    NewsImportance.OTHER,
    -> NewsBadgeColors(
        container = HordeColors.TealContainer,
        border = HordeColors.TealPrimary.copy(alpha = 0.40f),
        content = HordeColors.TealSoft,
    )
}

@Composable
private fun NewsPillBadge(
    text: String,
    colors: NewsBadgeColors,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.container)
            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = colors.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewsBadgeRow(
    item: NewsItem,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        NewsPillBadge(
            text = item.source.displayLabel,
            colors = sourceBadgeColors(item.source),
        )
        NewsPillBadge(
            text = item.importanceLabel.ifBlank { item.importance.displayLabel },
            colors = importanceBadgeColors(item.importance),
        )
        if (item.datePublishedRaw.isNotBlank()) {
            Text(
                text = item.datePublishedRaw,
                fontSize = 11.sp,
                color = HordeColors.TextMuted,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
    }
}

@Composable
fun NewsNotificationBanner(
    item: NewsItem,
    onOpenNews: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCrisis = item.importance == NewsImportance.CRISIS
    val borderColor = if (isCrisis) {
        HordeColors.RoseZone.copy(alpha = 0.45f)
    } else {
        HordeColors.AmberZone.copy(alpha = 0.35f)
    }
    val accentTint = if (isCrisis) HordeColors.RoseText else HordeColors.AmberText
    val icon = if (isCrisis) Icons.Outlined.WarningAmber else Icons.Outlined.Campaign
    val shape = RoundedCornerShape(14.dp)

    Surface(
        color = HordeColors.SubCardSurface,
        shape = shape,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, shape)
            .clip(shape)
            .clickable(onClick = onOpenNews)
            .testTag("main_hub_news_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (isCrisis) "Urgent announcement" else "Announcement",
                tint = accentTint,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                NewsBadgeRow(item = item)
                Text(
                    text = item.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = remember(item.body) { plainPreviewText(item.body) },
                    fontSize = 12.sp,
                    color = HordeColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HordeIconButton(
                tooltip = "Dismiss news notification",
                onClick = onDismiss,
                modifier = Modifier.testTag("main_hub_news_banner_dismiss"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Dismiss news notification",
                    tint = HordeColors.TextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun MainHubNewsCard(
    newsState: NewsUiState,
    onOpenModal: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latest = newsState.latestItem
    val cardShape = RoundedCornerShape(12.dp)

    StudioCard(modifier = modifier.testTag("main_hub_news_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "News",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
            )
            HordeTextButton(
                tooltip = "View all news",
                onClick = onOpenModal,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("main_hub_news_view_all"),
            ) {
                Text(
                    text = "View all",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = HordeColors.TealSoft,
                )
            }
        }

        when {
            latest != null -> {
                val borderColor = if (latest.importance == NewsImportance.CRISIS) {
                    HordeColors.RoseZone.copy(alpha = 0.45f)
                } else {
                    HordeColors.BorderSubtle
                }
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = cardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, borderColor, cardShape)
                        .clip(cardShape)
                        .clickable(onClick = onOpenModal)
                        .testTag("main_hub_news_latest_item"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NewsBadgeRow(item = latest)
                        Text(
                            text = latest.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = remember(latest.body) { plainPreviewText(latest.body) },
                            fontSize = 12.sp,
                            color = HordeColors.TextSecondary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            newsState.isLoading -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("main_hub_news_loading"),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = HordeColors.TealPrimary,
                        trackColor = HordeColors.ElevatedButton,
                    )
                    Text(
                        text = "Loading latest announcements…",
                        fontSize = 12.sp,
                        color = HordeColors.TextMuted,
                    )
                }
            }

            newsState.sourceErrors.isNotEmpty() -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Unable to load news right now.",
                        fontSize = 12.sp,
                        color = HordeColors.TextMuted,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    HordeOutlinedButton(
                        tooltip = "Retry loading news",
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("main_hub_news_retry"),
                    ) {
                        Text(text = "Retry", fontSize = 12.sp, color = HordeColors.TextPrimary)
                    }
                }
            }

            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "No announcements yet.",
                        fontSize = 12.sp,
                        color = HordeColors.TextMuted,
                        modifier = Modifier.weight(1f),
                    )
                    HordeOutlinedButton(
                        tooltip = "Refresh news",
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("main_hub_news_retry"),
                    ) {
                        Text(text = "Refresh", fontSize = 12.sp, color = HordeColors.TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun NewsMarkdownText(
    text: String,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val segments = remember(text) { NewsMarkdownParser.parse(text) }
    val annotated = remember(segments) {
        buildAnnotatedString {
            for (segment in segments) {
                when (segment) {
                    is NewsTextSegment.PlainText -> append(segment.text)
                    is NewsTextSegment.Link -> {
                        withLink(
                            LinkAnnotation.Url(
                                url = segment.url,
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = HordeColors.TealSoft,
                                        textDecoration = TextDecoration.Underline,
                                    ),
                                ),
                                linkInteractionListener = { onOpenUrl(segment.url) },
                            ),
                        ) {
                            append(segment.label)
                        }
                    }
                }
            }
        }
    }
    Text(
        text = annotated,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = HordeColors.TextSecondary,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewsFeedModalSheet(
    newsState: NewsUiState,
    onRefresh: (force: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onShowToast: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var selectedFilter by rememberSaveable { mutableStateOf(NewsSourceFilter.ALL) }
    val filteredItems = remember(newsState.items, selectedFilter) {
        filterNewsItems(newsState.items, selectedFilter)
    }

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 700.dp,
        modifier = Modifier.testTag("news_modal_sheet"),
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "News & Announcements",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                    Text(
                        text = "${filteredItems.size} item${if (filteredItems.size == 1) "" else "s"}",
                        fontSize = 12.sp,
                        color = HordeColors.TextMuted,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HordeIconButton(
                        tooltip = "Refresh news",
                        onClick = { onRefresh(true) },
                        enabled = !newsState.isLoading && !newsState.isRefreshing,
                        modifier = Modifier.testTag("news_modal_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh news",
                            tint = HordeColors.TextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    HordeIconButton(
                        tooltip = "Close news",
                        onClick = onDismiss,
                        modifier = Modifier.testTag("news_modal_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close news",
                            tint = HordeColors.TextMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
        footer = {
            HordeOutlinedButton(
                tooltip = "Close news",
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("news_modal_footer_close"),
            ) {
                Text(text = "Close", color = HordeColors.TextPrimary)
            }
        },
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            NewsSourceFilter.entries.forEach { filter ->
                val selected = selectedFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { selectedFilter = filter },
                    label = {
                        Text(
                            text = filter.label,
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = HordeColors.SubCardSurface,
                        labelColor = HordeColors.TextSecondary,
                        selectedContainerColor = HordeColors.TealContainer,
                        selectedLabelColor = HordeColors.TealSoft,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = HordeColors.BorderSubtle,
                        selectedBorderColor = HordeColors.TealPrimary.copy(alpha = 0.55f),
                    ),
                    modifier = Modifier.testTag(filter.testTag),
                )
            }
        }

        if (newsState.isLoading || newsState.isRefreshing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = HordeColors.TealPrimary,
                trackColor = HordeColors.ElevatedButton,
            )
        }

        if (newsState.sourceErrors.isNotEmpty()) {
            Surface(
                color = HordeColors.AmberZone.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, HordeColors.AmberZone.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("news_modal_source_error"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    newsState.sourceErrors.forEach { (source, message) ->
                        Text(
                            text = "Couldn't refresh ${source.displayLabel}: $message",
                            fontSize = 12.sp,
                            color = HordeColors.AmberText,
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = HordeColors.BorderSubtle)

        if (filteredItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp)
                    .testTag("news_modal_empty"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Campaign,
                    contentDescription = null,
                    tint = HordeColors.TextMuted,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = if (newsState.isLoading) {
                        "Loading announcements…"
                    } else if (selectedFilter == NewsSourceFilter.ALL) {
                        "No announcements available yet."
                    } else {
                        "No announcements from ${selectedFilter.label}."
                    },
                    fontSize = 13.sp,
                    color = HordeColors.TextMuted,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(
                    items = filteredItems,
                    key = { it.id },
                ) { item ->
                    NewsModalItemCard(
                        item = item,
                        onOpenUrl = { url -> openSafeNewsUrl(context, url, onError = onShowToast) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewsModalItemCard(
    item: NewsItem,
    onOpenUrl: (String) -> Unit,
) {
    val borderColor = if (item.importance == NewsImportance.CRISIS) {
        HordeColors.RoseZone.copy(alpha = 0.45f)
    } else {
        HordeColors.BorderSubtle
    }
    Surface(
        color = HordeColors.SubCardSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .semantics(mergeDescendants = false) {}
            .testTag("news_modal_item_${item.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NewsBadgeRow(item = item)
            Text(
                text = item.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
            )
            NewsMarkdownText(
                text = item.body,
                onOpenUrl = onOpenUrl,
            )
            if (item.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item.tags.forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(HordeColors.CardSurface)
                                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = tag,
                                fontSize = 10.sp,
                                color = HordeColors.TextMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            if (item.moreInfoUrls.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item.moreInfoUrls.forEachIndexed { idx, url ->
                        val hostLabel = remember(url, idx) {
                            url.toHttpUrlOrNull()?.host?.removePrefix("www.")?.takeIf { it.isNotBlank() }
                                ?: "Link ${idx + 1}"
                        }
                        HordeOutlinedButton(
                            tooltip = "Open $url",
                            onClick = { onOpenUrl(url) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("news_modal_link_${item.id}_$idx"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = HordeColors.TealSoft,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = hostLabel,
                                fontSize = 12.sp,
                                color = HordeColors.TealSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
