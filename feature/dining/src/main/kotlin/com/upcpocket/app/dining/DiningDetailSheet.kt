package com.upcpocket.app.dining

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.upcpocket.app.ui.components.CampusFilterChip
import com.upcpocket.app.ui.components.GlassCard
import com.upcpocket.app.ui.components.GlassModalBottomSheet
import com.upcpocket.app.ui.components.GlassOutlinedTextField
import com.upcpocket.app.ui.icons.CampusIcons
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun DiningRemoteImage(
    relativePath: String,
    imageLoader: DiningImageLoader,
    maxEdgePx: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, relativePath, maxEdgePx) {
        value = if (relativePath.isBlank()) null else imageLoader.load(relativePath, maxEdgePx)
    }
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = CampusIcons.Outlined.Utensils,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DiningStallDetailDialog(
    stall: DiningStall,
    stalls: List<DiningStall> = listOf(stall),
    detail: DiningStallDetail?,
    detailLoading: Boolean,
    reviews: List<DiningReview>,
    reviewsLoading: Boolean,
    hasMoreReviews: Boolean,
    reviewSort: DiningReviewSort,
    isFavorite: Boolean,
    favoriteIds: Set<String> = if (isFavorite) setOf(stall.id) else emptySet(),
    currentUser: DiningUser?,
    imageLoader: DiningImageLoader,
    onDismiss: () -> Unit,
    onSelectStall: (String) -> Unit = {},
    onPrevStall: (() -> Unit)? = null,
    onNextStall: (() -> Unit)? = null,
    onToggleFavorite: (String) -> Unit,
    onSortChange: (DiningReviewSort) -> Unit,
    onLoadMoreReviews: () -> Unit,
    onWriteReview: () -> Unit,
    onEditReview: (DiningReview) -> Unit,
    onDeleteReview: (DiningReview) -> Unit,
    onToggleLike: (DiningReview) -> Unit,
    onReportReview: (DiningReview, DiningReportReason, String) -> Unit,
) {
    var previewPhotoUrl by remember { mutableStateOf<String?>(null) }
    var reportingReview by remember { mutableStateOf<DiningReview?>(null) }
    var deletingReview by remember { mutableStateOf<DiningReview?>(null) }

    val pagerStalls = remember(stalls, stall.id) {
        if (stalls.any { it.id == stall.id }) stalls else listOf(stall)
    }
    val initialPage = remember(pagerStalls, stall.id) {
        pagerStalls.indexOfFirst { it.id == stall.id }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { pagerStalls.size })
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scope = rememberCoroutineScope()

    // Sync external active stall changes (e.g. jump from account reviews) into pager.
    LaunchedEffect(stall.id, pagerStalls) {
        val target = pagerStalls.indexOfFirst { it.id == stall.id }
        if (target >= 0 && target != pagerState.currentPage && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(target)
        }
    }

    // Sync horizontal swipe gestures back to DiningService without resetting sheet detent.
    LaunchedEffect(pagerState.settledPage, pagerStalls) {
        val settled = pagerStalls.getOrNull(pagerState.settledPage) ?: return@LaunchedEffect
        if (settled.id != stall.id) {
            onSelectStall(settled.id)
        }
    }

    val currentPageStall = pagerStalls.getOrNull(pagerState.currentPage) ?: stall
    val currentAccent = categoryAccentColor(currentPageStall.category)
    val isExpanded = sheetState.targetValue == SheetValue.Expanded || sheetState.currentValue == SheetValue.Expanded
    val currentFav = currentPageStall.id in favoriteIds || (currentPageStall.id == stall.id && isFavorite)

    val toggleSheetExpand: () -> Unit = {
        scope.launch {
            if (isExpanded) sheetState.partialExpand() else sheetState.expand()
        }
    }

    GlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        skipPartiallyExpanded = false,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f),
        ) {
            // Apple-style compact grab header: tap title area to toggle mid <-> full height.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = toggleSheetExpand)
                    .padding(start = 18.dp, end = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = currentPageStall.code,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .background(currentAccent, RoundedCornerShape(999.dp))
                                .padding(horizontal = 9.dp, vertical = 2.dp),
                        )
                        Text(
                            text = currentPageStall.zone.ifBlank { diningCategoryLabel(currentPageStall.category) },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainerHighest,
                                    RoundedCornerShape(999.dp),
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (pagerStalls.size > 1) {
                            Text(
                                text = "${pagerState.currentPage + 1}/${pagerStalls.size} · 左右滑切窗",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                maxLines = 1,
                            )
                        }
                    }
                    Text(
                        text = currentPageStall.fullName.ifBlank { currentPageStall.shortName },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        onClick = toggleSheetExpand,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                                contentDescription = if (isExpanded) "收起到半屏" else "展开全屏",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    FavoriteStarButton(
                        isFavorite = currentFav,
                        onClick = { onToggleFavorite(currentPageStall.id) },
                    )
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                key = { pagerStalls[it].id },
            ) { page ->
                val pageStall = pagerStalls[page]
                val isCurrentLoaded = pageStall.id == stall.id
                val pageDetail = if (isCurrentLoaded) detail else null
                val pageDetailLoading = isCurrentLoaded && detailLoading
                val pageReviews = if (isCurrentLoaded) reviews else emptyList()
                val pageReviewsLoading = isCurrentLoaded && reviewsLoading
                val pageHasMore = isCurrentLoaded && hasMoreReviews

                val coverUrl = pageDetail?.coverPhotoUrl?.ifBlank { pageStall.coverPhotoUrl } ?: pageStall.coverPhotoUrl
                val fullName = pageDetail?.fullName?.ifBlank { pageStall.fullName.ifBlank { pageStall.shortName } }
                    ?: pageStall.fullName.ifBlank { pageStall.shortName }
                val dishes = pageDetail?.dishes?.ifEmpty { pageStall.dishes } ?: pageStall.dishes
                val avgScore = pageDetail?.avgScore ?: pageStall.avgScore
                val avgTaste = pageDetail?.avgTaste ?: pageStall.avgTaste
                val avgValue = pageDetail?.avgValue ?: pageStall.avgValue
                val avgSpeed = pageDetail?.avgSpeed ?: pageStall.avgSpeed
                val reviewCount = pageDetail?.reviewCount ?: pageStall.reviewCount
                val summary = pageDetail?.summary?.ifBlank { pageStall.summary } ?: pageStall.summary
                val myActiveReview = pageReviews.firstOrNull { it.isMine }
                val prevStall = pagerStalls.getOrNull(page - 1)
                val nextStall = pagerStalls.getOrNull(page + 1)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Apple-style 3-column summary stats row.
                    item(key = "stats_${pageStall.id}", contentType = "stats") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (avgScore != null && reviewCount > 0) {
                                            String.format(Locale.US, "%.1f ★", avgScore)
                                        } else {
                                            "暂无评分"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (reviewCount > 0) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = if (reviewCount > 0) "$reviewCount 条食评" else "期待首评",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                VerticalDivider(modifier = Modifier.height(26.dp))
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (pageStall.refPrice > 0) "¥${pageStall.refPrice}" else "—",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "学生人均",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                VerticalDivider(modifier = Modifier.height(26.dp))
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = when (pageStall.category.uppercase()) {
                                            "EMPTY" -> "暂空"
                                            "CLOSED" -> "暂闭"
                                            else -> "营业中"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = categoryAccentColor(pageStall.category),
                                    )
                                    Text(
                                        text = diningCategoryLabel(pageStall.category),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // 16:10 hero cover photo with frosted caption pill.
                    item(key = "cover_${pageStall.id}", contentType = "cover") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(enabled = coverUrl.isNotBlank()) { previewPhotoUrl = coverUrl },
                        ) {
                            DiningRemoteImage(
                                relativePath = coverUrl,
                                imageLoader = imageLoader,
                                maxEdgePx = 1080,
                                contentDescription = fullName,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Text(
                                text = "现场实拍 · ${pageStall.code}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                                    .background(Color.Black.copy(alpha = 0.56f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    if (summary.isNotBlank() || pageDetailLoading) {
                        item(key = "info_${pageStall.id}", contentType = "info") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (summary.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = summary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        )
                                    }
                                }
                                if (pageDetailLoading) {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }

                    // Quick expand hint button when in half-screen detent.
                    if (!isExpanded) {
                        item(key = "expand_cta_${pageStall.id}", contentType = "expand_cta") {
                            Surface(
                                onClick = toggleSheetExpand,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "上拉或点击展开全屏 · 查看完整菜单与同学评价 ⌃",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    // Reference menu list.
                    if (dishes.isNotEmpty()) {
                        item(key = "dishes_${pageStall.id}", contentType = "dishes") {
                            GlassCard(Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        "招牌菜品与参考价",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    dishes.forEachIndexed { idx, d ->
                                        if (idx > 0) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    d.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                                if (d.note.isNotBlank()) {
                                                    Text(
                                                        d.note,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            if (d.priceText.isNotBlank()) {
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    d.priceText,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Multi-dimension score bars + Write review CTA.
                    item(key = "scores_${pageStall.id}", contentType = "scores") {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text(
                                            text = "多维评分",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = if (reviewCount > 0) "共 $reviewCount 条真实同学评价" else "欢迎写下第一条真实评价",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Button(onClick = {
                                        if (myActiveReview != null) onEditReview(myActiveReview) else onWriteReview()
                                    }) {
                                        Text(
                                            when {
                                                currentUser == null -> "登录后评价"
                                                myActiveReview != null -> "编辑我的评价"
                                                else -> "写评价"
                                            },
                                        )
                                    }
                                }
                                if (reviewCount > 0) {
                                    HorizontalDivider()
                                    DimensionBar("口味口碑", avgTaste)
                                    DimensionBar("性价比", avgValue)
                                    DimensionBar("出餐速度", avgSpeed)
                                }
                            }
                        }
                    }

                    item(key = "review_header_${pageStall.id}", contentType = "review_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("同学食评", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DiningReviewSort.entries.forEach { s ->
                                    CampusFilterChip(
                                        selected = reviewSort == s,
                                        onClick = { onSortChange(s) },
                                        label = { Text(s.label) },
                                    )
                                }
                            }
                        }
                    }

                    if (!isCurrentLoaded) {
                        item(key = "reviews_sync_${pageStall.id}", contentType = "loading") {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            }
                        }
                    } else if (pageReviews.isEmpty() && !pageReviewsLoading) {
                        item(key = "reviews_empty_${pageStall.id}", contentType = "empty") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "还没有已发布的评价，来分享第一份真实体验吧。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        items(
                            items = pageReviews,
                            key = { it.id },
                            contentType = { "review" },
                        ) { review ->
                            ReviewCard(
                                review = review,
                                imageLoader = imageLoader,
                                onImageClick = { previewPhotoUrl = it },
                                onToggleLike = { onToggleLike(review) },
                                onEdit = { onEditReview(review) },
                                onDelete = { deletingReview = review },
                                onReport = { reportingReview = review },
                            )
                        }
                    }

                    if (pageReviewsLoading) {
                        item(key = "reviews_loading_${pageStall.id}", contentType = "loading") {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            }
                        }
                    } else if (pageHasMore) {
                        item(key = "reviews_more_${pageStall.id}", contentType = "more") {
                            OutlinedButton(
                                onClick = onLoadMoreReviews,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("加载更多评价")
                            }
                        }
                    }

                    // Bottom adjacent stall switch buttons (smoothly animate pager without collapsing sheet).
                    if (prevStall != null || nextStall != null) {
                        item(key = "nav_row_${pageStall.id}", contentType = "nav_row") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (prevStall != null) {
                                    Surface(
                                        onClick = {
                                            scope.launch { pagerState.animateScrollToPage(page - 1) }
                                            onPrevStall?.invoke()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f).height(42.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "← ${prevStall.code} ${prevStall.shortName}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                if (nextStall != null) {
                                    Surface(
                                        onClick = {
                                            scope.launch { pagerState.animateScrollToPage(page + 1) }
                                            onNextStall?.invoke()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f).height(42.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "${nextStall.code} ${nextStall.shortName} →",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "spacer_${pageStall.id}", contentType = "spacer") {
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    previewPhotoUrl?.let { url ->
        FullscreenImageDialog(
            relativePath = url,
            imageLoader = imageLoader,
            onDismiss = { previewPhotoUrl = null },
        )
    }

    reportingReview?.let { target ->
        ReportReviewDialog(
            onDismiss = { reportingReview = null },
            onSubmit = { reason, note ->
                reportingReview = null
                onReportReview(target, reason, note)
            },
        )
    }

    deletingReview?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingReview = null },
            title = { Text("删除这条评价？") },
            text = { Text("删除后评价与图片会立即撤下，之后仍可重新评价该档口。") },
            confirmButton = {
                TextButton(onClick = {
                    deletingReview = null
                    onDeleteReview(target)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingReview = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun DimensionBar(label: String, value: Double?) {
    val ratio = ((value ?: 0.0) / 5.0).toFloat().coerceIn(0f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(64.dp),
        )
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(CircleShape),
        )
        Text(
            text = value?.let { String.format(Locale.US, "%.1f", it) } ?: "-",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(28.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewCard(
    review: DiningReview,
    imageLoader: DiningImageLoader,
    onImageClick: (String) -> Unit,
    onToggleLike: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = review.authorNickname.ifBlank { "校园食客" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = String.format(Locale.US, "★ %.1f", review.overallScore),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFD97706),
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = buildString {
                    append("口味 ${review.tasteScore} · 性价比 ${review.valueScore} · 速度 ${review.speedScore}")
                    if (review.spentYuan != null) append(" · 人均 ¥${review.spentYuan}")
                    if (review.recommendedDish.isNotBlank()) append(" · 推荐 ${review.recommendedDish}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = review.content, style = MaterialTheme.typography.bodyMedium)
            if (review.images.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    review.images.forEach { img ->
                        DiningRemoteImage(
                            relativePath = img.thumbUrl,
                            imageLoader = imageLoader,
                            maxEdgePx = 420,
                            contentDescription = "评价实拍图",
                            modifier = Modifier
                                .size(86.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onImageClick(img.fullUrl) },
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onToggleLike)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (review.likedByMe) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "点赞",
                        tint = if (review.likedByMe) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (review.likeCount > 0) "${review.likeCount}" else "有用",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (review.likedByMe) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (review.isMine) {
                        TextButton(onClick = onEdit) { Text("编辑") }
                        TextButton(onClick = onDelete) { Text("删除", color = MaterialTheme.colorScheme.error) }
                    } else {
                        TextButton(onClick = onReport) { Text("举报") }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenImageDialog(
    relativePath: String,
    imageLoader: DiningImageLoader,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(onClick = onDismiss)
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center,
        ) {
            DiningRemoteImage(
                relativePath = relativePath,
                imageLoader = imageLoader,
                maxEdgePx = 1440,
                contentDescription = "放大图片",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().background(Color.Black),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            ) {
                Icon(CampusIcons.Filled.Close, contentDescription = "关闭预览", tint = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportReviewDialog(
    onDismiss: () -> Unit,
    onSubmit: (DiningReportReason, String) -> Unit,
) {
    var reason by remember { mutableStateOf(DiningReportReason.SPAM) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("举报评价") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DiningReportReason.entries.forEach { r ->
                        CampusFilterChip(
                            selected = reason == r,
                            onClick = { reason = r },
                            label = { Text(r.label) },
                        )
                    }
                }
                GlassOutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 200) note = it },
                    label = { Text("补充说明（选填）") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(reason, note) }) { Text("提交举报") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
