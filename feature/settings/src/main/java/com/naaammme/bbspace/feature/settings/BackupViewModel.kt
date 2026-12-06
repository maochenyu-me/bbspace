package com.naaammme.bbspace.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.naaammme.bbspace.core.common.log.Logger
import com.naaammme.bbspace.core.settings.backup.BackupManager
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// 二改新增：备份/恢复 ViewModel
@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backupManager: BackupManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    // 导出备份到 SAF 选定的文件
    fun exportBackup(context: Context, uri: Uri) {
        if (_uiState.value.isProcessing) return
        _uiState.update { it.copy(isProcessing = true, message = null, isError = false) }
        viewModelScope.launch {
            try {
                val json = backupManager.exportBackup()
                // 写入用户通过 SAF 选定的位置
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(json.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("无法打开输出文件")
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                    .format(Date())
                _uiState.update {
                    it.copy(isProcessing = false, message = "备份已导出 · $timestamp")
                }
            } catch (e: Exception) {
                Logger.e(TAG, e) { "导出备份失败" }
                _uiState.update {
                    it.copy(isProcessing = false, isError = true, message = "导出失败：${e.message}")
                }
            }
        }
    }

    // 从 SAF 选定的备份文件导入恢复
    fun importBackup(context: Context, uri: Uri) {
        if (_uiState.value.isProcessing) return
        _uiState.update { it.copy(isProcessing = true, message = null, isError = false) }
        viewModelScope.launch {
            try {
                val json = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.readBytes().toString(Charsets.UTF_8)
                } ?: throw IllegalStateException("无法读取备份文件")
                val result = backupManager.importBackup(json)
                if (result.isSuccess) {
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            message = "导入完成：${result.settingsRestored} 项设置，${result.accountsRestored} 个账号"
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            isError = true,
                            message = result.errors.joinToString("；")
                        )
                    }
                }
            } catch (e: Exception) {
                Logger.e(TAG, e) { "导入备份失败" }
                _uiState.update {
                    it.copy(isProcessing = false, isError = true, message = "导入失败：${e.message}")
                }
            }
        }
    }

    private companion object {
        const val TAG = "BackupViewModel"
    }
}

// 二改新增：备份界面状态
data class BackupUiState(
    val isProcessing: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false
)
