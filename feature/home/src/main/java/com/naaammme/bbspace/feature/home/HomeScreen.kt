package com.naaammme.bbspace.feature.home

import android.content.res.Configuration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naaammme.bbspace.core.designsystem.component.AvatarImage
import com.naaammme.bbspace.core.designsystem.component.CollapsingTopBarScaffold
import com.naaammme.bbspace.core.designsystem.component.FilledTabRow
import com.naaammme.bbspace.core.navigation.LocalContentNavigator
import com.naaammme.bbspace.feature.home.article.HomeArticlePage
import com.naaammme.bbspace.feature.home.interest.InterestDialog
import com.naaammme.bbspace.feature.home.listen.ListenHomePage
import com.naaammme.bbspace.feature.home.live.HomeLivePage
import com.naaammme.bbspace.feature.home.popular.HomePopularPage
import com.naaammme.bbspace.feature.home.video.HomeVideoPage
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val homeProfileAvatarSize = 38.dp
private val homeProfileIconSize = 24.dp

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToSearch: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    profileAvatar: String? = null,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val navigator = LocalContentNavigator.current
    val state = viewModel.uiState.collectAsStateWithLifecycle().value
    // 二改新增：按横竖屏读取首页推荐网格列数设置
    val feedGridColumnsPortrait by viewModel.feedGridColumnsPortrait.collectAsStateWithLifecycle()
    val feedGridColumnsLandscape by viewModel.feedGridColumnsLandscape.collectAsStateWithLifecycle()
    // 二改新增：首页 tab 列表按设置动态生成，推荐固定显示
    val homeTabs by viewModel.homeTabs.collectAsStateWithLifecycle()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val feedGridColumns = if (isLandscape) feedGridColumnsLandscape else feedGridColumnsPortrait
    LaunchedEffect(Unit) {
        viewModel.refreshPageAction()
    }
    // 二改新增：默认定位到「推荐」tab；tab 列表变化时用 key() 重建 pager，避免索引越界
    val initialPage = homeTabs.indexOf(HomeTab.RECOMMEND).coerceAtLeast(0)
    androidx.compose.runtime.key(homeTabs) {
        val pagerState = rememberPagerState(
            initialPage = initialPage,
            pageCount = { homeTabs.size }
        )
        HomePagerContent(
            pagerState = pagerState,
            homeTabs = homeTabs,
            state = state,
            feedGridColumns = feedGridColumns,
            onNavigateToSearch = onNavigateToSearch,
            onNavigateToProfile = onNavigateToProfile,
            profileAvatar = profileAvatar,
            viewModel = viewModel
        )
    }

    state.interestChoose?.let { interestChoose ->
        InterestDialog(
            data = interestChoose,
            onDismiss = viewModel::dismissInterest,
            onConfirm = { id, result, posIds -> viewModel.submitInterest(id, result, posIds) }
        )
    }
}

// 二改新增：HomeScreen 的 pager 内容，隔离 pagerState 便于 tab 列表变化时按 key 重建
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun HomePagerContent(
    pagerState: androidx.compose.foundation.pager.PagerState,
    homeTabs: List<HomeTab>,
    state: HomeUiState,
    feedGridColumns: Int,
    onNavigateToSearch: () -> Unit,
    onNavigateToProfile: () -> Unit,
    profileAvatar: String?,
    viewModel: HomeViewModel
) {
    val navigator = LocalContentNavigator.current
    val scope = rememberCoroutineScope()

    CollapsingTopBarScaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = { scrollBehavior ->
            HomeTopBar(
                scrollBehavior = scrollBehavior,
                tabs = homeTabs,
                selectedIndex = pagerState.currentPage,
                onNavigateToSearch = onNavigateToSearch,
                onNavigateToProfile = onNavigateToProfile,
                profileAvatar = profileAvatar,
                onSelectTab = { page ->
                    scope.launch { pagerState.animateScrollToPage(page) }
                }
            )
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            val isActive = pagerState.currentPage == page
            when (homeTabs.getOrNull(page)) {
                HomeTab.LISTEN -> ListenHomePage(
                    isActive = isActive,
                    columns = feedGridColumns,
                    onItemClick = navigator::openListen
                )

                HomeTab.RECOMMEND -> HomeVideoPage(
                    items = state.items,
                    isRefreshing = state.isRefreshing,
                    isLoadingMore = state.isLoadingMore,
                    hasMore = state.hasMore,
                    errorMessage = state.errorMessage,
                    toastMessage = state.toastMessage,
                    dislikedReasons = state.dislikedReasons,
                    columns = feedGridColumns,
                    onRefresh = viewModel::refresh,
                    onLoadMore = viewModel::loadMore,
                    onDislike = viewModel::submitDislike,
                    onCancelDislike = viewModel::cancelDislike,
                    onToastShown = viewModel::consumeToast
                )

                HomeTab.POPULAR -> HomePopularPage(
                    isActive = isActive,
                    columns = feedGridColumns
                )

                HomeTab.LIVE -> HomeLivePage(
                    isActive = isActive,
                    columns = feedGridColumns
                )

                HomeTab.ARTICLE -> HomeArticlePage(
                    isActive = isActive,
                    columns = feedGridColumns
                )

                else -> {}
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(
    scrollBehavior: TopAppBarScrollBehavior,
    // 二改新增：tab 标签列表由设置驱动
    tabs: List<HomeTab>,
    selectedIndex: Int,
    onNavigateToSearch: () -> Unit,
    onNavigateToProfile: () -> Unit,
    profileAvatar: String?,
    onSelectTab: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val heightPx = placeable.height.toFloat()
                val state = scrollBehavior.state
                val limit = -heightPx
                if (state.heightOffsetLimit != limit) state.heightOffsetLimit = limit
                val offsetY = state.heightOffset.roundToInt()
                val layoutHeight = (placeable.height + offsetY).coerceAtLeast(0)
                layout(placeable.width, layoutHeight) {
                    placeable.placeRelative(0, offsetY)
                }
            }
            .padding(top = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Card(
                onClick = onNavigateToSearch,
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(
                    MaterialTheme.colorScheme.surface
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "搜索",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onNavigateToProfile) {
                AvatarImage(
                    url = profileAvatar,
                    contentDescription = "我的",
                    modifier = Modifier.size(homeProfileAvatarSize),
                    fallbackContent = {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "我的",
                            modifier = Modifier.size(homeProfileIconSize),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
        }
        // 二改新增：tab 标签由 tabs 列表映射，推荐固定显示
        FilledTabRow(
            tabs = tabs.map(HomeTab::label),
            selectedIndex = selectedIndex,
            onSelect = onSelectTab,
            modifier = Modifier
        )
    }
}
