package com.naaammme.bbspace.core.video

import com.naaammme.bbspace.core.auth.AuthStore
import com.naaammme.bbspace.core.common.BiliConstants
import com.naaammme.bbspace.core.common.log.Logger
import com.naaammme.bbspace.infra.network.BiliRestClient
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

// 二改新增：视频弹幕发送结果
data class DanmakuSendResult(val dmid: Long, val dmidStr: String)

/**
 * 视频弹幕发送仓库
 *
 * 走 web 端点（依赖 Cookie 鉴权 + csrf），而非 appkey 签名
 * 参考 BiliPai DanmakuRepository.sendDanmaku / sendAttentionCommandDanmaku
 */
@Singleton
class DanmakuSendRepository @Inject constructor(
    private val restClient: BiliRestClient,
    private val authStore: AuthStore
) {
    // 从登录 cookie 拼出 Cookie header 与 csrf（bili_jct）
    private fun resolveAuth(): Pair<String, String> {
        val cookies = authStore.getSavedCredential()?.cookies.orEmpty()
        val cookieHeader = cookies.joinToString("; ") { "${it.name}=${it.value}" }
        val csrf = cookies.firstOrNull { it.name == "bili_jct" }?.value.orEmpty()
        return cookieHeader to csrf
    }

    /** 二改新增：是否有可发送的登录态（cookie 含 bili_jct） */
    fun canSend(): Boolean {
        val (_, csrf) = resolveAuth()
        return csrf.isNotBlank()
    }

    private fun requireAuth(): Pair<String, String> {
        val (cookie, csrf) = resolveAuth()
        if (cookie.isBlank() || csrf.isBlank()) {
            // 二改：记录登录态缺失细节，定位是否 cookie 含 bili_jct 导致无法发送
            Logger.w(TAG) {
                "登录态不支持发送 cookie=${if (cookie.isBlank()) "空" else "有"} csrf=${if (csrf.isBlank()) "空" else "有"}"
            }
            throw IllegalStateException("当前登录态不支持发送弹幕，请重新登录")
        }
        return cookie to csrf
    }

    /**
     * 发送普通弹幕
     *
     * @param color 十进制 RGB 颜色，默认白色
     * @param fontSize 字号：18 小 / 25 标准
     * @param mode 位置：1 滚动 / 5 置顶 / 4 置底
     */
    suspend fun send(
        aid: Long,
        cid: Long,
        message: String,
        progressMs: Long,
        color: Int = DEFAULT_COLOR,
        fontSize: Int = DEFAULT_FONT_SIZE,
        mode: Int = MODE_ROLLING
    ): Result<DanmakuSendResult> = runCatching {
        val msg = message.trim()
        require(msg.isNotEmpty()) { "弹幕内容不能为空" }
        require(msg.length <= MAX_LENGTH) { "弹幕内容过长，最多 $MAX_LENGTH 字" }
        val (cookie, csrf) = requireAuth()
        // 二改：记录发送请求关键信息（aid/cid/进度/颜色/模式/字号），便于排查是否真发出
        Logger.d(TAG) {
            "发送弹幕请求 aid=$aid cid=$cid progress=${progressMs}ms color=$color fontsize=$fontSize mode=$mode msg=$msg"
        }
        val data = restClient.postForm(
            url = "${BiliConstants.BASE_URL_API}$SEND_ENDPOINT",
            params = buildMap {
                put("oid", cid.toString())
                put("aid", aid.toString())
                put("type", TYPE_VIDEO.toString())
                put("msg", msg)
                put("progress", progressMs.coerceAtLeast(0L).toString())
                put("color", color.toString())
                put("fontsize", fontSize.toString())
                put("mode", mode.toString())
                put("pool", POOL_NORMAL.toString())
                put("plat", PLAT_WEB.toString())
                put("csrf", csrf)
            },
            headers = mapOf(
                "Cookie" to cookie,
                "Referer" to "https://www.bilibili.com",
                "Origin" to "https://www.bilibili.com"
            )
        ).optJSONObject("data")
        checkNotNull(data) { "弹幕发送响应缺少结果" }
        val result = DanmakuSendResult(
            dmid = data.optLong("dmid", 0L),
            dmidStr = data.optString("dmid_str").orEmpty()
        )
        // 二改：记录响应 dmid，确认服务端已接收
        Logger.d(TAG) { "发送弹幕成功 dmid=${result.dmid} dmidStr=${result.dmidStr}" }
        result
    }.onFailure { error ->
        // 二改：记录发送失败原因（含 code/message），用于定位 cookie/csrf 或接口问题
        Logger.w(TAG) { "发送弹幕失败: ${error.message}" }
        if (error is CancellationException) throw error
    }

    /**
     * 发送内嵌关注按钮弹幕（command 弹幕，type=5）
     *
     * 这是UP主/特定权益功能，依赖登录态
     */
    suspend fun sendAttentionCommand(
        aid: Long,
        cid: Long,
        progressMs: Long
    ): Result<DanmakuSendResult> = runCatching {
        val (cookie, csrf) = requireAuth()
        val duration = ATTENTION_DURATION_MS.coerceAtLeast(1000L)
        val data = restClient.postForm(
            url = "${BiliConstants.BASE_URL_API}$SEND_COMMAND_ENDPOINT",
            params = buildMap {
                put("type", TYPE_COMMAND_ATTENTION.toString())
                put("aid", aid.toString())
                put("cid", cid.toString())
                put("progress", progressMs.coerceAtLeast(0L).toString())
                put("plat", PLAT_WEB.toString())
                put("data", """{"duration":$duration,"posX":$ATTENTION_POS_X,"posY":$ATTENTION_POS_Y}""")
                put("csrf", csrf)
            },
            headers = mapOf(
                "Cookie" to cookie,
                "Referer" to "https://www.bilibili.com",
                "Origin" to "https://www.bilibili.com"
            )
        ).optJSONObject("data")
        checkNotNull(data) { "弹幕发送响应缺少结果" }
        DanmakuSendResult(
            dmid = data.optLong("dmid", 0L),
            dmidStr = data.optString("dmid_str").orEmpty()
        )
    }.onFailure {
        if (it is CancellationException) throw it
    }

    companion object {
        const val DEFAULT_COLOR = 0xFFFFFF
        const val DEFAULT_FONT_SIZE = 25
        const val MODE_ROLLING = 1
        const val MODE_TOP = 5
        const val MODE_BOTTOM = 4
        const val MAX_LENGTH = 100

        // 二改新增：日志 TAG
        private const val TAG = "DanmakuSend"

        private const val SEND_ENDPOINT = "/x/v2/dm/post"
        private const val SEND_COMMAND_ENDPOINT = "/x/v2/dm/command/post"
        private const val TYPE_VIDEO = 1
        private const val TYPE_COMMAND_ATTENTION = 5
        private const val POOL_NORMAL = 0
        private const val PLAT_WEB = 1
        private const val ATTENTION_DURATION_MS = 6000L
        private const val ATTENTION_POS_X = 240
        private const val ATTENTION_POS_Y = 160
    }
}
