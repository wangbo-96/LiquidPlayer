# Liquid Player 工程协作规范（AGENTS.md）

## 1. 项目定位与模块结构

Liquid Player 是基于 AndroidX Media3 + FFmpeg 软解扩展（NextLib）与高通透液态玻璃（Liquid Glass）视觉体系构建的本地全格式视频播放器。

采用双模块结构，边界清晰，禁止无必要的过度分层：

- `:design`（`com.github.wangbo96.liquidplayer.design`）：高通透液态玻璃渲染底座、日夜冰晶主题、公共胶囊/卡片/弹窗组件与纯状态驱动的 Compose 页面。
- `:app`（`com.github.wangbo96.liquidplayer`）：
  - `data/`：Room 数据库（`AllMedias`、`PlayHistory`、`PlayList`、`PlayListItem`、`VaultVideo`）、DataStore 偏好仓库与 MediaStore/文件系统视频库扫描。
  - `player/`：Media3 + NextLib 软硬解播放控制器、后台伴音 `VideoPlaybackService`、音效、字幕解析与手势/截图。
  - `vault/`：私密视频保险箱鉴权（PIN + 生物识别）、AES-CTR 流式加密沙盒与 `Media3 DataSource`。
  - `cast/`：纯协程 DLNA 局域网投屏（SSDP 搜索、本地 Range HTTP 流服务、UPnP SOAP 控制）。

## 2. 构建基线与常用命令

- JDK 21：`JAVA_HOME` 指向 `C:\Program Files\Java\jdk-21`
- Android SDK：`compileSdk = 35`、`targetSdk = 35`、`minSdk = 24`
- 架构策略：默认仅打包 `arm64-v8a` 单架构，可通过 `-PtargetAbi=arm64-v8a` 或 `-PtargetAbi=all` 覆盖。

Windows PowerShell 构建命令示例：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease -PtargetAbi=arm64-v8a
```

## 3. 代码风格与红线

1. 优先保证代码易读、易懂、执行流程从上到下直白清晰，优先提前返回，避免过度封装与形式主义设计模式。
2. 源码中的注释与文档字符串统一使用简洁准确的中文，重点说明目的、原因与关键约束。
3. `.md` 文档中禁止使用英文波浪号表示范围或约数，范围统一使用短横线（例如 `4-6`、`0.25x-4.0x`），约数统一使用中文“约”。
4. 严禁读取或扫描 `.ignore` / `.ignores` 目录；严禁将 `base.apk`、`local.properties` 或签名密钥纳入 Git 跟踪。
5. 私密保险箱页面必须强制开启 `WindowManager.LayoutParams.FLAG_SECURE`，PIN 码严禁明文保存，加密视频流式解密播放绝不落地临时明文文件。
6. 严禁引入独立音乐播放器、VIP 付费墙、广告 SDK、Firebase 统计、Google Chromecast 或在线字幕爬虫。
7. 每次有功能修改、新增或删除时，必须自动同步更新 `README.md`，保持文档与当前实际功能一致。
