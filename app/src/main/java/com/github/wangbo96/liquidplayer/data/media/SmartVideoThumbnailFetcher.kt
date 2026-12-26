package com.github.wangbo96.liquidplayer.data.media

import android.content.Context
import android.net.Uri as AndroidUri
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
import java.util.Locale

/**
 * Coil 3 智能视频预览封面加载器：
 * - 拦截本地视频 URI（`content://` / `file://`），避免默认截取第 0 帧片头黑屏；
 * - 调用 [VideoMediaInspector.extractBestPreviewFrame] 在时长 12% 处（暗帧自动跳 28%/45%）抽帧；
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

        val extracted = VideoMediaInspector.extractBestPreviewFrame(
            context = context,
            uri = videoUri,
            maxDimensionPx = maxDim,
        )
        val bitmap = extracted.bitmap ?: return@withContext null
        ImageFetchResult(
            image = bitmap.asImage(),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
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

        val STATIC_IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif",
        )
    }
}
