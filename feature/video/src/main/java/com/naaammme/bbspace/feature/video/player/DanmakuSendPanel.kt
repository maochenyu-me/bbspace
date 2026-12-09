package com.naaammme.bbspace.feature.video.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.TextFormat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.naaammme.bbspace.core.video.DanmakuSendRepository

// 二改新增：弹幕颜色选项
private data class DanmakuColorOption(val value: Int, val label: String)

private val danmakuColors = listOf(
    DanmakuColorOption(0xFFFFFF, "白色"),
    DanmakuColorOption(0xFE0302, "红色"),
    DanmakuColorOption(0xFF7204, "橙色"),
    DanmakuColorOption(0xFFAA02, "金色"),
    DanmakuColorOption(0xFFD302, "黄色"),
    DanmakuColorOption(0xA0EE00, "黄绿"),
    DanmakuColorOption(0x00CD00, "绿色"),
    DanmakuColorOption(0x019899, "青色"),
    DanmakuColorOption(0x4266BE, "蓝色"),
    DanmakuColorOption(0x89D5FF, "天蓝"),
    DanmakuColorOption(0xCC0273, "紫色"),
    DanmakuColorOption(0x222222, "黑色"),
)

private data class DanmakuModeOption(val value: Int, val label: String)

private val danmakuModes = listOf(
    DanmakuModeOption(DanmakuSendRepository.MODE_ROLLING, "滚动"),
    DanmakuModeOption(DanmakuSendRepository.MODE_TOP, "置顶"),
    DanmakuModeOption(DanmakuSendRepository.MODE_BOTTOM, "置底"),
)

private data class DanmakuFontSizeOption(val value: Int, val label: String)

private val danmakuFontSizes = listOf(
    DanmakuFontSizeOption(18, "小"),
    DanmakuFontSizeOption(25, "标准"),
)

/**
 * 弹幕发送底部面板
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DanmakuSendPanel(
    isVisible: Boolean,
    isSending: Boolean,
    isLoggedIn: Boolean,
    onDismiss: () -> Unit,
    onSend: (message: String, color: Int, mode: Int, fontSize: Int, attentionCommand: Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    if (!isVisible) return

    var text by rememberSaveable { mutableStateOf("") }
    var selectedColor by rememberSaveable { mutableIntStateOf(DanmakuSendRepository.DEFAULT_COLOR) }
    var selectedMode by rememberSaveable { mutableIntStateOf(DanmakuSendRepository.MODE_ROLLING) }
    var selectedFontSize by rememberSaveable { mutableIntStateOf(DanmakuSendRepository.DEFAULT_FONT_SIZE) }
    var showSettings by rememberSaveable { mutableStateOf(true) }
    var showAdvanced by rememberSaveable { mutableStateOf(false) }
    var attentionCommand by rememberSaveable { mutableStateOf(false) }

    val sendMessage = {
        if (text.isNotBlank() && !isSending) {
            onSend(text.trim(), selectedColor, selectedMode, selectedFontSize, attentionCommand)
            text = ""
            keyboardController?.hide()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // 二改：避开挖孔屏左右切口的水平安全区，防止字体大小等文字被圆孔遮挡
                // 只处理 displayCutout（左右），底部仍由 navigationBarsPadding 处理，避免双重 padding
                .windowInsetsPadding(WindowInsets.displayCutout)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 输入栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = { showSettings = !showSettings }) {
                    Icon(
                        imageVector = Icons.Outlined.TextFormat,
                        contentDescription = "弹幕样式",
                        tint = if (showSettings) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = { if (it.length <= DanmakuSendRepository.MAX_LENGTH) text = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        enabled = !isSending,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendMessage() }),
                        decorationBox = { innerTextField ->
                            Box {
                                if (text.isEmpty()) {
                                    Text(
                                        text = if (isLoggedIn) "发个友善的弹幕见证当下" else "登录后发送弹幕",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }

                if (text.isNotEmpty()) {
                    IconButton(
                        onClick = { text = "" },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "清空",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(onClick = { sendMessage() }, enabled = text.isNotBlank() && !isSending) {
                    if (isSending) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "发送弹幕",
                            tint = if (text.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 样式设置面板
            if (showSettings) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // 字体大小
                    OptionRow(label = "字体大小") {
                        danmakuFontSizes.forEach { option ->
                            OptionChip(
                                label = option.label,
                                selected = selectedFontSize == option.value,
                                onClick = { selectedFontSize = option.value }
                            )
                        }
                    }

                    // 弹幕位置
                    OptionRow(label = "弹幕位置") {
                        danmakuModes.forEach { option ->
                            OptionChip(
                                label = option.label,
                                selected = selectedMode == option.value,
                                onClick = { selectedMode = option.value }
                            )
                        }
                    }

                    // 弹幕颜色
                    OptionRow(label = "弹幕颜色") {
                        ColorSwatchRow(
                            selectedColor = selectedColor,
                            onColorSelected = { selectedColor = it }
                        )
                    }

                    // 更多发送选项
                    TextButton(onClick = { showAdvanced = !showAdvanced }) {
                        Text(
                            if (showAdvanced) "收起发送选项" else "更多发送选项",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    if (showAdvanced) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (attentionCommand) MaterialTheme.colorScheme.primary
                                        else Color.Transparent
                                    )
                                    .border(
                                        width = 2.dp,
                                        color = if (attentionCommand) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    .clickable(role = Role.Checkbox) {
                                        attentionCommand = !attentionCommand
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (attentionCommand) {
                                    Icon(
                                        Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(
                                text = "内嵌关注按钮",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .padding(start = 10.dp)
                                    .clickable { attentionCommand = !attentionCommand }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionRow(
    label: String,
    content: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(end = 8.dp)
        )
        content()
    }
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ColorSwatchRow(
    selectedColor: Int,
    onColorSelected: (Int) -> Unit
) {
    // 二改：单行横向滚动，色块多时不换行不裁切
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        danmakuColors.forEach { option ->
            ColorSwatchItem(
                colorInt = option.value,
                label = option.label,
                selected = selectedColor == option.value,
                onClick = { onColorSelected(option.value) }
            )
        }
    }
}

@Composable
private fun ColorSwatchItem(
    colorInt: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resolvedColor = Color(colorInt or 0xFF000000.toInt())
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(resolvedColor)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = label,
                tint = if (colorInt == 0xFFFFFF || colorInt == 0xFFD302) Color.Black else Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
