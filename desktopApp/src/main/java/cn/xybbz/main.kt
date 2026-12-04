package cn.xybbz

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import cn.xybbz.config.setting.JvmAutoStartManager
import cn.xybbz.common.enums.PlayStateEnum
import cn.xybbz.config.music.MusicCommonController
import cn.xybbz.config.setting.SettingsManager
import cn.xybbz.di.initKoin
import cn.xybbz.proxy.JvmReverseProxyServer
import cn.xybbz.ui.windows.DesktopWindowDecorators
import cn.xybbz.ui.windows.DesktopWindowFrameState
import cn.xybbz.ui.windows.DesktopWindowTitleBarHitTestOwner
import cn.xybbz.ui.windows.LocalDesktopParentWindow
import cn.xybbz.ui.windows.LocalDesktopWindowChromeController
import cn.xybbz.ui.windows.LocalDesktopWindowDecorators
import cn.xybbz.ui.windows.LocalDesktopWindowFrameState
import cn.xybbz.ui.windows.rememberWindowsWindowChromeController
import cn.xybbz.ui.xy.LocalModalSideSheetContent
import io.github.vinceglb.filekit.FileKit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.awt.EventQueue
import java.awt.TrayIcon
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import javax.swing.JFrame
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.app_name
import xymusic.composeapp.generated.resources.logo_new
import xymusic.composeapp.generated.resources.window_title_paused
import xymusic.composeapp.generated.resources.window_title_playing

/**
 * JVM 桌面端应用入口。
 */
fun main() {
    // FileKit 需要在桌面应用启动前初始化 appId，用于解析平台目录和原生文件弹窗能力。
    FileKit.init(appId = "cn.xybbz")
    // Koin 只注册依赖，真正的启动初始化在 App/StartupViewModel 内异步执行。
    val koinApplication = initKoin {}
    // 窗口关闭行为需要读取桌面端启动设置，这里直接从 Koin 取设置管理器。
    val settingsManager = koinApplication.koin.get<SettingsManager>()
    // 托盘菜单需要直接控制播放，这里拿到全局播放控制器。
    val musicController = koinApplication.koin.get<MusicCommonController>()

    // 防止多个窗口关闭入口重复释放同一批应用级资源。
    var isClosing = false
    // 主窗口与托盘图标需要在关闭回调与托盘菜单之间共享。
    var mainWindow: ComposeWindow? = null
    var trayIcon: TrayIcon? = null

    application {
        // 真正退出应用：先立即隐藏窗口给出反馈，再在后台线程释放原生资源，
        // 最后回到 AWT 事件线程结束桌面事件循环。
        // 若在事件线程上同步做托盘移除、Netty 停服和 Koin 析构，界面会冻结一两秒。
        val exitApplicationSafely: () -> Unit = {
            if (!isClosing) {
                isClosing = true
                // 立刻隐藏窗口：视觉上关闭动作即时完成，不再等待后台清理。
                // 关闭流程可能被多个入口触发，窗口先被销毁时忽略异常。
                runCatching { mainWindow?.isVisible = false }
                Thread({
                    try {
                        DesktopTray.dispose(trayIcon)
                        trayIcon = null
                        try {
                            JvmReverseProxyServer.stop()
                        } finally {
                            koinApplication.close()
                        }
                    } finally {
                        // 结束事件循环必须在 AWT 线程执行，避免 Compose 状态被跨线程修改。
                        EventQueue.invokeLater { exitApplication() }
                    }
                }, "app-exit").apply { isDaemon = true }.start()
            }
        }

        // 从托盘恢复主窗口，并处理最小化状态。
        val showMainWindow: () -> Unit = {
            mainWindow?.let { window ->
                window.isVisible = true
                if ((window.extendedState and JFrame.ICONIFIED) != 0) {
                    window.extendedState = JFrame.NORMAL
                }
                window.toFront()
                window.requestFocus()
            }
        }

        // 托盘图标在应用启动后常驻安装，右键菜单始终可用，与“关闭窗口最小化到托盘”设置解耦。
        val installTrayIfNeeded: () -> Unit = {
            if (trayIcon == null && DesktopTray.isSupported()) {
                trayIcon = DesktopTray.install(
                    onShowWindow = showMainWindow,
                    onExit = exitApplicationSafely,
                    // 播放/暂停：正在播放或加载中则暂停，否则在存在当前歌曲时继续播放。
                    onPlayPause = {
                        val playState = musicController.state
                        if (playState == PlayStateEnum.Playing || playState == PlayStateEnum.Loading) {
                            musicController.pause()
                        } else if (musicController.musicInfo != null) {
                            musicController.resume()
                        }
                    },
                    onPrevious = musicController::seekToPrevious,
                    onNext = musicController::seekToNext,
                )
            }
        }

        // 关闭窗口：开启“最小化到托盘”时隐藏窗口，否则直接退出应用。
        // 托盘图标与菜单不受该设置影响，始终常驻。
        val requestCloseWindow: () -> Unit = {
            if (!isClosing) {
                val window = mainWindow
                val minimizeToTray = settingsManager.get().ifMinimizeToTray
                if (window != null && minimizeToTray && trayIcon != null) {
                    window.isVisible = false
                } else {
                    exitApplicationSafely()
                }
            }
        }

        val windowState = rememberWindowState(width = 1280.dp, height = 720.dp)

        Window(
            onCloseRequest = requestCloseWindow,
            undecorated = true,
            resizable = true,
            title = "XyMusic",
            state = windowState,
            // 窗口与任务栏图标使用应用 logo，避免显示 Compose 默认图标。
            icon = painterResource(Res.drawable.logo_new),
//            alwaysOnTop = true,
        ) {
            // 应用名称，暂停时作为窗口标题的展示内容
            val appName = stringResource(Res.string.app_name)
            // 播放状态与当前歌曲，用于实时刷新窗口标题
            val playState by musicController.stateFlow.collectAsState()
            val currentMusic by musicController.musicInfoFlow.collectAsState()
            // 窗口标题：播放中为“正在播放-歌曲名”，暂停时为“已暂停-应用名称”，其余状态保持默认
            val windowTitle = when (playState) {
                PlayStateEnum.Playing -> {
                    val songName = currentMusic?.name?.takeIf { it.isNotBlank() }
                    if (songName == null) {
                        "XyMusic"
                    } else {
                        "${stringResource(Res.string.window_title_playing)}-$songName"
                    }
                }

                PlayStateEnum.Pause -> "${stringResource(Res.string.window_title_paused)}-$appName"

                else -> "XyMusic"
            }
            LaunchedEffect(windowTitle) {
                window.title = windowTitle
            }

            DisposableEffect(window) {
                mainWindow = window
                onDispose {
                    if (mainWindow === window) {
                        mainWindow = null
                    }
                    DesktopTray.dispose(trayIcon)
                    trayIcon = null
                }
            }

            val chromeController = rememberWindowsWindowChromeController(
                window = window,
                onCloseRequest = requestCloseWindow
            )
            var isWindowFocused by remember(window) {
                mutableStateOf(window.isFocused)
            }

            DisposableEffect(window) {
                val focusListener = object : WindowFocusListener {
                    override fun windowGainedFocus(event: WindowEvent) {
                        isWindowFocused = true
                    }

                    override fun windowLostFocus(event: WindowEvent) {
                        isWindowFocused = false
                    }
                }
                window.addWindowFocusListener(focusListener)
                isWindowFocused = window.isFocused
                onDispose {
                    window.removeWindowFocusListener(focusListener)
                }
            }

            LaunchedEffect(Unit) {
                // 托盘图标在应用启动时即安装并常驻，保证右键菜单始终可用。
                installTrayIfNeeded()
                // 窗口首帧先渲染，再后台拉起本地代理服务，避免代理绑定端口阻塞桌面窗口显示。
                withContext(Dispatchers.IO) {
                    JvmReverseProxyServer.start()
                    // 已开启开机自启时重新写入启动项，保证应用更新或移动后启动路径仍然有效。
                    if (settingsManager.get().ifAutoStart) {
                        JvmAutoStartManager.setEnabled(true)
                    }
                }
            }

            CompositionLocalProvider(
                // JVM 桌面端统一给通用 LazyColumn 显示右侧滚动条。
                LocalModalSideSheetContent provides true,
                // 原生文件/目录选择器需要 parent window，避免弹窗落在主窗口后面。
                LocalDesktopParentWindow provides window,
                LocalDesktopWindowChromeController provides chromeController,
                // WindowDraggableArea 只能在 desktopApp 入口侧拿到，这里向 composeApp 注入拖拽包装能力。
                LocalDesktopWindowDecorators provides object : DesktopWindowDecorators {
                    @Composable
                    //todo 这里的东西没有生效
                    override fun DraggableArea(
                        content: @Composable () -> Unit,
                        hitTestOwner: DesktopWindowTitleBarHitTestOwner?,
                    ) {
                        content()
                    }
                },
                // 窗口控制行为同样从桌面入口下发，标题栏 UI 只消费状态与回调。
                LocalDesktopWindowFrameState provides DesktopWindowFrameState(
                    isMaximized = chromeController.isMaximized,
                    isFocused = isWindowFocused,
                    onMinimize = {
                        chromeController.minimize()
                    },
                    onToggleMaximize = {
                        chromeController.toggleMaximize()
                    },
                    onClose = {
                        chromeController.close()
                    }
                )
            ) {
                App()
            }
        }
    }
}
