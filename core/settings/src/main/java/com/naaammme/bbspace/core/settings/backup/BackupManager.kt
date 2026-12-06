package com.naaammme.bbspace.core.settings.backup

import com.naaammme.bbspace.core.auth.AuthStore
import com.naaammme.bbspace.core.common.log.Logger
import com.naaammme.bbspace.core.settings.SettingStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

// 二改新增：备份/恢复管理器
// 备份内容包含两块：
// 1. 设置配置（设置页全部配置 + 播放器「更多」面板的播放/弹幕设置，二者同存于 app_settings DataStore）
// 2. B 站账号登录态（SharedPreferences "auth"，含 token 与 cookies，原样导出）
@Singleton
class BackupManager @Inject constructor(
    private val settingStore: SettingStore,
    private val authStore: AuthStore
) {
    companion object {
        private const val TAG = "BackupManager"
        // 备份文件格式版本，便于后续结构演进时做兼容迁移
        private const val BACKUP_FORMAT_VERSION = 1
        private const val KEY_VERSION = "version"
        private const val KEY_EXPORT_TIME = "export_time"
        private const val KEY_SETTINGS = "settings"
        private const val KEY_AUTH = "auth"
        // 二改新增：当前登录态（与账号列表分离，决定"现在登录的是谁"）
        private const val KEY_CURRENT_AUTH = "current_auth"

        // 设置备份时需要跳过的运行时状态键（非用户配置，不参与备份）
        private const val INTEREST_DONE_KEY = "interest_done"

        private const val FIELD_TYPE = "type"
        private const val FIELD_VALUE = "value"
    }

    // 导出备份，返回 JSON 字符串
    suspend fun exportBackup(): String = withContext(Dispatchers.IO) {
        val settingsJson = readAllSettings()
        // auth 导出为账号 JSON 数组字符串，原样嵌入保持结构对称
        val authArray = JSONArray(authStore.exportAllAccounts())
        // 当前登录态（现在登录的是谁 / 游客模式）单独导出，导入后才能同步登录状态
        val currentAuth = JSONObject(authStore.exportCurrentAuth())
        // 二改诊断：导出时打印登录态捕获情况，便于排查"导入后未登录"
        Logger.i(TAG) {
            "导出备份：账号数=${authArray.length()}，当前登录态含凭证=${currentAuth.has("current")}，" +
                "mid=${currentAuth.optJSONObject("current")?.optLong("mid", 0L) ?: 0L}，" +
                "游客模式=${currentAuth.optBoolean("guest_mode", false)}"
        }
        JSONObject().apply {
            put(KEY_VERSION, BACKUP_FORMAT_VERSION)
            put(KEY_EXPORT_TIME, System.currentTimeMillis())
            put(KEY_SETTINGS, settingsJson)
            put(KEY_AUTH, authArray)
            put(KEY_CURRENT_AUTH, currentAuth)
        }.toString(2)
    }

    // 导入备份，返回导入结果统计
    suspend fun importBackup(json: String): BackupResult = withContext(Dispatchers.IO) {
        val result = BackupResult()
        try {
            val root = JSONObject(json)
            val version = root.optInt(KEY_VERSION, 0)
            if (version > BACKUP_FORMAT_VERSION) {
                result.errors.add("备份文件版本过新，请升级应用后重试")
                return@withContext result
            }

            // 恢复设置配置
            val settingsJson = root.optJSONObject(KEY_SETTINGS)
            if (settingsJson != null) {
                val entries = parseSettings(settingsJson, result)
                result.settingsRestored = settingStore.writeAllRaw(entries)
            }

            // 恢复账号列表（auth 字段即账号数组）+ 当前登录态
            val authArray = root.optJSONArray(KEY_AUTH)
            if (authArray != null) {
                val accounts = authStore.importAccounts(authArray.toString())
                result.accountsRestored = accounts.size
            }
            // 先恢复账号列表，再恢复"当前登录的是谁"，保证登录态同步
            val currentAuth = root.optString(KEY_CURRENT_AUTH)
            authStore.importCurrentAuth(currentAuth.ifEmpty { null })
            // 二改兼容：旧格式备份无 current_auth 字段时，用账号列表第一个账号兜底恢复登录态
            // （旧 APK 导出的备份只有 auth 数组、没有 current_auth，否则导入后无法登录）
            if (!root.has(KEY_CURRENT_AUTH) && result.accountsRestored > 0) {
                val fallback = authStore.getAllAccounts().firstOrNull()
                if (fallback != null && authStore.mid == 0L) {
                    authStore.importCurrentAuth(
                        JSONObject().apply {
                            put("guest_mode", false)
                            put("current", JSONObject(authStore.exportCredentialJson(fallback)))
                        }.toString()
                    )
                    Logger.i(TAG) { "旧格式备份：已用账号 ${fallback.mid} 兜底恢复当前登录态" }
                }
            }
            // 二改诊断：导入后回读磁盘，确认登录态是否真正落盘
            val restoredMid = authStore.mid
            val restoredToken = authStore.accessToken.isNotEmpty()
            Logger.i(TAG) {
                "导入完成：设置=${result.settingsRestored}，账号=${result.accountsRestored}，" +
                    "回读 mid=$restoredMid，token非空=$restoredToken，游客模式=${authStore.guestMode}"
            }
        } catch (e: JSONException) {
            Logger.e(TAG, e) { "解析备份文件失败" }
            result.errors.add("备份文件格式错误，无法解析")
        } catch (e: Exception) {
            Logger.e(TAG, e) { "导入备份失败" }
            result.errors.add("导入失败：${e.message}")
        }
        result
    }

    // 把导出的设置 JSON 解析为 键名 -> (类型, 值字符串)，供批量写入
    private fun parseSettings(json: JSONObject, result: BackupResult): Map<String, Pair<String, String>> {
        val map = mutableMapOf<String, Pair<String, String>>()
        json.keys().forEach { keyName ->
            if (keyName == INTEREST_DONE_KEY) return@forEach
            val wrapper = json.optJSONObject(keyName) ?: return@forEach
            val type = wrapper.optString(FIELD_TYPE, "string")
            val value = wrapper.optString(FIELD_VALUE)
            map[keyName] = (type to value)
        }
        return map
    }

    // 读取 DataStore 全部键值对，按原始类型序列化为 JSON
    private suspend fun readAllSettings(): JSONObject {
        val raw = settingStore.readAllRaw()
        val json = JSONObject()
        raw.forEach { (name, typeValue) ->
            val (type, value) = typeValue
            json.put(name, JSONObject().apply {
                put(FIELD_TYPE, type)
                put(FIELD_VALUE, value)
            })
        }
        return json
    }
}

// 二改新增：备份导入结果统计
data class BackupResult(
    var settingsRestored: Int = 0,
    var accountsRestored: Int = 0,
    val errors: MutableList<String> = mutableListOf()
) {
    val isSuccess: Boolean get() = errors.isEmpty()
}
