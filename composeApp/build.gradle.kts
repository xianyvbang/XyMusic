import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.androidLint)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "cn.xybbz.composeapp"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
        // 启用 Android 主机（JVM）单元测试，避免 commonTest 源目录存在但未启用时的 AGP 警告
        withHostTestBuilder {
        }
        androidResources {
            enable = true
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    jvm()

    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.accompanist.permissions)
            // FileProvider 用于向系统安装器暴露下载完成的 APK。
            implementation(libs.androidx.core.ktx)
            implementation(libs.kotlin.ktor.android)
            implementation(libs.koin.android)

            implementation(libs.androidx.media3.exoplayer)
            implementation(libs.androidx.media3.datasource.okhttp)
            // For exposing and controlling media sessions
            implementation(libs.androidx.media3.session)
            implementation(libs.androidx.media3.exoplayer.hls)
            implementation(libs.androidx.media3.inspector)
            implementation(libs.androidx.media3.workmanager)
            //拼音相关
            implementation(libs.tiny.pinyin)
            //多语种适配框架
            implementation(libs.multi.languages)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)

            implementation(libs.jetbrains.navigation3.ui)
            implementation(libs.jetbrains.material3.adaptiveNavigation3)
            implementation(libs.jetbrains.lifecycle.viewmodelNavigation3)
            implementation(libs.androidx.paging.common)
            implementation(libs.androidx.paging.compose)

            implementation(libs.kotlinx.serialization.json)

            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.koin.compose.viewmodel.navigation3)
            implementation(libs.koin.annotations)

            implementation(libs.kotlin.logging)

            implementation(libs.kotlinx.datetime)
            implementation(libs.cryptography.core)
            implementation(libs.cryptography.provider.optimal)
            implementation(libs.cryptography.random)
            // FileKit Compose 变体统一承接跨平台文件选择、保存和普通文件读写。
            implementation(libs.filekit.dialogs.compose)

            // Markdown 渲染库，用于服务协议与隐私政策页面的内容展示。
            implementation(libs.markdown.renderer.m3)

            // 跨平台图片加载：Coil 3 Compose 渲染 + 复用 Ktor 客户端拉取网络图片。
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)

            implementation(projects.ui)
            implementation(projects.api)
            implementation(projects.localdata)
            implementation(projects.xyPlatform)
            implementation(projects.download)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }

        iosMain.dependencies {
            implementation(libs.kotlin.ktor.ios)
        }
        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutinesSwing)
            implementation(libs.kotlin.ktor.server.core)
            implementation(libs.kotlin.ktor.server.netty)
            // vlcj 只需要 JNA 的类；其自带的 jpms 变体在下方统一排除，改用普通变体。
            implementation(libs.jvm.vlcj)
            // 显式声明统一后的 JNA，保证 vlcj、FileKit 与 Windows 原生调用共用同一套实现。
            implementation(libs.jna.core)
            implementation(libs.jna.platform)
            // JVM 本地音频标签读取，用于桌面端解析内嵌歌词。
            implementation(libs.jvm.jaudiotagger)
            // 桌面端窗口状态（位置/尺寸/最大化）使用 DataStore Preferences 持久化。
            implementation(libs.androidx.datastore.preferences)
            //拼音相关
            implementation(libs.tiny.pinyin)
        }
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("compose_compiler_config.conf"))
}

compose.resources {
    publicResClass = true
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}

// 统一排除未使用或重复的传递依赖，避免 Ktor Java 引擎和两套 JNA 被打进安装包。
configurations.configureEach {
    exclude(group = "io.ktor", module = "ktor-client-java")
    exclude(group = "net.java.dev.jna", module = "jna-jpms")
    exclude(group = "net.java.dev.jna", module = "jna-platform-jpms")
}


