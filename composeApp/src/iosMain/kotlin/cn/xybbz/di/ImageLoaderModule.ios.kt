package cn.xybbz.di

import cn.xybbz.platform.ContextWrapper
import cn.xybbz.platform.PlatformCacheDirectoryNames
import coil3.ImageLoader
import coil3.PlatformContext
import kotlinx.cinterop.ExperimentalForeignApi
import okio.Path.Companion.toPath
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

@Module
@Configuration
actual class ImageLoaderModule {
    @Single
    actual fun imageLoader(contextWrapper: ContextWrapper): ImageLoader {
        // 图片缓存放到应用 Caches 目录下的 assets/image。
        val imageCacheRoot = iosCachesDirectory() + "/" + PlatformCacheDirectoryNames.ASSETS
        return buildImageLoader(
            platformContext = PlatformContext.INSTANCE,
            diskCacheDirectory = "$imageCacheRoot/image".toPath(),
        )
    }
}

/**
 * 获取 iOS 应用 Caches 目录。
 *
 * @return Caches 目录的绝对路径。
 */
@OptIn(ExperimentalForeignApi::class)
private fun iosCachesDirectory(): String {
    val url = NSFileManager.defaultManager.URLForDirectory(
        directory = NSCachesDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = false,
        error = null,
    )
    return requireNotNull(url?.path)
}
