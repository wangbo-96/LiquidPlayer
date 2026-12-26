package com.github.wangbo96.liquidplayer.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri as AndroidUri
import android.provider.OpenableColumns
import coil3.ImageLoader
import coil3.Uri as CoilUri
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.Options
import coil3.size.pxOrElse
import coil3.toAndroidUri
import coil3.video.videoFrameMicros
import coil3.video.videoFramePercent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

/**
 * Coil 3 智能视频预览封面加载器：
 * - 拦截本地视频 URI（`content://` / `file://`），避免默认截取第 0 帧片头黑屏；
 * - 内置本地磁盘缩略图缓存（`cacheDir/video_thumbs/`），按 URI 与文件特征哈希复用，避免切页/滑回时重复解码抽帧；
 * - 未命中缓存时调用 [VideoMediaInspector.extractBestPreviewFrame] 在时长 12% 处（暗帧自动跳 28%/45%）抽帧；
 * - 系统原生 `MediaMetadataRetriever` 失败时（常见于 `.avi`、`.rmvb`、`.flv` 等）自动回退至 FFmpeg。
 */
class SmartVideoThumbnailFetcher(
    private val context: Context,
    private val videoUri: AndroidUri,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val targetWidth = options.size.width.pxOrElse { DEFAULT_MAX_PX }
        val targetHeight = options.size.height.pxOrElse { DEFAULT_MAX_PX }
        val maxDim = maxOf(targetWidth, targetHeight).coerceIn(MIN_MAX_PX, MAX_MAX_PX)

        // 1. 优先命中本地磁盘缩略图缓存（毫秒级解码，避免重复触发 Retriever / FFmpeg）
        val cacheFile = resolveCacheFile(context, videoUri)
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            val cachedBitmap = runCatching { BitmapFactory.decodeFile(cacheFile.absolutePath) }.getOrNull()
            if (cachedBitmap != null) {
                return@withContext ImageFetchResult(
                    image = cachedBitmap.asImage(),
                    isSampled = true,
                    dataSource = DataSource.DISK,
                )
            } else {
                runCatching { cacheFile.delete() }
            }
        }

        // 2. 缓存未命中：智能抽取代表帧并原子落盘
        val extracted = VideoMediaInspector.extractBestPreviewFrame(
            context = context,
            uri = videoUri,
            maxDimensionPx = maxDim,
        )
        val bitmap = extracted.bitmap ?: return@withContext null
        persistBitmapQuietly(bitmap, cacheFile)

        ImageFetchResult(
            image = bitmap.asImage(),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    private fun resolveCacheFile(context: Context, uri: AndroidUri): File {
        val dir = File(context.cacheDir, CACHE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
        val fingerprint = buildUriFingerprint(context, uri)
        val hash = sha256Hex(fingerprint)
        return File(dir, "$hash.jpg")
    }

    private fun buildUriFingerprint(context: Context, uri: AndroidUri): String {
        val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
        var size = -1L
        var modified = -1L
        if (scheme == "file") {
            val path = uri.path
            if (!path.isNullOrBlank()) {
                val file = File(path)
                if (file.exists()) {
                    size = file.length()
                    modified = file.lastModified()
                }
            }
        } else if (scheme == "content") {
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.SIZE, "date_modified"),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            size = cursor.getLong(sizeIdx)
                        }
                        val modIdx = cursor.getColumnIndex("date_modified")
                        if (modIdx >= 0 && !cursor.isNull(modIdx)) {
                            modified = cursor.getLong(modIdx)
                        }
                    }
                }
            }
        }
        return "$uri|$size|$modified"
    }

    private fun persistBitmapQuietly(bitmap: Bitmap, targetFile: File) {
        if (bitmap.isRecycled) return
        val tmpFile = File(targetFile.parentFile, "${targetFile.name}.${Thread.currentThread().id}.tmp")
        runCatching {
            FileOutputStream(tmpFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, CACHE_JPEG_QUALITY, fos)
            }
            if (tmpFile.exists() && tmpFile.length() > 0L) {
                if (targetFile.exists()) targetFile.delete()
                if (!tmpFile.renameTo(targetFile)) {
                    tmpFile.copyTo(targetFile, overwrite = true)
                    tmpFile.delete()
                }
            } else {
                tmpFile.delete()
            }
        }.onFailure {
            runCatching { tmpFile.delete() }
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }

    class Factory(
        context: Context,
    ) : Fetcher.Factory<CoilUri> {

        private val appContext = context.applicationContext

        override fun create(
            data: CoilUri,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher? {
            // 若调用方显式指定了抽帧时间点或百分比，则保留给默认 VideoFrameDecoder 处理
            if (options.videoFrameMicros >= 0L || options.videoFramePercent >= 0.0) {
                return null
            }

            val androidUri = data.toAndroidUri()
            val scheme = androidUri.scheme?.lowercase(Locale.ROOT) ?: return null
            if (scheme != "content" && scheme != "file") {
                return null
            }

            val uriText = androidUri.toString().lowercase(Locale.ROOT)
            val ext = androidUri.lastPathSegment
                ?.substringAfterLast('.', "")
                ?.lowercase(Locale.ROOT)
                .orEmpty()

            // 快速放行普通静态图片（如保险箱私有 thumbs/*.jpg）
            if (ext in STATIC_IMAGE_EXTENSIONS) {
                return null
            }

            val isVideoCandidate = when {
                ext in VideoLibraryRepository.SUPPORTED_VIDEO_EXTENSIONS -> true
                scheme == "content" && uriText.contains("/video/") -> true
                scheme == "content" -> {
                    val mime = runCatching { appContext.contentResolver.getType(androidUri) }.getOrNull()
                    mime?.startsWith("video/", ignoreCase = true) == true
                }
                else -> false
            }

            if (!isVideoCandidate) {
                return null
            }
            return SmartVideoThumbnailFetcher(
                context = appContext,
                videoUri = androidUri,
                options = options,
            )
        }
    }

    private companion object {
        const val MIN_MAX_PX = 256
        const val DEFAULT_MAX_PX = 512
        const val MAX_MAX_PX = 720
        const val CACHE_DIR_NAME = "video_thumbs"
        const val CACHE_JPEG_QUALITY = 85

        val HEX_CHARS = "0123456789abcdef".toCharArray()

        val STATIC_IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif",
        )
    }
}
