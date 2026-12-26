package com.github.wangbo96.liquidplayer

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.video.VideoFrameDecoder
import com.github.wangbo96.liquidplayer.data.media.SmartVideoThumbnailFetcher

/**
 * Liquid Player 应用入口。
 * 负责初始化全局轻量容器 [AppContainer]，并为 Coil 3 注册视频帧缩略图解码器，
 * 保证本地视频封面在 Release 混淆后仍可稳定解码加载。
 */
class LiquidApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                // 优先使用智能预览抽帧器（避开第 0 帧暗帧 + FFmpeg 兜底解析 .avi 等冷门格式）
                add(SmartVideoThumbnailFetcher.Factory(this@LiquidApplication))
                add(VideoFrameDecoder.Factory())
            }
            .build()
    }

    companion object {
        /**
         * 便捷获取全局 [AppContainer]（在测试或非标准 Context 场景下回退按需构造）。
         */
        fun containerOf(context: Context): AppContainer {
            val app = context.applicationContext as? LiquidApplication
            return app?.container ?: AppContainer(context.applicationContext)
        }
    }
}
