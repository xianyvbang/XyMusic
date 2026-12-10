package cn.xybbz.di

import cn.xybbz.platform.ContextWrapper
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.disk.DiskCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import okio.Path
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single

/**
 * 跨平台图片加载器模块。
 */
@Module
@Configuration
expect class ImageLoaderModule {

    @Single
    fun imageLoader(contextWrapper: ContextWrapper): ImageLoader
}

/**
 * 统一构建各平台共用的 Coil ImageLoader 配置。
 *
 * 网络层复用带认证插件的 Ktor 客户端，磁盘缓存目录由各平台传入。
 *
 * @param platformContext 平台上下文，Android 为 Context，JVM/iOS 为 PlatformContext.INSTANCE。
 * @param diskCacheDirectory 图片磁盘缓存目录。
 * @return 配置完成的图片加载器。
 */
internal fun buildImageLoader(
    platformContext: PlatformContext,
    diskCacheDirectory: Path,
): ImageLoader {
    return ImageLoader.Builder(platformContext).apply {
        components {
            // 封面请求在发送时读取 TokenServer 最新认证信息，不能绕开这个 HttpClient。
            add(KtorNetworkFetcherFactory(httpClient = { createImageHttpClient() }))
        }
        diskCache {
            DiskCache.Builder()
                .directory(diskCacheDirectory)
                .build()
        }
    }.build()
}
