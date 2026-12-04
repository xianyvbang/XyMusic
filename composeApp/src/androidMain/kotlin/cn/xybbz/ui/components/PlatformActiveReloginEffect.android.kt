package cn.xybbz.ui.components

import androidx.compose.runtime.Composable
import cn.xybbz.startup.SessionCoordinator

@Composable
actual fun PlatformActiveReloginEffect(sessionCoordinator: SessionCoordinator) {
    LifecycleEffect(
        onPause = {
            // 移动端退到后台会冻结进程与网络，记录时间并中断进行中的登录
            sessionCoordinator.markAppInactive()
            sessionCoordinator.interruptLoginOnMobileBackground()
        },
        onResume = sessionCoordinator::requestReloginOnMobileAppActive
    )
}
