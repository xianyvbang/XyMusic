package cn.xybbz.config.info

import cn.xybbz.platform.ContextWrapper

data class PlatformInfo(
    //应用名称
    val appName:String,
    //设备名称
    val deviceName: String,
    //平台类型名称
    val platformName: String,
    //平台版本号
    val platformVersion: String
) {
    companion object {
        /**
         * 当前运行平台是否为桌面端（JVM）。
         *
         * 项目内所有「桌面端 vs 移动端」的布尔差异统一由此派生，
         * 避免为每种行为单独声明一份平台属性。
         */
        val isDesktopPlatform: Boolean
            get() = platformIsDesktop
    }
}

//获得平台信息
expect fun getPlatformInfo(contextWrapper: ContextWrapper): PlatformInfo

/**
 * 各平台是否为桌面端（JVM）。
 */
internal expect val platformIsDesktop: Boolean
