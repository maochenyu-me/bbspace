package com.naaammme.bbspace.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

// 二改新增：全局文字选择控制器，参照 BiliPai 的 ProvideAppTextSelectionHost 模式
// 在应用顶层提供一次 Host，任意位置的 copyTextOnLongPress 都能通过 CompositionLocal 呼出选择底栏
// 上游合并注意：本文件为二改独有；若上游也做选择复制功能，冲突时优先保留本仓库实现

/** 文字选择请求：待选全文 + 标题（用于弹窗标题/分享标题） */
data class TextSelectionRequest(
    val text: String,
    val title: String?
)

/** 文字选择控制器接口：供 copyTextOnLongPress 呼出/关闭底栏 */
interface TextSelectionController {
    val activeRequest: TextSelectionRequest?
    fun show(text: String, title: String?)
    fun dismiss()
}

/** 默认实现：用一个 mutableStateOf 驱动底栏显隐 */
internal class DefaultTextSelectionController : TextSelectionController {
    override var activeRequest by mutableStateOf<TextSelectionRequest?>(null)
        private set

    override fun show(text: String, title: String?) {
        // 空白文本不呼出底栏
        if (text.isNotBlank()) {
            activeRequest = TextSelectionRequest(text = text, title = title)
        }
    }

    override fun dismiss() {
        activeRequest = null
    }
}

/** CompositionLocal：跨模块访问选择控制器，默认 null（未挂 Host 时 copyTextOnLongPress 退回直接复制） */
val LocalTextSelectionController = staticCompositionLocalOf<TextSelectionController?> { null }

/**
 * 顶层文字选择宿主：在应用根布局包一次，内部渲染呼出的选择底栏。
 * 用法：ProvideTextSelectionHost { AppNavHost() }
 */
@Composable
fun ProvideTextSelectionHost(content: @Composable () -> Unit) {
    val controller = remember { DefaultTextSelectionController() }
    androidx.compose.runtime.CompositionLocalProvider(LocalTextSelectionController provides controller) {
        content()
        // 有请求时叠加渲染选择底栏
        controller.activeRequest?.let { request ->
            TextSelectionSheet(
                text = request.text,
                title = request.title,
                onDismiss = { controller.dismiss() }
            )
        }
    }
}
