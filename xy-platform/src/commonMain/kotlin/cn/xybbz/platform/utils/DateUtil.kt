package cn.xybbz.platform.utils

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format.FormatStringsInDatetimeFormats
import kotlinx.datetime.format.byUnicodePattern
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * 日期时间格式化工具。
 */
object DateUtil {
    private val systemTimeZone: TimeZone
        get() = TimeZone.currentSystemDefault()

    @OptIn(FormatStringsInDatetimeFormats::class)
    private fun dateTimeFormat(pattern: String) = LocalDateTime.Format {
        byUnicodePattern(pattern)
    }

    // 兼容秒级与毫秒级时间戳。
    private fun Long.toEpochMilliseconds(): Long {
        return if (this < 1_000_000_000_000L) this * 1000 else this
    }

    /**
     * 时间戳转换成字符串。
     * @param pattern 时间样式 yyyy-MM-dd HH:mm:ss
     * @return [String] 时间字符串
     */
    fun Long.toDateStr(pattern: String = "yyyy-MM-dd HH:mm:ss"): String {
        val localDateTime = Instant
            .fromEpochMilliseconds(toEpochMilliseconds())
            .toLocalDateTime(systemTimeZone)
        return dateTimeFormat(pattern).format(localDateTime)
    }

    /**
     * 将字符串转为时间戳。
     * @param pattern 时间样式 yyyy-MM-dd HH:mm:ss
     * @return [String] 时间字符串
     */
    fun String.toDateLong(pattern: String = "yyyy-MM-dd HH:mm:ss"): Long {
        val localDateTime = LocalDateTime.parse(this, dateTimeFormat(pattern))
        return localDateTime.toInstant(systemTimeZone).toEpochMilliseconds()
    }

    /**
     * 根据年月日获取时间戳。
     * @param year 年
     * @param month 月
     * @param day 日
     * @return [Long] 时间戳
     */
    fun getDateFromYMD(year: Int, month: Int, day: Int): Long {
        return getDateFromYMDHMS(year, month, day, 0, 0, 0)
    }

    /**
     * 根据年月日时分秒获取时间戳。
     * @param year Int 年
     * @param month Int 月
     * @param day Int 日
     * @param hour Int 时
     * @param minute Int 分
     * @param second Int 秒
     * @return [Long] 时间戳
     */
    fun getDateFromYMDHMS(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int
    ): Long {
        return LocalDateTime(
            year = year,
            month = month,
            day = day,
            hour = hour,
            minute = minute,
            second = second
        ).toInstant(systemTimeZone).toEpochMilliseconds()
    }

    /**
     * 将毫秒格式化为 mm:ss。
     */
    fun millisecondsToTime(milliseconds: Long): String {
        val totalSeconds = (milliseconds / 1000).coerceAtLeast(0)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    }

    /**
     * 获得当前年。
     */
    fun thisYear(): Int {
        return Clock.System.now().toLocalDateTime(systemTimeZone).year
    }

    /**
     * 获得 1900 到当前年的 Set 列表。
     */
    fun getYearSet(): Set<Int> {
        val years: Set<Int> = (1900..thisYear()).toSet()
        return years
    }

    /**
     * 将毫秒转换成类似 1s300ms 的形式。
     */
    fun Long.toSecondMsString(): String {
        val seconds = this / 1000
        val ms = this % 1000
        return when {
            seconds > 0 && ms > 0 -> "${seconds}s${ms}ms"
            seconds > 0 -> "${seconds}s"
            else -> "${ms}ms"
        }
    }

    /**
     * 将毫秒转换为保留两位小数的秒数。
     */
    fun Long.toSecondMs(): Float {
        return ((this.toDouble() / 1000.0) * 100).roundToInt() / 100f
    }
}
