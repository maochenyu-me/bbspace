package com.naaammme.bbspace.core.designsystem.component

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow

// 二改：长按复制统一到底栏——SelectableText 原先走自绘拖选（无"复制全部"），现改为呼出全局「选择复制」底栏
// 保留原有 API（text/style/color/maxLines/overflow），调用方（动态详情页、空间页、更新弹窗）零改动
// 上游合并注意：本文件内部实现为二改改动，若上游也改 SelectableText 为选择复制，冲突时优先保留本仓库实现

@Composable
fun SelectableText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    val controller = LocalTextSelectionController.current
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
        onTextLayout = onTextLayout,
        modifier = modifier.pointerInput(text) {
            detectTapGestures(
                onLongPress = {
                    // 呼出全局选择复制底栏，与 copyTextOnLongPress 行为一致
                    controller?.show(text, "文本")
                }
            )
        }
    )
}
