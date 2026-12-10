package cn.xybbz.ui.windows

import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.platform.win32.WinDef.RECT

/**
 * WM_NCCALCSIZE 在 wParam 为 TRUE 时传入的参数结构。
 * rgrc[0] 为建议的客户区矩形，修改后返回 0 即按新矩形确定客户区。
 */
@Structure.FieldOrder("rgrc", "lppos")
internal class NcCalcSizeParams(pointer: Pointer) : Structure(pointer) {
    @JvmField
    var rgrc: Array<RECT> = arrayOf(RECT(), RECT(), RECT())

    @JvmField
    var lppos: Pointer? = null
}
