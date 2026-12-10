package com.naaammme.bbspace.core.common

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * 二改新增：视频分享工具（参照 BiliPai ShareUtils / VideoSharePolicy）
 *
 * 纯本地系统分享：构造干净的 B 站链接 + 系统 ACTION_SEND 分享面板 / 定向微信、QQ / 复制链接。
 * 链接默认去除跟踪参数，只保留干净的 bvid 链接。
 */
object VideoShareUtils {

    // B 站常见跟踪参数（分享时剔除，保持链接干净）
    private val TRACKING_PARAMS = setOf(
        "spm_id_from", "from_spmid", "from_source", "share_source", "share_medium",
        "share_plat", "share_session_id", "share_tag", "share_from", "share_times",
        "timestamp", "unique_k", "vd_source", "seid", "bbid", "buvid", "session_id"
    )

    const val WECHAT_PACKAGE = "com.tencent.mm"
    const val QQ_PACKAGE = "com.tencent.mobileqq"

    /** 构造干净的视频分享链接（UGC 用 bvid） */
    fun cleanVideoUrl(bvid: String): String = "https://www.bilibili.com/video/$bvid"

    /** 清理任意 B 站链接中的跟踪参数（解析失败时返回原链接） */
    fun cleanUrl(url: String): String = try {
        val uri = Uri.parse(url)
        val builder = uri.buildUpon().clearQuery()
        uri.queryParameterNames.forEach { param ->
            if (param.lowercase() !in TRACKING_PARAMS) {
                uri.getQueryParameter(param)?.let { builder.appendQueryParameter(param, it) }
            }
        }
        builder.build().toString()
    } catch (e: Exception) {
        url
    }

    /** 分享文本：【标题】\n链接 */
    fun buildShareText(title: String, url: String): String = "【$title】\n$url"

    /** 构造 ACTION_SEND 分享 Intent（文本） */
    private fun buildShareIntent(title: String, text: String): Intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }

    /** 分享到系统分享面板（微信/QQ/微博等全部候选） */
    fun shareToSystem(
        context: Context,
        title: String,
        text: String,
        chooserTitle: String = "分享"
    ) {
        runCatching {
            context.startActivity(Intent.createChooser(buildShareIntent(title, text), chooserTitle))
        }
    }

    /**
     * 定向分享到指定应用（微信 / QQ）
     *
     * @return true=成功拉起目标应用；false=目标应用未安装（调用方可提示回退系统面板）
     */
    fun shareToTarget(
        context: Context,
        packageName: String,
        title: String,
        text: String
    ): Boolean = try {
        val intent = buildShareIntent(title, text).apply { setPackage(packageName) }
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        false
    }

    /** 分享链接复制到剪贴板 */
    fun copyLink(context: Context, label: String, url: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
            as? android.content.ClipboardManager ?: return
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText(label, url))
    }
}
