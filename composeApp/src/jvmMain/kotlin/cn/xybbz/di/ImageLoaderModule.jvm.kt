package cn.xybbz.di

import cn.xybbz.platform.ContextWrapper
import cn.xybbz.platform.PlatformCacheDirectoryNames
import coil3.ImageLoader
import coil3.PlatformContext
import okio.Path.Companion.toOkioPath
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single
import java.io.File

@Module
@Configuration
actual class ImageLoaderModule {
    @Single
    actual fun imageLoader(contextWrapper: ContextWrapper): ImageLoader {
        // 图片缓存统一放到可重建缓存根目录下的 assets/image。
        val imageCacheRoot = File(contextWrapper.cacheDirectory, PlatformCacheDirectoryNames.ASSETS)
        return buildImageLoader(
            platformContext = PlatformContext.INSTANCE,
            diskCacheDirectory = File(imageCacheRoot, "image").toOkioPath(),
        )
    }
}
