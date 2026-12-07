package cn.xybbz.ui.windows

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.geometry.Rect
import cn.xybbz.platform.utils.Log
import com.sun.jna.CallbackReference
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.LPARAM
import com.sun.jna.platform.win32.WinDef.LRESULT
import com.sun.jna.platform.win32.WinDef.RECT
import com.sun.jna.platform.win32.WinDef.WPARAM
import com.sun.jna.platform.win32.WinUser
import org.jetbrains.skiko.GraphicsApi
import org.jetbrains.skiko.SkiaLayer
import java.awt.BorderLayout
import java.awt.Container
import java.awt.EventQueue
import java.awt.Frame
import javax.swing.JComponent
import kotlin.math.max

/** Windows 窗口边界和最大化状态的日志标签。 */
private const val WINDOWS_WINDOW_TAG = "WindowsWindow"

internal class WindowsWindowChromeController(
    private val window: ComposeWindow,
    private val onCloseRequest: () -> Unit,
) : DesktopWindowChromeController, WinUser.WindowProc {
    private val user32 = User32.INSTANCE
    private var hwnd: HWND? = null
    private var originalWndProc: Pointer? = null
    private var callbackPointer: Pointer? = null
    private var skiaLayerProcedure: SkiaLayerWindowProcedure? = null
    private var installed = false

    private var titleBarBounds: Rect = Rect.Zero
    private val draggableAreaBounds = mutableMapOf<String, Rect>()
    private var minimizeButtonBounds: Rect = Rect.Zero
    private var maximizeButtonBounds: Rect = Rect.Zero
    private var closeButtonBounds: Rect = Rect.Zero
    private var maximizedState by mutableStateOf(false)
    /** 最近一次已记录的最大化输入，避免 WM_GETMINMAXINFO 高频刷屏。 */
    private var lastLoggedMaximizeBounds: String? = null

    override val isMaximized: Boolean
        get() = maximizedState

    override val windowInsets: WindowInsets = WindowInsets(left = 0, top = 0, right = 0, bottom = 0)

    override var titleBarHitTestOwner: DesktopWindowTitleBarHitTestOwner? = null
        private set

    override var isTitleBarHitTestEnabled: Boolean = false
        private set

    fun install() {
        if (installed) return

        val componentPointer = Native.getComponentPointer(window) ?: return
        val nativeHwnd = HWND(componentPointer)
        hwnd = nativeHwnd
        syncMaximizedState()
        applyWindowStyle(nativeHwnd)
        extendFrameIntoClientArea(nativeHwnd)

        originalWndProc = user32.GetWindowLongPtr(nativeHwnd, WinUser.GWL_WNDPROC).toPointer()
        callbackPointer = CallbackReference.getFunctionPointer(this)
        user32.SetWindowLongPtr(nativeHwnd, WinUser.GWL_WNDPROC, callbackPointer)
        installSkiaLayerProcedureIfNeeded()
        installed = true
    }

    fun dispose() {
        val nativeHwnd = hwnd
        val previousWndProc = originalWndProc
        skiaLayerProcedure?.dispose()
        skiaLayerProcedure = null
        if (installed && nativeHwnd != null && previousWndProc != null) {
            user32.SetWindowLongPtr(nativeHwnd, WinUser.GWL_WNDPROC, previousWndProc)
        }
        installed = false
        hwnd = null
        originalWndProc = null
        callbackPointer = null
        titleBarHitTestOwner = null
        isTitleBarHitTestEnabled = false
    }

    override fun callback(
        hwnd: HWND,
        uMsg: Int,
        wParam: WPARAM,
        lParam: LPARAM,
    ): LRESULT {
        return when (uMsg) {
            WindowsChromeConstants.WM_NCCALCSIZE -> {
                if (wParam.toLong() != 0L) {
                    LRESULT(0)
                } else {
                    callOriginal(hwnd, uMsg, wParam, lParam)
                }
            }
            WindowsChromeConstants.WM_NCHITTEST -> LRESULT(hitTest(lParam).toLong())
            WindowsChromeConstants.WM_GETMINMAXINFO -> {
                if (updateMinMaxInfo(hwnd, lParam)) {
                    LRESULT(0)
                } else {
                    callOriginal(hwnd, uMsg, wParam, lParam)
                }
            }
            WinUser.WM_SIZE -> {
                val wasMaximized = maximizedState
                syncMaximizedState()
                val result = callOriginal(hwnd, uMsg, wParam, lParam)
                if (wasMaximized != maximizedState) {
                    logWindowBoundsAfterSizeChange(hwnd)
                }
                result
            }
            WinUser.WM_SYSCOMMAND -> {
                if ((wParam.toInt() and 0xFFF0) == WindowsChromeConstants.SC_CLOSE) {
                    close()
                    LRESULT(0)
                } else {
                    callOriginal(hwnd, uMsg, wParam, lParam)
                }
            }
            else -> callOriginal(hwnd, uMsg, wParam, lParam)
        }
    }

    override fun updateTitleBarBounds(bounds: Rect) {
        titleBarBounds = bounds
        installSkiaLayerProcedureIfNeeded()
    }

    override fun updateDraggableAreaBounds(targetId: String, bounds: Rect) {
        draggableAreaBounds[targetId] = bounds
        installSkiaLayerProcedureIfNeeded()
    }

    override fun removeDraggableAreaBounds(targetId: String) {
        draggableAreaBounds.remove(targetId)
    }

    override fun updateMinimizeButtonBounds(bounds: Rect) {
        minimizeButtonBounds = bounds
    }

    override fun updateMaximizeButtonBounds(bounds: Rect) {
        maximizeButtonBounds = bounds
    }

    override fun updateCloseButtonBounds(bounds: Rect) {
        closeButtonBounds = bounds
    }

    override fun setTitleBarHitTestOwner(hitTestOwner: DesktopWindowTitleBarHitTestOwner?) {
        titleBarHitTestOwner = hitTestOwner
    }

    override fun setTitleBarHitTestEnabled(enabled: Boolean) {
        isTitleBarHitTestEnabled = enabled
    }

    override fun minimize() {
        hwnd?.let { nativeHwnd ->
            user32.ShowWindow(nativeHwnd, WinUser.SW_MINIMIZE)
        }
    }

    override fun toggleMaximize() {
        val nativeHwnd = hwnd ?: return
        syncMaximizedState()
        val showCommand = if (isMaximized) {
            WinUser.SW_RESTORE
        } else {
            WinUser.SW_MAXIMIZE
        }
        user32.ShowWindow(nativeHwnd, showCommand)
        syncMaximizedState()
    }

    override fun close() {
        onCloseRequest()
    }

    private fun applyWindowStyle(nativeHwnd: HWND) {
        val style = user32.GetWindowLong(nativeHwnd, WinUser.GWL_STYLE)
        user32.SetWindowLong(
            nativeHwnd,
            WinUser.GWL_STYLE,
            style or WindowsChromeConstants.FRAME_STYLE
        )
        user32.SetWindowPos(
            nativeHwnd,
            null,
            0,
            0,
            0,
            0,
            WinUser.SWP_NOMOVE or
                WinUser.SWP_NOSIZE or
                WinUser.SWP_NOZORDER or
                WinUser.SWP_FRAMECHANGED
        )
    }

    private fun extendFrameIntoClientArea(nativeHwnd: HWND) {
        runCatching {
            DwmApiProvider.instance.DwmExtendFrameIntoClientArea(
                nativeHwnd,
                DwmMargins(cyTopHeight = 1)
            )
        }
    }

    private fun installSkiaLayerProcedureIfNeeded() {
        if (skiaLayerProcedure != null) return
        skiaLayerProcedure = window.findSkiaLayer()?.let { skiaLayer ->
            SkiaLayerWindowProcedure(
                skiaLayer = skiaLayer,
                hitTest = ::hitTest
            )
        }
    }

    private fun hitTest(lParam: LPARAM): Int {
        val nativeHwnd = hwnd ?: return WindowsChromeConstants.HTCLIENT
        val screenX = signedLowWord(lParam.toLong())
        val screenY = signedHighWord(lParam.toLong())
        val windowRect = RECT()
        user32.GetWindowRect(nativeHwnd, windowRect)

        if (!isMaximized) {
            val resizeHit = hitTestResizeBorder(screenX, screenY, windowRect)
            if (resizeHit != WindowsChromeConstants.HTCLIENT) {
                return resizeHit
            }
        }

        val clientX = (screenX - windowRect.left).toFloat()
        val clientY = (screenY - windowRect.top).toFloat()

        if (
            maximizeButtonBounds.contains(clientX, clientY) ||
            minimizeButtonBounds.contains(clientX, clientY) ||
            closeButtonBounds.contains(clientX, clientY)
        ) {
            return WindowsChromeConstants.HTCLIENT
        }

        val inDraggableArea =
            titleBarBounds.contains(clientX, clientY) ||
                draggableAreaBounds.values.any { bounds -> bounds.contains(clientX, clientY) }

        if (!inDraggableArea) {
            return WindowsChromeConstants.HTCLIENT
        }

        if (
            isTitleBarHitTestEnabled &&
            titleBarHitTestOwner?.hitTest(clientX, clientY) == true
        ) {
            return WindowsChromeConstants.HTCLIENT
        }

        return WindowsChromeConstants.HTCAPTION
    }

    private fun hitTestResizeBorder(
        screenX: Int,
        screenY: Int,
        windowRect: RECT,
    ): Int {
        val frameSize = resizeBorderSize()
        val onLeft = screenX >= windowRect.left && screenX < windowRect.left + frameSize
        val onRight = screenX < windowRect.right && screenX >= windowRect.right - frameSize
        val onTop = screenY >= windowRect.top && screenY < windowRect.top + frameSize
        val onBottom = screenY < windowRect.bottom && screenY >= windowRect.bottom - frameSize

        return when {
            onTop && onLeft -> WindowsChromeConstants.HTTOPLEFT
            onTop && onRight -> WindowsChromeConstants.HTTOPRIGHT
            onBottom && onLeft -> WindowsChromeConstants.HTBOTTOMLEFT
            onBottom && onRight -> WindowsChromeConstants.HTBOTTOMRIGHT
            onLeft -> WindowsChromeConstants.HTLEFT
            onRight -> WindowsChromeConstants.HTRIGHT
            onTop -> WindowsChromeConstants.HTTOP
            onBottom -> WindowsChromeConstants.HTBOTTOM
            else -> WindowsChromeConstants.HTCLIENT
        }
    }

    private fun updateMinMaxInfo(nativeHwnd: HWND, lParam: LPARAM): Boolean {
        return runCatching {
            val monitor = user32.MonitorFromWindow(nativeHwnd, WinUser.MONITOR_DEFAULTTONEAREST)
                ?: run {
                    Log.w(WINDOWS_WINDOW_TAG, "无法获取窗口所在显示器，WM_GETMINMAXINFO 将交由原窗口过程处理")
                    return@runCatching false
                }
            val monitorInfo = WinUser.MONITORINFO()
            if (!user32.GetMonitorInfo(monitor, monitorInfo).booleanValue()) {
                Log.w(WINDOWS_WINDOW_TAG, "无法读取显示器工作区，WM_GETMINMAXINFO 将交由原窗口过程处理")
                return@runCatching false
            }

            val monitorRect = monitorInfo.rcMonitor
            val workRect = monitorInfo.rcWork
            // LPARAM.toPointer() creates an opaque constant pointer; Structure needs a shareable pointer.
            val minMaxInfo = MinMaxInfo(Pointer(lParam.toLong())).apply { read() }
            minMaxInfo.ptMaxPosition.x = workRect.left - monitorRect.left
            minMaxInfo.ptMaxPosition.y = workRect.top - monitorRect.top
            minMaxInfo.ptMaxSize.x = workRect.right - workRect.left
            minMaxInfo.ptMaxSize.y = workRect.bottom - workRect.top
            minMaxInfo.ptMaxTrackSize.x = minMaxInfo.ptMaxSize.x
            minMaxInfo.ptMaxTrackSize.y = minMaxInfo.ptMaxSize.y
            minMaxInfo.write()
            logMinMaxInfo(nativeHwnd, monitorRect, workRect, minMaxInfo)
            true
        }.onFailure { error ->
            Log.w(WINDOWS_WINDOW_TAG, "读取或写入最大化边界失败，WM_GETMINMAXINFO 将交由原窗口过程处理", error)
        }.getOrElse { false }
    }

    /** 记录最大化计算输入、输出和 JVM 可见的 DPI 坐标信息。 */
    private fun logMinMaxInfo(
        nativeHwnd: HWND,
        monitorRect: RECT,
        workRect: RECT,
        minMaxInfo: MinMaxInfo,
    ) {
        val graphicsConfiguration = runCatching { window.graphicsConfiguration }.getOrNull()
        val transform = graphicsConfiguration?.defaultTransform
        val dpi = queryWindowsWindowDpi(nativeHwnd)
        val monitorBounds = monitorRect.toBoundsText()
        val workBounds = workRect.toBoundsText()
        val graphicsBounds = graphicsConfiguration?.bounds?.toString() ?: "unknown"
        val awtScale = transform?.let { "${it.scaleX}x${it.scaleY}" } ?: "unknown"
        val signature = "$monitorBounds|$workBounds|$dpi|$graphicsBounds|$awtScale"
        if (signature == lastLoggedMaximizeBounds) {
            return
        }
        lastLoggedMaximizeBounds = signature

        val nativeRect = RECT()
        val nativeBounds = if (user32.GetWindowRect(nativeHwnd, nativeRect)) {
            nativeRect.toBoundsText()
        } else {
            "unknown"
        }
        Log.i(
            WINDOWS_WINDOW_TAG,
            "WM_GETMINMAXINFO 最大化边界 monitor=$monitorBounds work=$workBounds " +
                "nativeWindow=$nativeBounds windowDpi=${dpi ?: "unknown"} " +
                "awtBounds=$graphicsBounds awtScale=$awtScale " +
                "maxPosition=${minMaxInfo.ptMaxPosition.x},${minMaxInfo.ptMaxPosition.y} " +
                "maxSize=${minMaxInfo.ptMaxSize.x}x${minMaxInfo.ptMaxSize.y} " +
                "maxTrackSize=${minMaxInfo.ptMaxTrackSize.x}x${minMaxInfo.ptMaxTrackSize.y}"
        )
    }

    /** 记录 Windows 完成最大化或还原后的原生窗口矩形。 */
    private fun logWindowBoundsAfterSizeChange(nativeHwnd: HWND) {
        val nativeRect = RECT()
        val nativeBounds = if (user32.GetWindowRect(nativeHwnd, nativeRect)) {
            nativeRect.toBoundsText()
        } else {
            "unknown"
        }
        val graphicsConfiguration = runCatching { window.graphicsConfiguration }.getOrNull()
        val transform = graphicsConfiguration?.defaultTransform
        val dpi = queryWindowsWindowDpi(nativeHwnd)
        Log.i(
            WINDOWS_WINDOW_TAG,
            "窗口最大化状态变化 maximized=$maximizedState nativeWindow=$nativeBounds " +
                "awtWindow=${window.x},${window.y},${window.width}x${window.height} " +
                "windowDpi=${dpi ?: "unknown"} " +
                "awtScale=${transform?.let { "${it.scaleX}x${it.scaleY}" } ?: "unknown"}"
        )
    }

    /** 将 Win32 矩形格式化为左、上、右、下坐标。 */
    private fun RECT.toBoundsText(): String {
        return "[$left,$top,$right,$bottom]"
    }

    private fun callOriginal(
        hwnd: HWND,
        uMsg: Int,
        wParam: WPARAM,
        lParam: LPARAM,
    ): LRESULT {
        val previousWndProc = originalWndProc
        return if (previousWndProc != null && Pointer.nativeValue(previousWndProc) != 0L) {
            user32.CallWindowProc(previousWndProc, hwnd, uMsg, wParam, lParam)
        } else {
            user32.DefWindowProc(hwnd, uMsg, wParam, lParam)
        }
    }

    private fun resizeBorderSize(): Int {
        return max(
            user32.GetSystemMetrics(WinUser.SM_CXSIZEFRAME),
            user32.GetSystemMetrics(WindowsChromeConstants.SM_CYFRAME)
        ) + user32.GetSystemMetrics(WindowsChromeConstants.SM_CXPADDEDBORDER)
    }

    private fun syncMaximizedState() {
        val nativeHwnd = hwnd
        maximizedState = if (nativeHwnd != null) {
            val placement = WinUser.WINDOWPLACEMENT()
            user32.GetWindowPlacement(nativeHwnd, placement).booleanValue() &&
                placement.showCmd == WinUser.SW_SHOWMAXIMIZED
        } else {
            (window.extendedState and Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH
        }
    }

    private fun Rect.contains(x: Float, y: Float): Boolean {
        return x >= left && x < right && y >= top && y < bottom
    }

    private fun signedLowWord(value: Long): Int {
        return (value and 0xFFFF).toShort().toInt()
    }

    private fun signedHighWord(value: Long): Int {
        return ((value shr 16) and 0xFFFF).toShort().toInt()
    }
}

private class SkiaLayerWindowProcedure(
    /** 安装和卸载原生消息处理及画布布局的绘图层。 */
    private val skiaLayer: SkiaLayer,
    private val hitTest: (LPARAM) -> Int,
) : WinUser.WindowProc {
    private val user32 = User32.INSTANCE
    private val contentHwnd = HWND(Native.getComponentPointer(skiaLayer.canvas))
    private val originalWndProc: Pointer? =
        user32.GetWindowLongPtr(contentHwnd, WinUser.GWL_WNDPROC).toPointer()
    private val callbackPointer: Pointer = CallbackReference.getFunctionPointer(this)
    private var installed = false
    /**
     * Skiko 0.9.37.4 的 Direct3D 后端会在 reshape 中先绘制，再验证子画布布局。
     * AWT 在 reshape 内写入新宽高后同步通知布局失效，此时可以先让 Skia 更新画布和场景尺寸。
     */
    private val resizeLayout = object : BorderLayout() {
        /** 记录绘图层的逻辑尺寸，子画布在分数缩放时可能多占一个像素。 */
        private var lastSize = skiaLayer.size

        /** 在事件线程按新尺寸布局，让 Direct3D 随后的首次绘制覆盖整个窗口。 */
        override fun invalidateLayout(target: Container) {
            if (!EventQueue.isDispatchThread() || !skiaLayer.isShowing ||
                skiaLayer.renderApi != GraphicsApi.DIRECT3D
            ) {
                return
            }
            // 先缓存新尺寸，防止子画布调整边界时再次触发父层布局。
            val size = target.size
            if (size == lastSize) return
            lastSize = size
            skiaLayer.doLayout()
        }
    }

    init {
        // SkiaLayer 自己实现 doLayout，仅在没有布局管理器时接入失效通知。
        if (skiaLayer.layout == null) {
            skiaLayer.layout = resizeLayout
        }
        user32.SetWindowLongPtr(contentHwnd, WinUser.GWL_WNDPROC, callbackPointer)
        installed = true
    }

    override fun callback(
        hwnd: HWND,
        uMsg: Int,
        wParam: WPARAM,
        lParam: LPARAM,
    ): LRESULT {
        return when (uMsg) {
            WindowsChromeConstants.WM_NCHITTEST -> {
                val result = hitTest(lParam)
                if (result == WindowsChromeConstants.HTCLIENT) {
                    LRESULT(WindowsChromeConstants.HTCLIENT.toLong())
                } else {
                    LRESULT(WindowsChromeConstants.HTTRANSPARENT.toLong())
                }
            }
            else -> callOriginal(hwnd, uMsg, wParam, lParam)
        }
    }

    fun dispose() {
        if (skiaLayer.layout === resizeLayout) {
            skiaLayer.layout = null
        }
        val previousWndProc = originalWndProc
        if (installed && previousWndProc != null) {
            user32.SetWindowLongPtr(contentHwnd, WinUser.GWL_WNDPROC, previousWndProc)
        }
        installed = false
    }

    private fun callOriginal(
        hwnd: HWND,
        uMsg: Int,
        wParam: WPARAM,
        lParam: LPARAM,
    ): LRESULT {
        val previousWndProc = originalWndProc
        return if (previousWndProc != null && Pointer.nativeValue(previousWndProc) != 0L) {
            user32.CallWindowProc(previousWndProc, hwnd, uMsg, wParam, lParam)
        } else {
            user32.DefWindowProc(hwnd, uMsg, wParam, lParam)
        }
    }
}

private fun ComposeWindow.findSkiaLayer(): SkiaLayer? {
    return findComponent()
}

private inline fun <reified T : JComponent> Container.findComponent(): T? {
    return findComponent(T::class.java)
}

private fun <T : JComponent> Container.findComponent(klass: Class<T>): T? {
    val components = components.asSequence()
    return components.filter { klass.isInstance(it) }
        .ifEmpty {
            components.filterIsInstance<Container>()
                .mapNotNull { child -> child.findComponent(klass) }
        }
        .map { component -> klass.cast(component) }
        .firstOrNull()
}
