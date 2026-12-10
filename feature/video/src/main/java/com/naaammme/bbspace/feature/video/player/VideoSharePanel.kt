package com.naaammme.bbspace.feature.video.player

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.naaammme.bbspace.core.common.VideoShareUtils
import com.naaammme.bbspace.feature.video.R

/**
 * 二改新增：播放器分享面板（参照 BiliPai VideoShareSheet 的目标横排形态）
 *
 * 横排圆形图标：复制链接 / 微信 / QQ / 更多（系统分享面板）
 * 数据来自 VideoSharePayload（标题 + bvid + 可选封面/UP主，用于构造分享文本）
 *
 * 注：「分享到动态 / B 站好友」需登录态 + 动态转发接口，后续单独补。
 */
internal data class VideoSharePayload(
    val title: String,
    val bvid: String,
    val coverUrl: String = "",
    val upName: String = "",
    val playCountText: String = ""
) {
    val url: String get() = VideoShareUtils.cleanVideoUrl(bvid)
    val shareText: String get() = VideoShareUtils.buildShareText(title, url)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoSharePanel(
    payload: VideoSharePayload,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "分享「${payload.title}」",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ShareTargetItem(
                    label = "复制链接",
                    icon = Icons.Outlined.Link,
                    onClick = {
                        VideoShareUtils.copyLink(context, "视频链接", payload.url)
                        Toast.makeText(context, "链接已复制", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                )
                ShareTargetItem(
                    label = "微信",
                    icon = Icons.Filled.Share,
                    onClick = {
                        val ok = VideoShareUtils.shareToTarget(
                            context, VideoShareUtils.WECHAT_PACKAGE, payload.title, payload.shareText
                        )
                        if (!ok) {
                            Toast.makeText(context, "未安装微信", Toast.LENGTH_SHORT).show()
                            VideoShareUtils.shareToSystem(context, payload.title, payload.shareText, "分享「${payload.title}」")
                        } else {
                            onDismiss()
                        }
                    },
                    // 二改新增：微信品牌图标（res/drawable 彩色图，占满整圆）
                    brandIconRes = R.drawable.ic_wechat
                )
                ShareTargetItem(
                    label = "QQ",
                    icon = Icons.Filled.Share,
                    onClick = {
                        val ok = VideoShareUtils.shareToTarget(
                            context, VideoShareUtils.QQ_PACKAGE, payload.title, payload.shareText
                        )
                        if (!ok) {
                            Toast.makeText(context, "未安装 QQ", Toast.LENGTH_SHORT).show()
                            VideoShareUtils.shareToSystem(context, payload.title, payload.shareText, "分享「${payload.title}」")
                        } else {
                            onDismiss()
                        }
                    },
                    // 二改新增：QQ 品牌图标（res/drawable 彩色图，占满整圆）
                    brandIconRes = R.drawable.ic_qq
                )
                ShareTargetItem(
                    label = "更多",
                    icon = Icons.Outlined.MoreHoriz,
                    onClick = {
                        VideoShareUtils.shareToSystem(context, payload.title, payload.shareText, "分享「${payload.title}」")
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun ShareTargetItem(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    // 二改新增：品牌图标资源（微信/QQ 彩色图，占满整圆）；非空时忽略 icon 走品牌图渲染
    brandIconRes: Int? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (brandIconRes != null) {
                // 品牌彩色图标（多色带透明背景，居中留边显示，保持 secondaryContainer 圆底）
                Image(
                    painter = painterResource(brandIconRes),
                    contentDescription = label,
                    modifier = Modifier.size(32.dp)
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
