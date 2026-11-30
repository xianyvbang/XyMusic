package cn.xybbz.platform.model

/**
 * MD5 加盐加密结果。
 *
 * @param encryptedSalt 加密盐。
 * @param passwordMd5 加密后的密码。
 */
data class Md5EncryptData(val encryptedSalt: String, val passwordMd5: String)
