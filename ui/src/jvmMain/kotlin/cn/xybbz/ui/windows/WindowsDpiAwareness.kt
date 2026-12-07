package cn.xybbz.ui.windows

import cn.xybbz.platform.utils.Log
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinNT.HRESULT
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions

/** Windows Per-Monitor V2 DPI 感知上下文，值由 Windows API 定义。 */
private val PER_MONITOR_AWARE_V2_CONTEXT: Pointer = Pointer.createConstant(-4L)

/** Windows Shcore.SetProcessDpiAwareness 使用的 Per-Monitor 感知枚举值。 */
private const val PROCESS_PER_MONITOR_DPI_AWARE: Int = 2

/** Windows DPI 感知初始化的日志标签。 */
private const val WINDOWS_DPI_TAG = "WindowsDpi"

/** user32.dll 中与进程和窗口 DPI 相关的函数映射。 */
private interface User32DpiApi : StdCallLibrary {
    /** 设置当前进程的 DPI 感知上下文。 */
    fun SetProcessDpiAwarenessContext(value: Pointer): Boolean

    /** 查询窗口当前使用的 DPI。 */
    fun GetDpiForWindow(hwnd: HWND): Int

    /** Windows 8.1 之前的系统 DPI 感知设置接口。 */
    fun SetProcessDPIAware(): Boolean
}

/** shcore.dll 中的进程 DPI 感知设置接口。 */
private interface ShcoreDpiApi : StdCallLibrary {
    /** 设置当前进程的 DPI 感知级别。 */
    fun SetProcessDpiAwareness(value: Int): HRESULT
}

/** 延迟加载 user32.dll，避免非 Windows 平台加载原生库。 */
private val user32DpiApi: User32DpiApi by lazy {
    Native.load("user32", User32DpiApi::class.java, W32APIOptions.DEFAULT_OPTIONS)
}

/** 延迟加载 shcore.dll，避免非 Windows 平台加载原生库。 */
private val shcoreDpiApi: ShcoreDpiApi by lazy {
    Native.load("shcore", ShcoreDpiApi::class.java, W32APIOptions.DEFAULT_OPTIONS)
}

/**
 * 在 AWT、Compose 和窗口创建之前设置 Windows DPI 感知。
 * 新系统优先使用 Per-Monitor V2，旧系统依次回退到 Per-Monitor 和系统 DPI 感知。
 */
fun configureWindowsDpiAwareness() {
    if (!System.getProperty("os.name").contains("Windows", ignoreCase = true)) {
        return
    }

    val perMonitorV2 = runCatching {
        user32DpiApi.SetProcessDpiAwarenessContext(PER_MONITOR_AWARE_V2_CONTEXT)
    }.getOrNull()
    if (perMonitorV2 == true) {
        Log.i(WINDOWS_DPI_TAG, "Windows DPI 感知已设置为 Per-Monitor V2")
        return
    }

    val perMonitor = runCatching {
        shcoreDpiApi.SetProcessDpiAwareness(PROCESS_PER_MONITOR_DPI_AWARE).toInt() == 0
    }.getOrNull()
    if (perMonitor == true) {
        Log.i(WINDOWS_DPI_TAG, "Windows DPI 感知已回退为 Per-Monitor")
        return
    }

    val systemAware = runCatching {
        user32DpiApi.SetProcessDPIAware()
    }.getOrNull()
    if (systemAware == true) {
        Log.i(WINDOWS_DPI_TAG, "Windows DPI 感知已回退为 System Aware")
    } else {
        Log.w(WINDOWS_DPI_TAG, "Windows DPI 感知设置未成功，可能是 JVM 已提前初始化 DPI 上下文或系统不支持")
    }
}

/**
 * 查询窗口 DPI，仅用于最大化边界诊断。
 * 旧版 Windows 没有 GetDpiForWindow 时返回 null。
 */
internal fun queryWindowsWindowDpi(hwnd: HWND): Int? {
    return runCatching {
        user32DpiApi.GetDpiForWindow(hwnd).takeIf { dpi -> dpi > 0 }
    }.getOrNull()
}
