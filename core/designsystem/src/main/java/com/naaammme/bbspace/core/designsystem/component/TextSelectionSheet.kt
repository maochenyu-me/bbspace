package com.naaammme.bbspace.core.designsystem.component

import android.content.ClipData
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

// 二改新增：长按文字弹出的「选择复制」底栏，参照 BiliPai 的 TextSelectionBottomSheet 交互
// 基于只读 BasicTextField，初始全选并展示系统水滴游标，用户可拖动缩小选区，底部按钮动态感知选区
// 上游合并注意：本文件为二改独有，若上游也做类似选择复制功能，冲突时优先保留本仓库实现

/**
 * 长按文字选择底栏。
 * [text] 完整待选文本；[title] 弹窗标题（如「简介」「评论」），用于分享与提示文案。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextSelectionSheet(
    text: String,
    title: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // 初始全选，直接呈现水滴游标供用户拖动截取局部内容
    var fieldValue by remember(text) {
        mutableStateOf(TextFieldValue(text = text, selection = TextRange(0, text.length)))
    }

    val selectedText = remember(fieldValue.selection, text) {
        val start = minOf(fieldValue.selection.start, fieldValue.selection.end).coerceIn(0, text.length)
        val end = maxOf(fieldValue.selection.start, fieldValue.selection.end).coerceIn(0, text.length)
        if (start < end) text.substring(start, end) else ""
    }
    val hasPartialSelection = selectedText.isNotEmpty() && selectedText.length < text.length

    // 拦截文本区内向下拖拽到达边界后的剩余位移，避免触发 BottomSheet 的下拉关闭，与划选手势冲突
    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: NestedScrollSource
            ): androidx.compose.ui.geometry.Offset {
                if (source != NestedScrollSource.UserInput || available.y == 0f) {
                    return androidx.compose.ui.geometry.Offset.Zero
                }
                return androidx.compose.ui.geometry.Offset(x = 0f, y = available.y)
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        // DisableSelection：底栏内的按钮文字不参与文本选择，避免误划选
        DisableSelection {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                // 标题行：左侧标题、右侧关闭按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title?.takeIf { it.isNotBlank() } ?: "选择文本",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "关闭",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.heightIn(min = 4.dp))

                // 选区提示：有局部选区时显示已选字数，引导用户点击复制
                Text(
                    text = if (hasPartialSelection) {
                        "已选中 ${selectedText.length} 字 / 共 ${text.length} 字"
                    } else {
                        "拖动游标自由选取局部内容"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.heightIn(min = 14.dp))

                // 核心选择区域：只读 BasicTextField，系统自带水滴游标，比自绘选区稳定顺滑
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 90.dp, max = 340.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .nestedScroll(nestedScrollConnection)
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    BasicTextField(
                        value = fieldValue,
                        onValueChange = { fieldValue = it },
                        readOnly = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.heightIn(min = 18.dp))

                // 底部操作栏：动态联动选区——有局部选区时主按钮为「复制所选」，否则为「复制全部」
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasPartialSelection) {
                        TextButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                scope.launch {
                                    clipboard.setClipEntry(
                                        ClipData.newPlainText(null, selectedText).toClipEntry()
                                    )
                                }
                                Toast.makeText(context, "已复制所选 ${selectedText.length} 字", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("复制所选 (${selectedText.length}字)")
                        }

                        TextButton(onClick = {
                            scope.launch {
                                clipboard.setClipEntry(
                                    ClipData.newPlainText(null, text).toClipEntry()
                                )
                            }
                            Toast.makeText(context, "已复制全部内容", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }) {
                            Text("复制全部")
                        }
                    } else {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    clipboard.setClipEntry(
                                        ClipData.newPlainText(null, text).toClipEntry()
                                    )
                                }
                                Toast.makeText(context, "已复制全部内容", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("复制全部")
                        }

                        if (selectedText.length < text.length) {
                            TextButton(onClick = {
                                // 全选：把选区重置为整段，再由用户缩小
                                fieldValue = fieldValue.copy(selection = TextRange(0, text.length))
                            }) {
                                Icon(
                                    imageVector = Icons.Filled.SelectAll,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("全选")
                            }
                        }
                    }

                    // 分享：把所选局部或全文交给系统分享面板
                    IconButton(onClick = {
                        val target = if (hasPartialSelection) selectedText else text
                        val sendIntent = android.content.Intent().apply {
                            action = android.content.Intent.ACTION_SEND
                            putExtra(android.content.Intent.EXTRA_TEXT, target)
                            type = "text/plain"
                        }
                        try {
                            context.startActivity(
                                android.content.Intent.createChooser(sendIntent, title ?: "分享文本")
                            )
                        } catch (_: Exception) {
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "分享",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.heightIn(min = 8.dp))
            }
        }
    }
}
