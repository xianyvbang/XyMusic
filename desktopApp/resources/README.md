Place the bundled Windows VLC runtime files in this directory.

稳定版下载: https://get.videolan.org/vlc/
不建议使用 nightly / 4.0.0-dev 运行时，它们会在 Windows 上触发播放器 timer 断言。

参考: https://github.com/open-ani/mediamp/tree/main/mediamp-vlc

Expected runtime contents:
- `libvlc.dll`
- `plugins/`

请优先使用 VLC 3.0.x 稳定版运行时。

当前仓库按“仅音频播放”场景裁剪了插件，已移除以下目录：
`gui`、`video_filter`、`video_chroma`、`visualization`、`text_renderer`、`spu`、`video_splitter`、
`d3d11`、`d3d9`、`access_output`、`stream_out`、`services_discovery`、`keystore`、`logger`。
`control` 与 `video_output` 只保留 `libdummy_plugin.dll`、`libvdummy_plugin.dll` 两个占位插件，
保证 `--intf=dummy` 和无视频输出场景仍能正常初始化。

`libvmem_plugin.dll` 已移除。vlcj 初始化视频回调时会查询 `vmem-*` 配置项，缺失时会产生
`option vmem-chroma/width/height/pitch does not exist` 报错；这属于裁剪运行时的预期噪音，
已由 `JvmMusicController` 的原生日志过滤统一屏蔽，不影响音频播放。

升级 VLC 运行时不要直接整体覆盖为完整目录，否则会重新带回约 45 MB 未使用插件；
如后续确需视频、字幕或串流能力，再按需恢复对应目录。

## codec 精简清单

`plugins/codec` 按“只保留音频解码”继续裁剪：从 58 个文件、约 44.6 MB 降到 17 个文件、约 19.5 MB，
删除 41 个文件，节省约 25.1 MB。`libavcodec_plugin.dll` 是单体 DLL，同时包含音视频解码，无法安全拆分，保留。

### 已删除

视频解码 / 硬件加速：
`aom`、`dav1d`、`vpx`、`theora`、`schroedinger`、`dxva2`、`d3d11va`、`qsv`、`crystalhd`、`mft`、`dmo`、`rawvideo`、`rtpvideo`、`cdg`。

视频编码：
`x264`、`x26410b`、`x265`、`twolame`。

字幕 / 图文：
`libass`、`zvbi`、`aribsub`、`cc`、`cvdsub`、`dvbsub`、`kate`、`oggspots`、`scte18`、`scte27`、`spudec`、`stl`、`subsdec`、`substx3g`、`subsusf`、`svcdsub`、`t140`、`textst`、`ttml`、`webvtt`。

图片：
`jpeg`、`png`、`sdl_image`。

说明：封面图由 VLC 通过 `Meta.ARTWORK_URL` 提供原始字节，最终由 Compose/Sketch 解码显示，
不依赖 VLC 的 JPEG/PNG 图片解码插件；保留的 `libavcodec_plugin.dll` 也具备常见图片解码能力作为兜底。

### 已保留的音频 codec

`libavcodec`、`mpg123`、`faad`、`flac`、`vorbis`、`opus`、`speex`、`lpcm`、`g711`、`adpcm`、`aes3`、`araw`、
`uleaddvaudio`、`spdif`、`fluidsynth`、`ddummy`、`edummy`。

### 体积变化

| 项目 | 裁剪前 | 裁剪后 |
|---|---:|---:|
| codec 目录 | 约 44.6 MB（58 个文件） | 约 19.5 MB（17 个文件） |
| codec 节省空间 | - | 约 25.1 MB |
| `windows-x64/lib` 总计 | 约 135.6 MB（初始） | 约 65.45 MB（档位 A + codec 裁剪后） |

### 回归验证

- 本地文件：mp3、flac、m4a/aac、ogg/opus、wav
- 网络播放：HTTP 直链、HTTPS、HLS
- 播放操作：播放/暂停、拖动进度、上一首/下一首、音量调节
- 元数据与封面：本地内嵌封面、HTTP 封面、`data:` 封面、无封面歌曲
- 长时间播放与切歌后无 codec/decoder 加载错误

升级 VLC 运行时不要直接整体覆盖为完整目录；如需新增格式支持，按上面的分类单独恢复对应插件并重新回归。

You can also point Gradle to another runtime directory:
- `-PvlcRuntimeDir=C:\path\to\vlc-runtime`
- `VLC_RUNTIME_DIR=C:\path\to\vlc-runtime`

The build copies this directory into Compose Desktop app resources as `lib/`.
At runtime, vlcj discovers `compose.application.resources.dir/lib` directly,
without extracting a zip into `%LOCALAPPDATA%`.
