# 快捷下载 · 手机独立版（QuickJet Mobile）

手机自己跑 yt-dlp，**不需要电脑**，不需要同一个 WiFi。

## 和「安卓壳」的区别

|      | 壳版 quickjet-webview | 手机版（本仓库） |
| ---- | ---------------------- | ---------------- |
| 体积 | 141 KB | 约 50–70 MB |
| 下载在哪跑 | 电脑 | 手机自己 |
| 需要电脑 | 必须开着 | 不需要 |
| 最低系统 | Android 6 | Android 7 |
| 支持平台 | 电脑版支持什么就支持什么 | yt-dlp 支持的平台（B站/YouTube 成熟，抖音看风控） |

## 技术栈

- `io.github.junkfood02.youtubedl-android:library:0.18.1`：内含预编译 Python、yt-dlp、QuickJS（应对 JS 挑战）
- `io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1`：音视频合并
- 只打 `arm64-v8a`，包体减半
- `jniLibs.useLegacyPackaging = true` + `extractNativeLibs="true"`：库要求 `.so` 以真实文件落盘

## 许可证提醒

`youtubedl-android` 与 ffmpeg 均为 **GPL-3.0**。链接它的 App 若对外分发，
按 GPL 要求需以同许可证开源。自用无影响；商用闭源需另想办法（换 LGPL 构建的 ffmpeg，
或改成「服务端解析 + 手机只做下载」）。

## 拿 APK

```
https://raw.githubusercontent.com/malegetang/quickjet-mobile/main/dist/app-debug.apk
```

## 用法

1. 首次打开会先解压引擎，等十几秒，状态显示「已就绪」；
2. 复制链接 → 点「粘贴」→「开始下载」；
3. 也可从其他 App「分享到快捷下载」直接带链接进来；
4. 下完自动存到 `手机存储/Download/快捷下载/`。

平台改了解析规则就点「更新下载引擎」，在 App 内拉最新 yt-dlp，不用重新装包。
