package cn.xybbz.di

import cn.xybbz.platform.ContextWrapper
import cn.xybbz.platform.PlatformCacheDirectoryNames
import coil3.ImageLoader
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
        // 沿用 externalCacheDir 优先、否则 cacheDir 的默认缓存根目录，图片缓存放到 assets/image。
        val appCacheDirectory =
            contextWrapper.context.externalCacheDir ?: contextWrapper.context.cacheDir
        val imageCacheRoot = File(appCacheDirectory, PlatformCacheDirectoryNames.ASSETS)
        return buildImageLoader(
            platformContext = contextWrapper.context,
            diskCacheDirectory = File(imageCacheRoot, "image").toOkioPath(),
        )
    }
}
