# ------------------------------- Coil ---------------------------------- #
# Coil 在 JVM 端通过 ServiceLoader 发现解码器与网络抓取器，
# compose 的 ProGuard 任务不会自动读取 coil-core 里的 META-INF/proguard 规则，
# 因此按官方 FAQ 显式保留这些目标类，避免 release 包图片解码/加载失效。
-keep class coil3.util.DecoderServiceLoaderTarget { *; }
-keep class coil3.util.FetcherServiceLoaderTarget { *; }
-keep class coil3.util.ServiceLoaderComponentRegistry { *; }
-keep class * implements coil3.util.DecoderServiceLoaderTarget { *; }
-keep class * implements coil3.util.FetcherServiceLoaderTarget { *; }
# Coil 内部使用的 volatile 字段需要保留，见 https://github.com/coil-kt/coil/issues/3623
-keepclassmembers class coil3.** { volatile <fields>; }

# ------------------------------- Room ---------------------------------- #
# Room 在运行期通过反射按“数据库类名 + _Impl”查找生成的实现类，
# 类名一旦被混淆就会抛 ClassNotFoundException，导致 Koin 创建数据库实例失败。
# compose 的 ProGuard 任务不会自动读取 room-runtime 里的 META-INF/proguard/room.pro，
# 因此按官方 KMP 文档显式声明该规则；生成的 _Impl 同样继承 RoomDatabase，会被一并保留原名和无参构造。
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# ------------------------------ JNA ------------------------------------ #
-dontwarn com.sun.jna.internal.Cleaner
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }

# ---------------------------- FileKit JVM ------------------------------ #
-keep class io.github.vinceglb.filekit.dialogs.platform.windows.jna.** { *; }
-keep class org.freedesktop.dbus.** { *; }
-keep class org.freedesktop.portal.** { *; }
-dontwarn org.freedesktop.dbus.**
-dontwarn org.freedesktop.portal.**

# ------------------------ Optional Logging APIs ------------------------ #
# Logback/Netty 会探测这些可选日志后端和服务端扩展，桌面客户端未打包时可忽略。
-dontwarn jakarta.mail.**
-dontwarn jakarta.servlet.**
-dontwarn org.apache.commons.logging.**
-dontwarn org.apache.log4j.**
-dontwarn org.apache.logging.log4j.**
-dontwarn org.codehaus.commons.compiler.**
-dontwarn org.codehaus.janino.**
# Logback 的 JansiConsoleAppender 可选依赖 JLine Jansi，桌面包未引入该依赖。
-dontwarn org.jline.jansi.**
-keep class io.netty.util.internal.logging.** { *; }

# ---------------------- Optional Network Backends ---------------------- #
# Ktor/OkHttp/Apache/Netty 的压缩、TLS 和原生镜像集成为可选依赖，未启用时不参与桌面包。
-dontwarn com.aayushatharva.brotli4j.**
-dontwarn com.github.luben.zstd.**
-dontwarn com.jcraft.jzlib.**
-dontwarn com.ning.compress.**
-dontwarn io.netty.**
-dontwarn io.netty.internal.tcnative.**
-dontwarn io.netty.pkitesting.**
-dontwarn lzma.sdk.**
-dontwarn net.jpountz.**
-dontwarn org.bouncycastle.**
-dontwarn org.brotli.dec.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.tukaani.xz.**

# ----------------------- Optional Tooling Integrations ----------------- #
# GraalVM、OSGi 和 BlockHound 只在特定运行环境下存在，普通 JVM 桌面包无需携带。
-dontwarn com.oracle.svm.core.annotate.**
-dontwarn org.graalvm.nativeimage.hosted.**
-dontwarn org.osgi.annotation.bundle.**
-dontwarn reactor.blockhound.**

# -------------------- Markdown 渲染库（Compose 版本差异） ----------------- #
# multiplatform-markdown-renderer 0.41.0 按旧版 Compose 编译，图片渲染代码里引用了
# Painter.$stable；Compose Multiplatform 1.10.3 已不再生成该字段，ProGuard 校验时
# 会报 unresolved references 并中断 release 构建。
# 该引用只出现在 Markdown 图片分支，协议与隐私政策文档均为纯文本，不会触发运行期访问。
-dontwarn com.mikepenz.markdown.**

# ---------------------- Desktop Hit Test Reflection -------------------- #
-keep class androidx.compose.foundation.HoverableNode { *; }
-keep class androidx.compose.foundation.gestures.ScrollableNode { *; }
-keep class androidx.compose.ui.scene.PlatformLayersComposeSceneImpl { *; }
-keep class androidx.compose.ui.scene.CanvasLayersComposeSceneImpl { *; }
-keep class androidx.compose.ui.scene.CanvasLayersComposeSceneImpl$AttachedComposeSceneLayer { *; }

-keepclassmembers class androidx.compose.ui.scene.PlatformLayersComposeSceneImpl {
    private *** getMainOwner();
}

-keepclassmembers class androidx.compose.ui.scene.CanvasLayersComposeSceneImpl {
    private *** mainOwner;
    private *** _layersCopyCache;
    private *** focusedLayer;
}

-keepclassmembers class androidx.compose.ui.scene.CanvasLayersComposeSceneImpl$AttachedComposeSceneLayer {
    private *** owner;
    private *** isInBounds(...);
}
