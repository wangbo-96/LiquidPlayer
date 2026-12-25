package com.github.wangbo96.liquidplayer.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

/**
 * 视频截图文件命名规则。
 */
enum class ScreenshotNamingRule {
    /** 按当前系统时间命名，例如 LiquidPlayer_20261225_183005.png */
    SYSTEM_TIME,
    /** 按视频名称与当前播放时间命名，例如 MovieTitle_00-12-34.png */
    VIDEO_NAME_AND_TIME,
}

/**
 * 视频截图导出格式。
 */
enum class ScreenshotFormat(
    val extension: String,
    val mimeType: String,
    val compressFormat: Bitmap.CompressFormat,
    val quality: Int,
) {
    PNG(
        extension = "png",
        mimeType = "image/png",
        compressFormat = Bitmap.CompressFormat.PNG,
        quality = 100,
    ),
    JPEG(
        extension = "jpg",
        mimeType = "image/jpeg",
        compressFormat = Bitmap.CompressFormat.JPEG,
        quality = 95,
    ),
}

/**
 * 视频截图请求参数。
 */
data class ScreenshotRequest(
    val videoTitle: String,
    val positionMs: Long,
    val videoUri: Uri? = null,
    val isMirrored: Boolean = false,
    val namingRule: ScreenshotNamingRule = ScreenshotNamingRule.VIDEO_NAME_AND_TIME,
    val format: ScreenshotFormat = ScreenshotFormat.PNG,
)

/**
 * 视频截图保存结果。
 */
sealed interface ScreenshotResult {
    data class Success(
        val uri: Uri,
        val fileName: String,
        val relativePath: String,
    ) : ScreenshotResult

    data class Failure(
        val message: String,
        val cause: Throwable? = null,
    ) : ScreenshotResult
}

/**
 * 视频帧截图工具：
 * 1. 优先从活跃的 TextureView.bitmap 截取当前实时渲染帧；
 * 2. 其次在 API 26+ 上使用 PixelCopy 截取 SurfaceView 硬件合成帧；
 * 3. 上述两者不可用时回退 MediaMetadataRetriever（仅限非加密普通视频）；
 * 4. 统一按用户命名规则与 PNG/JPEG 格式通过 MediaStore 保存到 `Pictures/LiquidPlayer/`。
 */
object VideoScreenshotHelper {

    private const val SCREENSHOT_SUBDIR = "LiquidPlayer"
    private const val VAULT_SCHEME = "liquidvault"

    /**
     * 执行截帧并保存至系统相册 `Pictures/LiquidPlayer/` 目录。
     */
    suspend fun captureAndSave(
        context: Context,
        request: ScreenshotRequest,
        textureView: TextureView? = null,
        surfaceView: SurfaceView? = null,
    ): ScreenshotResult {
        val rawBitmap = captureVideoFrame(
            context = context.applicationContext,
            request = request,
            textureView = textureView,
            surfaceView = surfaceView,
        ) ?: return ScreenshotResult.Failure("无法截取当前视频画面，请确认视频已开始渲染")

        var finalBitmap = rawBitmap
        try {
            if (request.isMirrored) {
                finalBitmap = withContext(Dispatchers.Default) {
                    flipHorizontally(rawBitmap)
                }
                if (finalBitmap !== rawBitmap) {
                    rawBitmap.recycle()
                }
            }

            val fileName = buildFileName(
                videoTitle = request.videoTitle,
                positionMs = request.positionMs,
                namingRule = request.namingRule,
                format = request.format,
            )

            return withContext(Dispatchers.IO) {
                saveBitmapToMediaStore(
                    context = context.applicationContext,
                    bitmap = finalBitmap,
                    fileName = fileName,
                    format = request.format,
                )
            }
        } catch (error: Exception) {
            return ScreenshotResult.Failure("保存截图失败：${error.message ?: "未知错误"}", error)
        } finally {
            if (!finalBitmap.isRecycled) {
                finalBitmap.recycle()
            }
        }
    }

    /**
     * 按用户配置生成合法且不冲突的截图文件名。
     */
    fun buildFileName(
        videoTitle: String,
        positionMs: Long,
        namingRule: ScreenshotNamingRule,
        format: ScreenshotFormat,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val baseName = when (namingRule) {
            ScreenshotNamingRule.SYSTEM_TIME -> {
                val formatter = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
                "LiquidPlayer_${formatter.format(Date(nowMillis))}"
            }
            ScreenshotNamingRule.VIDEO_NAME_AND_TIME -> {
                val cleanTitle = sanitizeTitle(videoTitle)
                val timeTag = formatPositionForFileName(positionMs)
                "${cleanTitle}_$timeTag"
            }
        }
        return "$baseName.${format.extension}"
    }

    private suspend fun captureVideoFrame(
        context: Context,
        request: ScreenshotRequest,
        textureView: TextureView?,
        surfaceView: SurfaceView?,
    ): Bitmap? {
        // 策略 1：TextureView 直接抓取当前帧纹理
        if (textureView != null && textureView.isAvailable && textureView.width > 0 && textureView.height > 0) {
            val fromTexture = withContext(Dispatchers.Main.immediate) {
                runCatching { textureView.bitmap }.getOrNull()
            }
            if (fromTexture != null) {
                return fromTexture
            }
        }

        // 策略 2：API 26+ 使用 PixelCopy 抓取 SurfaceView 渲染画面
        if (surfaceView != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            surfaceView.width > 0 &&
            surfaceView.height > 0 &&
            surfaceView.holder.surface?.isValid == true
        ) {
            val fromPixelCopy = captureSurfaceWithPixelCopy(surfaceView)
            if (fromPixelCopy != null) {
                return fromPixelCopy
            }
        }

        // 策略 3：回退 MediaMetadataRetriever（私密加密视频不走外部解码器）
        val uri = request.videoUri ?: return null
        if (uri.scheme.equals(VAULT_SCHEME, ignoreCase = true)) {
            return null
        }

        return withContext(Dispatchers.IO) {
            captureWithMetadataRetriever(context, uri, request.positionMs)
        }
    }

    private suspend fun captureSurfaceWithPixelCopy(surfaceView: SurfaceView): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return null
        }

        return withContext(Dispatchers.Main.immediate) {
            val width = surfaceView.width
            val height = surfaceView.height
            if (width <= 0 || height <= 0) {
                return@withContext null
            }

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            suspendCancellableCoroutine { continuation ->
                val handler = Handler(Looper.getMainLooper())
                try {
                    PixelCopy.request(
                        surfaceView,
                        bitmap,
                        { copyResult ->
                            if (copyResult == PixelCopy.SUCCESS) {
                                if (continuation.isActive) {
                                    continuation.resume(bitmap)
                                } else {
                                    bitmap.recycle()
                                }
                            } else {
                                bitmap.recycle()
                                if (continuation.isActive) {
                                    continuation.resume(null)
                                }
                            }
                        },
                        handler,
                    )
                } catch (_: Throwable) {
                    bitmap.recycle()
                    if (continuation.isActive) {
                        continuation.resume(null)
                    }
                }
            }
        }
    }

    private fun captureWithMetadataRetriever(
        context: Context,
        uri: Uri,
        positionMs: Long,
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val timeUs = positionMs.coerceAtLeast(0L) * 1000L
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun flipHorizontally(source: Bitmap): Bitmap {
        val matrix = Matrix().apply {
            postScale(-1f, 1f, source.width / 2f, source.height / 2f)
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun saveBitmapToMediaStore(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
        format: ScreenshotFormat,
    ): ScreenshotResult {
        val relativeDir = "${Environment.DIRECTORY_PICTURES}/$SCREENSHOT_SUBDIR"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                put(MediaStore.Images.Media.RELATIVE_PATH, relativeDir)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            val insertedUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return ScreenshotResult.Failure("无法在系统相册创建截图记录")

            return try {
                val compressed = resolver.openOutputStream(insertedUri)?.use { output ->
                    bitmap.compress(format.compressFormat, format.quality, output)
                } ?: false

                if (!compressed) {
                    resolver.delete(insertedUri, null, null)
                    return ScreenshotResult.Failure("编码写入截图数据失败")
                }

                val finishValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(insertedUri, finishValues, null, null)
                ScreenshotResult.Success(
                    uri = insertedUri,
                    fileName = fileName,
                    relativePath = "$relativeDir/$fileName",
                )
            } catch (error: Exception) {
                runCatching { resolver.delete(insertedUri, null, null) }
                ScreenshotResult.Failure("写入相册失败：${error.message ?: "未知错误"}", error)
            }
        }

        // Android 7.0 - 9.0 兼容分支：直接写入 Pictures/LiquidPlayer 并通知媒体库刷新
        @Suppress("DEPRECATION")
        val picturesRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val outputDir = File(picturesRoot, SCREENSHOT_SUBDIR)
        if (!outputDir.exists() && !outputDir.mkdirs()) {
            return ScreenshotResult.Failure("无法创建截图保存目录")
        }

        val targetFile = resolveUniqueFile(outputDir, fileName)
        return try {
            val compressed = targetFile.outputStream().use { output ->
                bitmap.compress(format.compressFormat, format.quality, output)
            }
            if (!compressed) {
                targetFile.delete()
                return ScreenshotResult.Failure("编码写入截图数据失败")
            }

            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                arrayOf(format.mimeType),
                null,
            )
            ScreenshotResult.Success(
                uri = Uri.fromFile(targetFile),
                fileName = targetFile.name,
                relativePath = "$relativeDir/${targetFile.name}",
            )
        } catch (error: Exception) {
            runCatching { targetFile.delete() }
            ScreenshotResult.Failure("保存截图失败：${error.message ?: "未知错误"}", error)
        }
    }

    private fun resolveUniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) {
            return candidate
        }
        val base = fileName.substringBeforeLast('.')
        val ext = fileName.substringAfterLast('.', "")
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_$counter.$ext")
            counter++
        }
        return candidate
    }

    private fun sanitizeTitle(rawTitle: String): String {
        val withoutExt = rawTitle.substringBeforeLast('.', rawTitle)
        val sanitized = withoutExt
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .trim('_')
            .take(48)
        return sanitized.ifEmpty { "LiquidPlayer" }
    }

    private fun formatPositionForFileName(positionMs: Long): String {
        val totalSeconds = positionMs.coerceAtLeast(0L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d-%02d-%02d", hours, minutes, seconds)
    }
}
