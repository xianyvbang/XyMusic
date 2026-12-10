package cn.xybbz.config.setting

import cn.xybbz.platform.ContextWrapper
import cn.xybbz.localdata.enums.LanguageType
import com.hjq.language.MultiLanguages
import java.util.Locale

class AndroidLanguagePlatformManager(
    private val contextWrapper: ContextWrapper
) : LanguagePlatformManager {

    override fun applyLanguage(languageType: LanguageType) {
        val locale = Locale.forLanguageTag(languageType.languageCode)
        MultiLanguages.setAppLanguage(contextWrapper.context, locale)
    }

    override fun getSystemLanguageType(): LanguageType {
        // 系统语言可能为 null，使用安全调用并在无法匹配时回退到简体中文
        val systemLanguage = MultiLanguages.getSystemLanguage(contextWrapper.context)
        return systemLanguage?.toLanguageTag()?.let { LanguageType.getThis(it) } ?: LanguageType.ZH_CN
    }
}
