package com.naaammme.bbspace.feature.home

// 二改新增：首页 tab 类型定义
// 推荐固定显示，其余可按设置开关控制显隐
enum class HomeTab(val label: String, val isFixed: Boolean = false) {
    LISTEN("FM"),
    RECOMMEND("推荐", isFixed = true),
    POPULAR("热门"),
    LIVE("直播"),
    ARTICLE("专栏")
}
