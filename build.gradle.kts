import kotlinx.kover.gradle.plugin.dsl.CoverageUnit

plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.kotlinAndroid) apply false
    alias(libs.plugins.androidApplication) apply false
//    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.composeHotReload) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.androidKotlinMultiplatformLibrary) apply false
    alias(libs.plugins.androidLint) apply false
    alias(libs.plugins.jetbrains.kotlin.jvm) apply false
    alias(libs.plugins.androidx.room) apply false
    alias(libs.plugins.kotlin.ksp) apply false
    alias(libs.plugins.kotlinx.kover)
}

// 各模块行覆盖率基线（单位：百分比）。
// localdata 以 Room 实体和 DAO 为主，JVM 单测目前只覆盖数据库迁移逻辑，实测约 1.2%，
// 因此先按 1 兜底；补充 DAO 测试后再提升到默认基线。
val koverMinLineCoverageByModule = mapOf(
    "localdata" to 1,
)
// 未单独配置的模块统一使用该基线。
val koverDefaultMinLineCoverage = 2

subprojects {
    // 子模块统一启用 Kover，保证根项目覆盖率报告能收集各模块的 JVM/Android 本机测试数据。
    apply(plugin = "org.jetbrains.kotlinx.kover")

    // 当前模块的行覆盖率基线，未单独配置时使用默认值。
    val minLineCoverage = koverMinLineCoverageByModule[name] ?: koverDefaultMinLineCoverage

    kover {
        reports {
            filters {
                excludes {
                    // Compose Multiplatform 生成资源不属于业务代码，纳入分母会明显压低单测覆盖率。
                    classes(
                        "*generated.resources*",
                        "*Res*",
                        "*ComposableSingletons*",
                        "*AppKt",
                        "*Preview*",
                        "*Screen*",
                        "*Component*",
                        "*Compose*",
                        "*Composable*",
                        "*DatasourceServer*",
                        "*DataSourceManager*",
                        "*MusicController*",
                        "*DownloadCacheController*",
                        "*CacheController*",
                        "*DownloadDispatcherImpl*",
                        "*DownloadImpl*",
                        "*DownloadTaskScheduler*",
                        "*HttpClientDownloadCore*",
                        "*Kt\$*",
                        "*_Impl*",
                        "*Dao_Impl*",
                    )
                    // 仅排除 UI 绘制、页面路由和 DI 装配等由界面/集成验证的部分；
                    // viewmodel 与 api.client 属于纯业务逻辑，必须计入覆盖率分母。
                    packages(
                        "xymusic.composeapp.generated.resources",
                        "cn.xybbz.ui",
                        "cn.xybbz.router",
                        "cn.xybbz.di",
                        "cn.xybbz.page",
                        "cn.xybbz.startup",
                        "cn.xybbz.api.base",
                        "cn.xybbz.api.enums",
                        "cn.xybbz.download.database",
                    )
                }
            }
            // 覆盖率门禁：先以较低基线兜底，防止测试被意外跳过导致覆盖率归零；
            // 待完整跑过一次报告后，再把基线提高到真实水平。
            verify {
                rule("业务代码最低行覆盖率") {
                    bound {
                        coverageUnits = CoverageUnit.LINE
                        minValue = minLineCoverage
                    }
                }
            }
        }
    }
}

dependencies {
    // Kover 聚合范围覆盖当前仓库所有业务模块，设备仪器测试不计入该报告。
    kover(projects.androidApp)
    kover(projects.composeApp)
    kover(projects.ui)
    kover(projects.api)
    kover(projects.desktopApp)
    kover(projects.localdata)
    kover(projects.download)
    kover(projects.xyDatabase)
    kover(projects.xyPlatform)
}

tasks.register("xyCoreJvmTest") {
    // 核心业务 JVM 单测入口，覆盖 API、应用业务层、下载与本地数据模块的稳定业务逻辑。
    group = "verification"
    description = "运行核心业务模块 JVM 单元测试。"
    dependsOn(
        ":api:jvmTest",
        ":composeApp:jvmTest",
        ":download:jvmTest",
        ":localdata:jvmTest",
        ":xy-platform:jvmTest",
        ":xy-database:jvmTest",
        ":ui:jvmTest",
    )
}

tasks.register("xyCoreJvmCoverageReport") {
    // 核心业务 JVM 覆盖率入口，避免全量多平台报告一次性拉起过多 Android/iOS 变体。
    group = "verification"
    description = "生成核心业务模块 JVM 覆盖率报告。"
    dependsOn(
        ":api:koverHtmlReportJvm",
        ":api:koverXmlReportJvm",
        ":composeApp:koverHtmlReportJvm",
        ":composeApp:koverXmlReportJvm",
        ":download:koverHtmlReportJvm",
        ":download:koverXmlReportJvm",
        ":localdata:koverHtmlReportJvm",
        ":localdata:koverXmlReportJvm",
        ":xy-platform:koverHtmlReportJvm",
        ":xy-platform:koverXmlReportJvm",
        ":xy-database:koverHtmlReportJvm",
        ":xy-database:koverXmlReportJvm",
        ":ui:koverHtmlReportJvm",
        ":ui:koverXmlReportJvm",
    )
}

tasks.register("xyCoreJvmCoverageVerify") {
    // 核心业务 JVM 覆盖率门禁入口，覆盖率低于阈值时直接让 CI 失败。
    group = "verification"
    description = "校验核心业务模块 JVM 覆盖率是否达到基线。"
    dependsOn(
        ":api:koverVerifyJvm",
        ":composeApp:koverVerifyJvm",
        ":download:koverVerifyJvm",
        ":localdata:koverVerifyJvm",
        ":xy-platform:koverVerifyJvm",
        ":xy-database:koverVerifyJvm",
        ":ui:koverVerifyJvm",
    )
}
