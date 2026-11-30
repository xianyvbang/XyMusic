package cn.xybbz.platform.utils

/**
 * 音乐列表的下标计算工具。
 */
object MusicListIndexUtils {

    /**
     * 通过下标获得页码。
     *
     * @param index 当前下标。
     * @param pageSize 每页大小。
     * @return 页码。
     */
    fun getPageNum(index: Int, pageSize: Int): Int {
        return if (index <= pageSize) 0
        else {
            (index / pageSize)
        }
    }
}
