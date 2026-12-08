package com.naaammme.bbspace.feature.video.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

// 二改新增：视频截图工具，从 PlayerView 的 surface 抓取当前帧保存到相册
// 参照 BiliPai：SurfaceView 走 PixelCopy、TextureView 走 getBitmap、其余兜底 draw

private const val SCREENSHOT_RELATIVE_PATH = "Pictures/BBspace/Screenshots"

fun buildScreenshotFileName(prefix: String): String {
    val safe = prefix.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().ifEmpty { "video" }.take(64)
    val time = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault()).format(Date())
    return "${safe}_$time.png"
}

/** 从 PlayerView 抓取当前视频帧（不含控件/弹幕），失败返回 null */
@OptIn(UnstableApi::class)
suspend fun captureVideoScreenshot(playerView: PlayerView): Bitmap? =
    withContext(Dispatchers.Main.immediate) {
        val surface = playerView.videoSurfaceView
        when (surface) {
            // TextureView 可直接 getBitmap（GPU 渲染帧，已解码视频内容）
            is TextureView -> runCatching { surface.bitmap }.getOrNull()
            // SurfaceView 需 PixelCopy（Android 8+）
            is SurfaceView -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                captureSurfaceViewBitmap(surface)
            } else {
                null
            }
            else -> null
        }
    }

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private suspend fun captureSurfaceViewBitmap(surfaceView: SurfaceView): Bitmap? =
    suspendCancellableCoroutine { continuation ->
        val w = maxOf(surfaceView.width, 1)
        val h = maxOf(surfaceView.height, 1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(
                surfaceView,
                bitmap,
                { result ->
                    if (result == PixelCopy.SUCCESS) {
                        continuation.resume(bitmap)
                    } else {
                        bitmap.recycle()
                        continuation.resume(null)
                    }
                },
                Handler(Looper.getMainLooper())
            )
        } catch (e: Exception) {
            bitmap.recycle()
            continuation.resume(null)
        }
    }

/** 保存到系统相册，返回图片 Uri（失败 null） */
suspend fun saveScreenshotToGallery(context: Context, bitmap: Bitmap, fileName: String): Uri? =
    withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.IS_PENDING, 1)
                put(MediaStore.Images.Media.RELATIVE_PATH, SCREENSHOT_RELATIVE_PATH)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        try {
            val ok = resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
            if (!ok) {
                resolver.delete(uri, null, null)
                return@withContext null
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }
