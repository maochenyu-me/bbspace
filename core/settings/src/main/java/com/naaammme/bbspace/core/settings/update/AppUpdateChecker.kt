package com.naaammme.bbspace.core.settings.update

import android.content.Context
import com.naaammme.bbspace.core.settings.BuildConfig
import com.naaammme.bbspace.core.common.log.Logger
import com.naaammme.bbspace.core.model.AppReleaseInfo
import com.naaammme.bbspace.core.model.AppUpdateCheckResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppUpdateChecker @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "AppUpdateChecker"
        private const val RELEASES_API = "https://api.github.com/repos/maochenyu-me/bbspace/releases/latest"
        private const val CONNECT_TIMEOUT_MS = 6000
        private const val READ_TIMEOUT_MS = 8000
        private val RESET_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm")
    }

    // 独立的轻量请求：不复用全局 OkHttpClient，避免受 B 站专用 DNS / 拦截器影响
    // 参考自 BiliPai 的检查更新实现（HttpURLConnection + 规范 GitHub 头）
    suspend fun check(): Result<AppUpdateCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val release = fetchLatestRelease()
            if (release.version == currentVersionName()) {
                AppUpdateCheckResult.UpToDate(release)
            } else {
                AppUpdateCheckResult.HasUpdate(release)
            }
        }.onFailure { error ->
            Logger.w(TAG) { "检查更新失败: ${error.message}" }
        }
    }

    private fun fetchLatestRelease(): AppReleaseInfo {
        val connection = (URL(RELEASES_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "BBSpace-UpdateChecker")
            // 二改：有 Token 时带认证头，规避未认证 GitHub API 60 次/小时限流（认证后 5000 次/小时）
            // Token 由 CI 构建时注入 BuildConfig；为空则保持裸请求，行为与原先一致
            val token = BuildConfig.GITHUB_TOKEN
            if (token.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
        }
        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw buildHttpError(connection, responseCode)
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            if (body.isBlank()) error("响应为空")
            val json = JSONObject(body)
            return AppReleaseInfo(
                version = json.getString("tag_name").trimStart('v', 'V'),
                url = json.getString("html_url"),
                desc = json.optString("body")
                    .replace("\r\n", "\n")
                    .trim()
                    .takeIf(String::isNotBlank)
            )
        } finally {
            connection.disconnect()
        }
    }

    /**
     * 构造带真实原因的 HTTP 错误。
     *
     * GitHub 对未认证接口的限制为每 IP 每小时 60 次，额度耗尽会返回
     * 403/429 且 body 为 rate limit 相关信息，这里单独解析并给出恢复时间，
     * 避免用户只看到干巴巴的「请求失败 403」。
     */
    private fun buildHttpError(connection: HttpURLConnection, responseCode: Int): Throwable {
        val body = runCatching {
            connection.errorStream?.bufferedReader()?.use { it.readText() }
        }.getOrNull().orEmpty()

        if (responseCode == 403 || responseCode == 429) {
            val resetEpochSecond = connection.getHeaderField("X-RateLimit-Reset")?.toLongOrNull()
            val retryAfterSecond = connection.getHeaderField("Retry-After")?.toLongOrNull()
            val isRateLimit = body.contains("rate limit", ignoreCase = true) ||
                resetEpochSecond != null
            if (isRateLimit) {
                val resetAt = resolveResetTime(resetEpochSecond, retryAfterSecond)
                return IllegalStateException(
                    if (resetAt != null) {
                        "GitHub 接口限流，约 $resetAt 后可重试"
                    } else {
                        "GitHub 接口限流，请稍后重试"
                    }
                )
            }
        }

        val apiMessage = runCatching { JSONObject(body).optString("message") }
            .getOrNull()
            ?.takeIf(String::isNotBlank)
        return IllegalStateException(
            if (apiMessage != null) "请求失败($responseCode): $apiMessage" else "请求失败 $responseCode"
        )
    }

    private fun resolveResetTime(resetEpochSecond: Long?, retryAfterSecond: Long?): String? {
        return try {
            when {
                resetEpochSecond != null -> Instant.ofEpochSecond(resetEpochSecond)
                retryAfterSecond != null -> Instant.now().plusSeconds(retryAfterSecond)
                else -> return null
            }.atZone(ZoneId.systemDefault()).format(RESET_TIME_FORMATTER)
        } catch (_: Exception) {
            null
        }
    }

    private fun currentVersionName(): String {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return (info.versionName ?: "")
            .trimStart('v', 'V')
    }
}
