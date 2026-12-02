package cn.xybbz.viewmodel

import cn.xybbz.platform.constants.PlatformConstants

/** JVM 端保持候选连接地址默认未选择。 */
actual val connectionDefaultUrlIndex: Int
    get() = PlatformConstants.INVALID_INDEX
