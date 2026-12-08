package com.naaammme.bbspace.feature.settings.homeTab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naaammme.bbspace.core.designsystem.component.SettingsPageScaffold
import com.naaammme.bbspace.core.designsystem.component.bindSetting
import com.naaammme.bbspace.core.settings.FeedPrefs
import com.naaammme.bbspace.core.settings.Setting

// 二改新增：首页 Tab 设置页，支持显隐开关与上下移排序；推荐不可隐藏但可移动
@Composable
fun HomeTabSettingsScreen(
    onBack: () -> Unit,
    viewModel: HomeTabSettingsViewModel = hiltViewModel()
) {
    val prefs = viewModel.feedPrefs
    val tabOrder by viewModel.tabOrder.collectAsStateWithLifecycle()

    SettingsPageScaffold(title = "首页 Tab", onBack = onBack) {
        item(key = "home_tab_hint") {
            Text(
                text = "开关控制 tab 显示，箭头调整顺序；推荐固定显示不可隐藏",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // 按 tabOrder 渲染每行，含显隐开关与上下移按钮
        items(tabOrder.size, key = { tabOrder[it] }) { index ->
            val name = tabOrder[index]
            HomeTabRow(
                name = name,
                setting = tabSetting(prefs, name),
                canMoveUp = index > 0,
                canMoveDown = index < tabOrder.size - 1,
                onToggle = viewModel::updateVisibility,
                onMoveUp = { viewModel.moveUp(name) },
                onMoveDown = { viewModel.moveDown(name) }
            )
        }
    }
}

// 二改新增：按 tab name 取对应显隐 Setting；推荐恒为显示（锁定开关）
private fun tabSetting(prefs: FeedPrefs, name: String): Setting<Boolean> = when (name) {
    "LISTEN" -> prefs.homeTabListen
    "RECOMMEND" -> prefs.homeTabRecommend
    "POPULAR" -> prefs.homeTabPopular
    "LIVE" -> prefs.homeTabLive
    "ARTICLE" -> prefs.homeTabArticle
    else -> prefs.homeTabRecommend
}

// 二改新增：tab 名到中文标签映射（设置页不依赖 feature:home，本地映射）
private fun tabLabel(name: String): String = when (name) {
    "LISTEN" -> "FM"
    "RECOMMEND" -> "推荐"
    "POPULAR" -> "热门"
    "LIVE" -> "直播"
    "ARTICLE" -> "专栏"
    else -> name
}

// 二改新增：单个 tab 行卡片，左侧标签+显隐开关，右侧上下移箭头
@Composable
private fun HomeTabRow(
    name: String,
    setting: Setting<Boolean>,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: (String, Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val isFixed = name == "RECOMMEND"
    val (checked, _) = setting.flow.bindSetting(setting.current) { next ->
        if (!isFixed) onToggle(name, next)
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(tabLabel(name), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (isFixed) "固定显示，不可隐藏" else "点击开关显示或隐藏",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = { next -> if (!isFixed) onToggle(name, next) },
                enabled = !isFixed
            )
            // 上移按钮：首位禁用
            IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "上移",
                    modifier = Modifier.size(24.dp)
                )
            }
            // 下移按钮：末位禁用
            IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "下移",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
