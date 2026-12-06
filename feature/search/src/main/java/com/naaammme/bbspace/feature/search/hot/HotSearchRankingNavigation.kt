package com.naaammme.bbspace.feature.search.hot

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable

const val HOT_SEARCH_RANKING_ROUTE = "hot_search_ranking"

fun NavController.navigateToHotSearchRanking() {
    navigate(HOT_SEARCH_RANKING_ROUTE)
}

fun NavGraphBuilder.hotSearchRankingScreen(
    onBack: () -> Unit,
    onSearch: (String) -> Unit = {}
) {
    composable(HOT_SEARCH_RANKING_ROUTE) {
        HotSearchRankingScreen(
            onBack = onBack,
            onSearch = onSearch
        )
    }
}
