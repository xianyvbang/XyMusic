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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import cn.xybbz.config.setting.JvmAutoStartManager
import cn.xybbz.config.window.JvmWindowStateStore
import cn.xybbz.config.window.SavedWindowState
import cn.xybbz.common.enums.PlayStateEnum
import cn.xybbz.config.music.MusicCommonController
import cn.xybbz.config.setting.SettingsManager
import cn.xybbz.di.initKoin
import cn.xybbz.proxy.JvmReverseProxyServer
import cn.xybbz.ui.windows.DesktopWindowChromeController
import cn.xybbz.ui.windows.DesktopWindowDecorators
import cn.xybbz.ui.windows.DesktopWindowFrameState
import cn.xybbz.ui.windows.DesktopWindowTitleBarHitTestOwner
import cn.xybbz.ui.windows.configureWindowsDpiAwareness
import cn.xybbz.ui.windows.LocalDesktopParentWindow
import cn.xybbz.ui.windows.LocalDesktopWindowChromeController
import cn.xybbz.ui.windows.LocalDesktopWindowDecorators
import cn.xybbz.ui.windows.LocalDesktopWindowFrameState
import cn.xybbz.ui.windows.rememberWindowsWindowChromeController
import cn.xybbz.ui.xy.LocalModalSideSheetContent
import io.github.vinceglb.filekit.FileKit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.awt.EventQueue
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.TrayIcon
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import javax.swing.JFrame
import kotlin.math.roundToInt
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.app_name
import xymusic.composeapp.generated.resources.logo_new
import xymusic.composeapp.generated.resources.window_title_paused
import xymusic.composeapp.generated.resources.window_title_playing

/**
 * JVM 桌面端应用入口。
 */
fun main() {
    // 在初始化 AWT、Compose 窗口和文件选择器之前设置 Windows DPI 感知。
    configureWindowsDpiAwareness()
    // FileKit 需要在桌面应用启动前初始化 appId，用于解析平台目录和原生文件弹窗能力。
    FileKit.init(appId = "cn.xybbz")
    // Koin 只注册依赖，真正的启动初始化在 App/StartupViewModel 内异步执行。
    val koinApplication = initKoin {}
    // 窗口关闭行为需要读取桌面端启动设置，这里直接从 Koin 取设置管理器。
    val settingsManager = koinApplication.koin.get<SettingsManager>()
    // 托盘菜单需要直接控制播放，这里拿到全局播放控制器。
    val musicController = koinApplication.koin.get<MusicCommonController>()

    // 启动阶段同步读取一次上次窗口状态；DataStore 是异步 API，这里只阻塞这一次读取。
    val savedWindowState = runCatching {
        runBlocking { JvmWindowStateStore.load() }
    }.getOrNull()

    // 防止多个窗口关闭入口重复释放同一批应用级资源。
    var isClosing = false
    // 主窗口与托盘图标需要在关闭回调与托盘菜单之间共享。
    var mainWindow: ComposeWindow? = null
    var trayIcon: TrayIcon? = null
    // 窗口关闭前同步保存最后一次状态，避免防抖窗口内的变化丢失。
    var flushWindowState: (() -> Unit)? = null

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
                // 关闭/隐藏到托盘前先把当前窗口状态落盘。
                flushWindowState?.invoke()
                val window = mainWindow
                val minimizeToTray = settingsManager.get().ifMinimizeToTray
                if (window != null && minimizeToTray && trayIcon != null) {
                    window.isVisible = false
                } else {
                    exitApplicationSafely()
                }
            }
        }

        // 恢复上次窗口位置与尺寸；坐标缺失、或窗口已远离当前桌面时使用系统默认位置。
        // 远离桌面的判断由 isWindowAreaTooFarOffScreen 完成。
        val restoredPosition = run {
            val saved = savedWindowState
            val xDp = saved?.xDp
            val yDp = saved?.yDp
            if (saved != null && xDp != null && yDp != null && !isWindowAreaTooFarOffScreen(saved)) {
                WindowPosition(xDp.dp, yDp.dp)
            } else {
                // 没有位置记录或位置超出桌面太多时，交给系统决定（PlatformDefault）。
                WindowPosition.PlatformDefault
            }
        }
        // 上次最大化时先按正常状态创建窗口，等原生窗口控制器安装后再最大化，确保任务栏避让生效。
        val windowState = rememberWindowState(
            position = restoredPosition,
            size = savedWindowState?.let { DpSize(it.widthDp.dp, it.heightDp.dp) }
                ?: DpSize(1280.dp, 720.dp),
        )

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

            LaunchedEffect(chromeController) {
                // 上次保存的位置远离当前桌面（例如副屏被移除）时，清除已存坐标，
                // 后续统一按 WindowPosition.PlatformDefault 启动。
                val saved = savedWindowState
                if (saved != null && saved.xDp != null && isWindowAreaTooFarOffScreen(saved)) {
                    JvmWindowStateStore.save(saved.copy(xDp = null, yDp = null))
                }
                // 原生窗口控制器安装后再最大化，保证 WM_GETMINMAXINFO 的任务栏避让已生效。
                if (saved?.maximized == true) {
                    windowState.placement = WindowPlacement.Maximized
                }
            }

            // 监听位置、尺寸、最大化状态并防抖写入 DataStore，同时向关闭流程暴露同步刷盘入口。
            WindowStatePersistence(
                windowState = windowState,
                chromeController = chromeController,
                savedWindowState = savedWindowState,
                onFlushHandlerReady = { flushWindowState = it },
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
                        // 最大化状态由 Compose WindowState 驱动，避免与 AWT 窗口 placement 脱节。
                        windowState.placement = if (windowState.placement == WindowPlacement.Maximized) {
                            WindowPlacement.Floating
                        } else {
                            WindowPlacement.Maximized
                        }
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

/** 窗口状态保存防抖间隔（毫秒），避免拖动/缩放过程中高频写盘。 */
private const val WINDOW_STATE_SAVE_DEBOUNCE_MS = 300L

/** 窗口至少要有该比例的面积落在桌面上，否则视为位置失效。 */
private const val MIN_WINDOW_VISIBLE_AREA_RATIO = 0.5f

/**
 * 监听窗口状态变化并写入 DataStore。
 * 最大化/最小化时保留最近一次浮动状态，避免用最大化尺寸覆盖正常尺寸。
 */
@Composable
private fun WindowStatePersistence(
    windowState: WindowState,
    chromeController: DesktopWindowChromeController,
    savedWindowState: SavedWindowState?,
    onFlushHandlerReady: (() -> Unit) -> Unit,
) {
    // 最近一次“正常浮动”状态，最大化/最小化期间不更新。
    val lastNormalState = remember {
        mutableStateOf(savedWindowState?.copy(maximized = false))
    }

    LaunchedEffect(windowState, chromeController) {
        snapshotFlow {
            WindowSnapshot(
                size = windowState.size,
                position = windowState.position,
                maximized = chromeController.isMaximized,
                minimized = windowState.isMinimized,
            )
        }.collectLatest { snapshot ->
            // 手动防抖：新状态到来时取消上一次等待，只保存最后一次。
            delay(WINDOW_STATE_SAVE_DEBOUNCE_MS)
            if (!snapshot.maximized && !snapshot.minimized) {
                lastNormalState.value = snapshot.toSavedWindowState(maximized = false)
            }
            val state = lastNormalState.value
                ?.copy(maximized = snapshot.maximized)
                ?: snapshot.toSavedWindowState(snapshot.maximized)
            JvmWindowStateStore.save(state)
        }
    }

    val flush: () -> Unit = remember {
        {
            val maximized = chromeController.isMaximized
            val snapshot = WindowSnapshot(
                size = windowState.size,
                position = windowState.position,
                maximized = maximized,
                minimized = windowState.isMinimized,
            )
            val state = if (!maximized && !snapshot.minimized) {
                snapshot.toSavedWindowState(maximized = false)
            } else {
                lastNormalState.value?.copy(maximized = maximized)
                    ?: snapshot.toSavedWindowState(maximized)
            }
            // 关闭流程需要同步落盘，防止进程退出时异步写入被取消。
            runBlocking { JvmWindowStateStore.save(state) }
        }
    }
    DisposableEffect(flush) {
        onFlushHandlerReady(flush)
        onDispose { }
    }
}

/** 窗口状态快照，供持久化逻辑在 dp 单位下读取。 */
private data class WindowSnapshot(
    val size: DpSize,
    val position: WindowPosition,
    val maximized: Boolean,
    val minimized: Boolean,
)

/**
 * 把窗口快照转换为可持久化模型。
 * 当前窗口位置若已远离桌面，则清除坐标（null），下次启动改用 WindowPosition.PlatformDefault。
 */
private fun WindowSnapshot.toSavedWindowState(maximized: Boolean): SavedWindowState {
    val absolute = position as? WindowPosition.Absolute
    val xDp = absolute?.x?.value
    val yDp = absolute?.y?.value
    val offScreen = xDp == null || yDp == null || isWindowAreaTooFarOffScreen(
        xDp = xDp,
        yDp = yDp,
        widthDp = size.width.value,
        heightDp = size.height.value,
    )
    return SavedWindowState(
        xDp = if (offScreen) null else xDp,
        yDp = if (offScreen) null else yDp,
        widthDp = size.width.value,
        heightDp = size.height.value,
        maximized = maximized,
    )
}

/**
 * 判断保存的窗口是否远离桌面。
 * 通过窗口矩形与所有显示器矩形的交集面积占窗口面积的比例判断，
 * 低于阈值（例如窗口大部分在屏幕外）时视为位置失效。
 */
private fun isWindowAreaTooFarOffScreen(state: SavedWindowState): Boolean {
    val x = state.xDp ?: return true
    val y = state.yDp ?: return true
    return isWindowAreaTooFarOffScreen(x, y, state.widthDp, state.heightDp)
}

/**
 * 判断窗口矩形是否远离桌面：
 * 与所有显示器矩形交集的总面积占窗口面积的比例低于阈值时返回 true。
 */
private fun isWindowAreaTooFarOffScreen(
    xDp: Float,
    yDp: Float,
    widthDp: Float,
    heightDp: Float,
): Boolean {
    val windowRect = Rectangle(
        xDp.roundToInt(),
        yDp.roundToInt(),
        widthDp.roundToInt(),
        heightDp.roundToInt(),
    )
    val windowArea = windowRect.width.toLong() * windowRect.height.toLong()
    if (windowArea <= 0L) return true
    val visibleArea = GraphicsEnvironment.getLocalGraphicsEnvironment()
        .screenDevices
        .map { windowRect.intersection(it.defaultConfiguration.bounds) }
        .filterNot { it.isEmpty }
        .sumOf { it.width.toLong() * it.height.toLong() }
    return visibleArea.toDouble() / windowArea.toDouble() < MIN_WINDOW_VISIBLE_AREA_RATIO
}
