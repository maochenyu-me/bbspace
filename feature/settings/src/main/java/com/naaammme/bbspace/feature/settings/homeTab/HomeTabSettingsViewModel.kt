package com.naaammme.bbspace.feature.settings.homeTab

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.naaammme.bbspace.core.settings.FeedPrefs
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// 二改新增：首页 Tab 设置 ViewModel，管理各 tab 显隐开关与顺序
@HiltViewModel
class HomeTabSettingsViewModel @Inject constructor(
    internal val feedPrefs: FeedPrefs
) : ViewModel() {

    // 二改新增：tab 顺序状态（包含全部 5 个 tab，按 homeTabOrder 排列）
    private val defaultOrder = listOf("LISTEN", "RECOMMEND", "POPULAR", "LIVE", "ARTICLE")
    private val _tabOrder = MutableStateFlow(defaultOrder)
    val tabOrder: StateFlow<List<String>> = _tabOrder.asStateFlow()

    init {
        viewModelScope.launch {
            // 从持久化字符串解析顺序，缺失项按默认顺序补齐
            val stored = feedPrefs.homeTabOrder.get()
            val names = stored.split(",").map { it.trim() }
            _tabOrder.value = names.filter { it in defaultOrder } +
                defaultOrder.filter { it !in names }
        }
    }

    // 显隐开关切换（按 tab name 分发）
    fun updateVisibility(name: String, enabled: Boolean) {
        viewModelScope.launch {
            when (name) {
                "LISTEN" -> feedPrefs.homeTabListen.set(enabled)
                "POPULAR" -> feedPrefs.homeTabPopular.set(enabled)
                "LIVE" -> feedPrefs.homeTabLive.set(enabled)
                "ARTICLE" -> feedPrefs.homeTabArticle.set(enabled)
                // RECOMMEND 固定显示，忽略关闭请求
            }
        }
    }

    // 二改新增：将 tab 上移一位（index-1），更新顺序状态并持久化
    fun moveUp(name: String) {
        val current = _tabOrder.value.toMutableList()
        val index = current.indexOf(name)
        if (index <= 0) return
        current[index] = current[index - 1]
        current[index - 1] = name
        _tabOrder.value = current
        persistOrder(current)
    }

    // 二改新增：将 tab 下移一位（index+1），更新顺序状态并持久化
    fun moveDown(name: String) {
        val current = _tabOrder.value.toMutableList()
        val index = current.indexOf(name)
        if (index < 0 || index >= current.size - 1) return
        current[index] = current[index + 1]
        current[index + 1] = name
        _tabOrder.value = current
        persistOrder(current)
    }

    // 二改新增：将顺序列表以逗号分隔字符串写入 FeedPrefs.homeTabOrder
    private fun persistOrder(order: List<String>) {
        viewModelScope.launch {
            feedPrefs.homeTabOrder.set(order.joinToString(","))
        }
    }
}
