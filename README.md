![XyMusic](https://socialify.git.ci/xianyvbang/XyMusic/image?description=1&logo=https%3A%2F%2Fraw.githubusercontent.com%2Fxianyvbang%2FXyMusic%2Frefs%2Fheads%2Fmain%2Fapp%2Fsrc%2Fmain%2Fres%2Fdrawable%2Flogo.png&name=1&theme=Light)

<div align="center">
    <img alt="release" src="https://img.shields.io/github/v/release/xianyvbang/XyMusic">
    <img alt="android" src="https://img.shields.io/badge/android-9%2B-blue">
    <img alt="license" src="https://img.shields.io/github/license/xianyvbang/XyMusic" />
    <img alt="downloads" src="https://img.shields.io/github/downloads/xianyvbang/XyMusic/total" />
    <img alt="issues" src="https://img.shields.io/github/issues/xianyvbang/XyMusic" />
</div>

## 下载

|   系统    |                          GitHub                           |
|:-------:|:---------------------------------------------------------:|
| Android | [Release](https://github.com/xianyvbang/XyMusic/releases) |
| Windows | [Release](https://github.com/xianyvbang/XyMusic/releases) |

## 支持服务及版本

- [x] Jellyfin 10.10.7及以上
- [x] Emby 4.1.1.0及以上
- [x] Subsonic 1.16.0及以上
- [x] Navidrome 0.56.1及以上
- [x] Plex 1.29.2及以上

## 支持的功能

|  功能  | Jellyfin | Emby | Subsonic | Navidrome | Plex |
|:----:|:--------:|:----:|:--------:|:---------:|:----:|
| 内嵌歌词 |    ✅     |  ✅   |    ✅     |     ✅     |  ✅   |
| 在线歌词 |    ✅     |  ✅   |          |           |      |
| 歌手信息 |    ✅     |  ✅   |    ✅     |     ✅     |  ✅   |
| 专辑信息 |    ✅     |  ✅   |    ✅     |     ✅     |  ✅   |
| 音乐信息 |    ✅     |  ✅   |    ✅     |     ✅     |  ✅   |
| 收藏功能 |    ✅     |  ✅   |    ✅     |     ✅     |  ✅   |
| 下载功能 |    ✅     |  ✅   |    ✅     |     ✅     |  ✅ |

## 技术提示

- 跨平台UI使用[Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform)
- 依赖注入使用[Koin](https://github.com/InsertKoinIO/koin)
- 网络请求使用[Ktor](https://github.com/ktorio/ktor)（客户端请求与桌面端 Netty 反向代理）
- 数据存储使用[Room](https://developer.android.com/kotlin/multiplatform/room)（Kotlin Multiplatform）
- 分页列表使用[Paging3](https://developer.android.com/topic/libraries/architecture/paging/v3-overview)（Multiplatform 版本）
- 图片加载使用[Sketch](https://github.com/panpf/sketch)
- 页面跳转使用[Navigation3](https://developer.android.com/guide/navigation/navigation-3)
- Android 音乐播放使用[Media3](https://github.com/androidx/media)
- Windows 端音乐播放使用 [VLC](https://www.videolan.org/vlc/)（通过 [VLCJ](https://github.com/caprica/vlcj) 调用 VLC 原生播放内核）
- 桌面端内嵌歌词解析使用[jaudiotagger](https://github.com/Adonai/jaudiotagger)
- Android 后台下载使用[WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager)
- 文件选择使用[FileKit](https://github.com/vinceglb/FileKit)
- 日志输出使用[kotlin-logging](https://github.com/oshai/kotlin-logging)
- 多语言管理使用[MultiLanguages](https://github.com/getActivity/MultiLanguages)
- 汉字转拼音使用[TinyPinyin](https://github.com/promeG/TinyPinyin)
- 服务协议与隐私政策 Markdown 渲染使用[multiplatform-markdown-renderer](https://github.com/mikepenz/multiplatform-markdown-renderer)
- 密码摘要与随机数生成使用[cryptography-kotlin](https://github.com/whyoleg/cryptography-kotlin)
  

## 感谢开源项目

[SaltUI:衍生自Salt Player的部分 UI 组件](https://github.com/Moriafly/SaltUI)

[Media3:Jetpack Media3 support libraries for media use cases](https://github.com/androidx/media)

[VLC:VLC media player 开源播放内核，Windows 端音频播放依赖](https://www.videolan.org/vlc/)

[VLCJ:VLC 的 Java 绑定库，用于在桌面端调用 VLC 播放音频](https://github.com/caprica/vlcj)

[Coil:Image loading for Android and Compose Multiplatform.](https://github.com/coil-kt/coil)

[Moshi:A modern JSON library for Kotlin and Java](https://github.com/square/moshi)

[DialogX:DialogX对话框组件库](https://github.com/kongzue/DialogX)

[Retrofit:A type-safe HTTP client for Android and the JVM](https://github.com/square/retrofit)

[OkHttp:Square’s meticulous HTTP client for the JVM, Android, and GraalVM.](https://github.com/square/okhttp)

[Room：The Room persistence library provides an abstraction layer over SQLite to allow fluent database access while harnessing the full power of SQLite](https://github.com/androidx/androidx/tree/androidx-main/room)

[ColorPicker：Kotlin Multiplatform color picker library for getting colors from any images by tapping on the desired color.](https://github.com/skydoves/colorpicker-compose)

[MultiLanguages：Android 多语种适配框架，兼容高版本，适配第三方库语种](https://github.com/getActivity/MultiLanguages)

[TinyPinyin：适用于Java和Android的快速、低内存占用的汉字转拼音库](https://github.com/promeG/TinyPinyin)

[Jaudiotagger：Java 音频标签读写库，用于桌面端解析本地文件内嵌歌词](https://github.com/Adonai/jaudiotagger)

[Multiplatform Markdown Renderer：Compose Multiplatform Markdown 渲染库](https://github.com/mikepenz/multiplatform-markdown-renderer)

[Cryptography：Kotlin Multiplatform 加密库，提供摘要与安全随机数](https://github.com/whyoleg/cryptography-kotlin)

## 使用的免费图片

[歌曲列表默认封面 作者: OpenClipart-Vectors](https://pixabay.com/zh/vectors/cd-music-audio-notes-mp3-sound-158817/)

[播放详情默认图片 作者: OpenClipart-Vectors](https://pixabay.com/zh/vectors/disc-record-retro-vinyl-audio-158357/)

[艺术家详情默认图片 作者: iloarca](https://pixabay.com/zh/photos/singer-concert-red-music-band-4577668/)


