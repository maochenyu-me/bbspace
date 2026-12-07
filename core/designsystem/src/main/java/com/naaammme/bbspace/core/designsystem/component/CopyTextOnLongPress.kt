package com.naaammme.bbspace.core.designsystem.component

import android.widget.Toast
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString

// 二改：长按复制增强——优先呼出「选择复制」底栏（可复制全部/选择复制局部），替换原先直接复制全文的行为
// 上游合并注意：本文件签名保持不变（copyTextOnLongPress(text, label)），调用方无需改动；
// 若上游也改此函数为选择复制，冲突时优先保留本仓库实现（走 LocalTextSelectionController + TextSelectionSheet）

@Suppress("DEPRECATION")
@Composable
fun Modifier.copyTextOnLongPress(
    text: String,
    label: String
): Modifier = if (text.isBlank()) {
    this
} else {
    val controller = LocalTextSelectionController.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    pointerInput(text) {
        detectTapGestures(
            onLongPress = {
                if (controller != null) {
                    // 有全局选择宿主：呼出选择复制底栏，用户可选复制全部或拖动选区复制局部
                    controller.show(text, label)
                } else {
                    // 兜底：未挂 Host 时退回直接复制全文，保证功能不退化
                    clipboard.setText(AnnotatedString(text))
                    Toast.makeText(context, "已复制$label", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}
