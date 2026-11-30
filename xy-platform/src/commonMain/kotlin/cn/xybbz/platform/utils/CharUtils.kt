package cn.xybbz.platform.utils

/**
 * 字符判断工具。
 */
object CharUtils {

    /**
     * 判断字符是否为英文字母（A-Z 或 a-z）。
     */
    fun isEnglishLetter(c: Char): Boolean {
        return (c in 'A'..'Z') || (c in 'a'..'z')
    }
}
