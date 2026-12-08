package cn.xybbz.music

import uk.co.caprica.vlcj.factory.discovery.provider.DiscoveryDirectoryProvider
import uk.co.caprica.vlcj.factory.discovery.provider.DiscoveryProviderPriority
import java.io.File

/**
 * 参考 mediamp 的实现，直接从 Compose Desktop 的 app resources 中发现 VLC 本地库目录。
 */
class ComposeResourcesDiscoveryDirectoryProvider : DiscoveryDirectoryProvider {

    // 随包的 VLC 目录优先于系统安装目录，显式设置的环境变量优先级更高。
    override fun priority(): Int = DiscoveryProviderPriority.APP_DIR

    override fun directories(): Array<String> {
        val path = System.getProperty("compose.application.resources.dir")
            ?.takeIf { it.isNotBlank() }
            ?: return emptyArray()
        val libs = File(path).resolve("lib")
        if (!libs.isDirectory) {
            return emptyArray()
        }
        return arrayOf(libs.absolutePath)
    }

    override fun supported(): Boolean = true
}
