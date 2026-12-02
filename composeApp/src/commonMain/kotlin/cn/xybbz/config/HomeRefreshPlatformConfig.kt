package cn.xybbz.config

import cn.xybbz.config.info.PlatformInfo

/**
 * 当前平台首页刷新是否加载歌单和统计等辅助远程数据。
 *
 * 桌面端不加载，移动端加载，统一由平台开关派生。
 */
val ifLoadHomeRefreshAuxiliaryData: Boolean
    get() = !PlatformInfo.isDesktopPlatform

/**
 * 当前平台登录后是否同步刷新服务端统计数量。
 *
 * 桌面端不刷新，移动端刷新，统一由平台开关派生。
 */
val ifSyncDataInfoCountAfterLogin: Boolean
    get() = !PlatformInfo.isDesktopPlatform
