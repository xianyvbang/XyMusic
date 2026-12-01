package cn.xybbz.common.enums

/**
 * 法律条款文档类型。
 *
 * 页面内「服务协议 / 隐私政策」切换时使用，[fileName] 对应仓库根目录下的 Markdown 文件名。
 */
enum class AgreementType(val fileName: String) {
    /** 服务协议 */
    SERVICE_AGREEMENT("SERVICE_AGREEMENT.md"),

    /** 隐私政策 */
    PRIVACY_POLICY("PRIVACY_POLICY.md"),
}
