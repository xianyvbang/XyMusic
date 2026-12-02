package cn.xybbz.config.info

import cn.xybbz.platform.ContextWrapper
import cn.xybbz.platform.constants.PlatformConstants
import platform.Foundation.NSBundle
import platform.UIKit.UIDevice

/**
 * iOS 端属于移动端。
 */
internal actual val platformIsDesktop: Boolean = false

actual fun getPlatformInfo(contextWrapper: ContextWrapper): PlatformInfo {
    val device = UIDevice.currentDevice
    val bundle = NSBundle.mainBundle

    val appName = bundle.objectForInfoDictionaryKey("CFBundleDisplayName") as? String
        ?: bundle.objectForInfoDictionaryKey("CFBundleName") as? String
        ?: PlatformConstants.APP_NAME

    val deviceName = device.name.ifBlank {
        device.model
    }

    val platformName = device.systemName()
    val platformVersion = (bundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String)
        ?: (bundle.objectForInfoDictionaryKey("CFBundleVersion") as? String)
        ?: device.systemVersion

    return PlatformInfo(
        appName = appName,
        deviceName = deviceName,
        platformName = platformName,
        platformVersion = platformVersion
    )
}
