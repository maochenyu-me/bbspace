package com.naaammme.bbspace.feature.search.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.naaammme.bbspace.feature.search.SearchScreen
import com.naaammme.bbspace.feature.search.hot.navigateToHotSearchRanking

const val SEARCH_ROUTE = "search"
const val SEARCH_KEYWORD_ARG = "keyword"
private const val SEARCH_WITH_KEYWORD_ROUTE = "$SEARCH_ROUTE?$SEARCH_KEYWORD_ARG={$SEARCH_KEYWORD_ARG}"

fun NavController.navigateToSearch() {
    navigate(SEARCH_ROUTE)
}

// 二改：带关键词进入搜索页，自动触发该词搜索
fun NavController.navigateToSearchWithKeyword(keyword: String) {
    navigate("$SEARCH_ROUTE?$SEARCH_KEYWORD_ARG=${android.net.Uri.encode(keyword)}")
}

fun NavGraphBuilder.searchScreen(
    onBack: () -> Unit,
    // 二改：热搜完整榜单入口
    onOpenRanking: () -> Unit = {}
) {
    composable(SEARCH_WITH_KEYWORD_ROUTE, arguments = listOf(
        androidx.navigation.navArgument(SEARCH_KEYWORD_ARG) {
            type = androidx.navigation.NavType.StringType
            defaultValue = ""
        }
    )) { entry ->
        val initialKeyword = entry.arguments?.getString(SEARCH_KEYWORD_ARG).orEmpty()
        SearchScreen(
            onBack = onBack,
            onOpenRanking = onOpenRanking,
            initialKeyword = initialKeyword
        )
    }
}
