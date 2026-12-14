import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

// CI 正式包签名文件路径，由 GitHub Actions 从 base64 Secret 解码后注入。
val releaseStoreFilePath = providers.environmentVariable("ANDROID_RELEASE_KEYSTORE_PATH")
// CI 正式包签名库密码，通过 GitHub Secrets 注入，避免写入仓库。
val releaseStorePassword = providers.environmentVariable("ANDROID_RELEASE_KEYSTORE_PASSWORD")
// CI 正式包签名别名，通过 GitHub Secrets 注入并匹配 release keystore。
val releaseKeyAlias = providers.environmentVariable("ANDROID_RELEASE_KEY_ALIAS")
// CI 正式包签名 key 密码，通过 GitHub Secrets 注入。
val releaseKeyPassword = providers.environmentVariable("ANDROID_RELEASE_KEY_PASSWORD")
// CI 正式包签名变量完整时才启用签名，保证本地普通构建不依赖私钥。
val hasReleaseSigningConfig = listOf(
    releaseStoreFilePath,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all { it.orNull?.isNotBlank() == true }

kotlin {
    target {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    dependencies {
        implementation(projects.composeApp)
        // Android 应用直接配置 API 模块的网络日志开关。
        implementation(projects.api)
        // 统一日志门面位于 xy-platform，应用层崩溃日志同样走该门面。
        implementation(projects.xyPlatform)
        implementation(libs.compose.uiToolingPreview)
        implementation(libs.androidx.activity.compose)
        implementation(libs.kotlin.ktor.android)
        implementation(project.dependencies.platform(libs.koin.bom))
        implementation(libs.koin.core)
        implementation(libs.koin.android)
        //启动页面
        implementation(libs.androidx.core.splashscreen)
        implementation(libs.filekit.dialogs)
        // Android 本地单元测试依赖 JUnit4，保证 testDebugUnitTest 可以编译默认示例用例。
        testImplementation(libs.junit)
    }
}
android {
    namespace = "cn.xybbz"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "cn.xybbz"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = libs.versions.app.versionCode.get().toInt()
        versionName = libs.versions.app.versionName.get()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    signingConfigs {
        if (hasReleaseSigningConfig) {
            // Android 正式发布签名配置，只在 CI 或本地显式提供密钥变量时创建。
            create("release") {
                storeFile = file(releaseStoreFilePath.get())
                storePassword = releaseStorePassword.get()
                keyAlias = releaseKeyAlias.get()
                keyPassword = releaseKeyPassword.get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            // CI 正式包使用 release keystore 签名；未提供密钥时保留默认未签名构建行为。
            if (hasReleaseSigningConfig) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
        // 生成构建变体常量，用于根据 Debug/Release 类型控制网络日志。
        buildConfig = true
    }
}
