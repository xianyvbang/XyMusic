package cn.xybbz.config

import cn.xybbz.config.info.PlatformInfo

/**
 * 当前平台播放时是否需要加载相似歌曲和歌手热门歌曲推荐数据。
 *
 * 桌面端不加载，移动端加载，统一由平台开关派生。
 */
val ifLoadPlayerRecommendation: Boolean
    get() = !PlatformInfo.isDesktopPlatform
