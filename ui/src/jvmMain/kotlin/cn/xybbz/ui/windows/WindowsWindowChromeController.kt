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
    /** 缓存的绘图图层，用于在窗口尺寸变化消息内同步渲染。 */
    private var skiaLayer: SkiaLayer? = null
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
        skiaLayer = null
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
                    applyMaximizedClientInset(hwnd, lParam)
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
                // 在同一个尺寸消息内完成布局和渲染，避免 Direct3D 把上一帧拉伸铺满新窗口。
                syncSkiaLayerRenderNow()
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
        val layer = window.findSkiaLayer() ?: return
        skiaLayer = layer
        skiaLayerProcedure = SkiaLayerWindowProcedure(
            skiaLayer = layer,
            hitTest = ::hitTest
        )
    }

    /**
     * 在当前窗口尺寸消息内同步布局并渲染一帧。
     * 平台原生同步缩放已生效时由系统驱动出帧，这里直接跳过，避免两端互相等待。
     */
    private fun syncSkiaLayerRenderNow() {
        if (!EventQueue.isDispatchThread()) return
        val layer = skiaLayer ?: return
        if (!layer.isShowing || layer.renderApi != GraphicsApi.DIRECT3D) return
        if (layer.isPlatformDrivingFrames()) return
        runCatching {
            // 强制内容面板按新尺寸完成布局，再让 Skia 画布与场景尺寸对齐并立即出帧。
            window.validate()
            layer.doLayout()
            layer.renderImmediately()
        }.onFailure { error ->
            Log.w(WINDOWS_WINDOW_TAG, "窗口尺寸变化时同步渲染失败", error)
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

        // 最大化时客户区比窗口矩形向内收了一个不可见缩放边框，换算客户区坐标要去掉这段偏移。
        val zoomed = isWindowZoomed(nativeHwnd)
        val clientX = (screenX - windowRect.left - if (zoomed) resizeBorderWidth() else 0).toFloat()
        val clientY = (screenY - windowRect.top - if (zoomed) resizeBorderHeight() else 0).toFloat()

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
        return max(resizeBorderWidth(), resizeBorderHeight())
    }

    /** 可缩放边框的水平厚度，也是最大化时系统向工作区左右外扩的像素数。 */
    private fun resizeBorderWidth(): Int {
        return user32.GetSystemMetrics(WinUser.SM_CXSIZEFRAME) +
            user32.GetSystemMetrics(WindowsChromeConstants.SM_CXPADDEDBORDER)
    }

    /** 可缩放边框的垂直厚度，也是最大化时系统向工作区上下外扩的像素数。 */
    private fun resizeBorderHeight(): Int {
        return user32.GetSystemMetrics(WindowsChromeConstants.SM_CYFRAME) +
            user32.GetSystemMetrics(WindowsChromeConstants.SM_CXPADDEDBORDER)
    }

    /**
     * 最大化时把客户区从窗口矩形往里收一个不可见缩放边框的厚度。
     * 带 WS_THICKFRAME 的窗口最大化时，系统会把窗口矩形在工作区四周各外扩一个边框厚度，
     * 以便把缩放边框推出屏幕外；若直接把整个窗口矩形当成客户区，UI 会有一部分落到屏幕外或被任务栏遮挡。
     */
    private fun applyMaximizedClientInset(nativeHwnd: HWND, lParam: LPARAM) {
        if (!isWindowZoomed(nativeHwnd)) return
        val params = NcCalcSizeParams(Pointer(lParam.toLong())).apply { read() }
        val insetX = resizeBorderWidth()
        val insetY = resizeBorderHeight()
        params.rgrc[0].apply {
            left += insetX
            top += insetY
            right -= insetX
            bottom -= insetY
        }
        params.write()
    }

    /** 窗口当前是否处于最大化状态，等价于 IsZoomed。 */
    private fun isWindowZoomed(nativeHwnd: HWND): Boolean {
        return (user32.GetWindowLong(nativeHwnd, WinUser.GWL_STYLE) and WinUser.WS_MAXIMIZE) != 0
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
     * AWT 在 reshape 内写入新宽高后同步通知布局失效，此时先让 Skia 更新画布尺寸，
     * 随后的同帧渲染由窗口尺寸消息里的同步渲染完成。
     */
    private val resizeLayout = object : BorderLayout() {
        /** 记录绘图层的逻辑尺寸，子画布在分数缩放时可能多占一个像素。 */
        private var lastSize = skiaLayer.size
        /** 是否已输出过一次缩放渲染状态，避免拖动窗口时高频打印。 */
        private var loggedResizeState = false

        /** 在事件线程按新尺寸更新画布，实际出帧由窗口尺寸消息里的同步渲染完成。 */
        override fun invalidateLayout(target: Container) {
            if (!EventQueue.isDispatchThread() || !skiaLayer.isShowing) {
                return
            }
            // 先缓存新尺寸，防止子画布调整边界时再次触发父层布局。
            val size = target.size
            if (size == lastSize) return
            lastSize = size
            val platformDriving = skiaLayer.isPlatformDrivingFrames()
            if (!loggedResizeState) {
                loggedResizeState = true
                Log.i(
                    WINDOWS_WINDOW_TAG,
                    "窗口缩放渲染状态 renderApi=${skiaLayer.renderApi} " +
                        "synchronousLiveResizeProperty=" +
                        "${System.getProperty("skiko.rendering.windows.direct3DSynchronousLiveResize")} " +
                        "platformDrivingFrames=$platformDriving"
                )
            }
            if (skiaLayer.renderApi != GraphicsApi.DIRECT3D) return
            skiaLayer.doLayout()
        }
    }

    init {
        // SkiaLayer 自己实现 doLayout，仅在没有布局管理器时接入失效通知。
        if (skiaLayer.layout == null) {
            skiaLayer.layout = resizeLayout
        } else {
            Log.w(WINDOWS_WINDOW_TAG, "SkiaLayer 已有布局管理器，跳过窗口缩放布局接入")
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

/**
 * 判断 Skiko 当前是否由平台原生缩放钩子驱动出帧。
 * 该状态是 Skiko 内部字段，只能通过反射读取；读取失败时按未启用处理。
 */
private fun SkiaLayer.isPlatformDrivingFrames(): Boolean {
    return runCatching {
        val frameDriverMethod = SkiaLayer::class.java.getDeclaredMethod(
            "getFrameDriver\$org_jetbrains_skiko_skiko"
        )
        frameDriverMethod.isAccessible = true
        val frameDriver = frameDriverMethod.invoke(this) ?: return false
        val platformDrivingField = frameDriver.javaClass.getDeclaredField("isPlatformDrivingFrames")
        platformDrivingField.isAccessible = true
        platformDrivingField.getBoolean(frameDriver)
    }.getOrDefault(false)
}
