package cn.xybbz.config.window

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import cn.xybbz.platform.ContextWrapper
import kotlinx.coroutines.flow.first
import okio.Path.Companion.toPath
import java.io.File

/**
 * 桌面窗口状态快照，坐标与尺寸单位均为 dp。
 * xDp/yDp 为 null 表示没有可恢复的位置（或位置已远离桌面被清除），
 * 启动时使用 WindowPosition.PlatformDefault 交给系统决定位置。
 */
data class SavedWindowState(
    val xDp: Float?,
    val yDp: Float?,
    val widthDp: Float,
    val heightDp: Float,
    val maximized: Boolean,
)

/**
 * 桌面窗口状态存储。
 * 使用 KMP DataStore Preferences 写入应用数据目录，下次启动恢复窗口位置、尺寸与最大化状态。
 */
object JvmWindowStateStore {
    /** DataStore 文件名，放在应用数据根目录下。 */
    private const val FILE_NAME = "window_state.preferences_pb"

    /** 窗口左上角 X 坐标（dp）。 */
    private val KEY_X = floatPreferencesKey("window_x")

    /** 窗口左上角 Y 坐标（dp）。 */
    private val KEY_Y = floatPreferencesKey("window_y")

    /** 窗口宽度（dp）。 */
    private val KEY_WIDTH = floatPreferencesKey("window_width")

    /** 窗口高度（dp）。 */
    private val KEY_HEIGHT = floatPreferencesKey("window_height")

    /** 上次退出时是否处于最大化。 */
    private val KEY_MAXIMIZED = booleanPreferencesKey("window_maximized")

    /** 进程内单例 DataStore，避免同一文件被重复创建。 */
    private val dataStore: DataStore<Preferences> by lazy {
        PreferenceDataStoreFactory.createWithPath(
            produceFile = {
                // 确保应用数据目录存在，DataStore 只负责创建文件本身。
                val dataDirectory = ContextWrapper().dataDirectory
                dataDirectory.mkdirs()
                File(dataDirectory, FILE_NAME).absolutePath.toPath()
            }
        )
    }

    /**
     * 读取上次保存的窗口状态。
     * 没有记录或尺寸数据不完整时返回 null，由调用方使用默认尺寸。
     */
    suspend fun load(): SavedWindowState? {
        val prefs = dataStore.data.first()
        val width = prefs[KEY_WIDTH] ?: return null
        val height = prefs[KEY_HEIGHT] ?: return null
        return SavedWindowState(
            xDp = prefs[KEY_X],
            yDp = prefs[KEY_Y],
            widthDp = width,
            heightDp = height,
            maximized = prefs[KEY_MAXIMIZED] ?: false,
        )
    }

    /**
     * 保存窗口状态。
     * 坐标为空时清除坐标记录，下次启动交给系统默认位置决定。
     */
    suspend fun save(state: SavedWindowState) {
        dataStore.edit { prefs ->
            val x = state.xDp
            val y = state.yDp
            if (x != null && y != null) {
                prefs[KEY_X] = x
                prefs[KEY_Y] = y
            } else {
                prefs.remove(KEY_X)
                prefs.remove(KEY_Y)
            }
            prefs[KEY_WIDTH] = state.widthDp
            prefs[KEY_HEIGHT] = state.heightDp
            prefs[KEY_MAXIMIZED] = state.maximized
        }
    }
}
