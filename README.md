<p align="center">
  <img src="app/src/main/res/drawable-nodpi/mokinaiv_icon.png" width="180" alt="MokiNaiv 图标" />
</p>

<h1 align="center">MokiNaiv</h1>

<p align="center">MokiDown 生态中的 Android 伴侣应用：把 NovelAI V5 提示词、图片与分级内容带到手机。</p>

<p align="center">
  <a href="https://github.com/hhyufan/mokidown"><img src="https://img.shields.io/badge/MokiDown-生态-blue" alt="MokiDown" /></a>
  <img src="https://img.shields.io/badge/Android-24%2B-3DDC84?logo=android&logoColor=white" alt="Android 24+" />
  <img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.0" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
</p>

<p align="center">
  <a href="https://github.com/hhyufan/mokidown">MokiDown</a> ·
  <a href="https://github.com/hhyufan/mokidown/releases">下载 MokiDown</a> ·
  <a href="https://github.com/hhyufan/novelaiv5-prompt">NovelAI V5 插件</a> ·
  <a href="https://github.com/hhyufan/MokiNaiv/issues">反馈问题</a>
</p>

## 简介

**MokiNaiv 是 MokiDown 的 Android 伴侣应用**，为 MokiDown 的 NovelAI V5 工作流服务。

MokiDown 负责桌面端的 Markdown 编辑、`.naiv5` 文件整理和提示词创作；MokiNaiv 负责在 Android 手机上浏览、放映和整理同一套内容，让提示词库和图片库不局限在桌面端。

本项目不是独立的 NovelAI 客户端，而是 MokiDown 生态在移动端的延伸。

## 与 MokiDown 的关系

MokiNaiv 与 MokiDown 共享同一套内容组织方式：

* 读取 MokiDown 使用的 `.naiv5` 提示词文件；
* 薄涂染色语法与 MokiDown 的 [NovelAI V5 插件](https://github.com/hhyufan/novelaiv5-prompt) 保持一致；
* 支持与该插件相同的 `G` / `R-12` / `R-15` / `R-18` / `R-18G` 分级过滤语义；
* 图片与提示词可以在 MokiDown 中整理，再在 MokiNaiv 中浏览。

相关入口：

| 项目 | 地址 |
| --- | --- |
| MokiDown 主仓库 | https://github.com/hhyufan/mokidown |
| MokiDown 下载 | https://github.com/hhyufan/mokidown/releases |
| MokiDown 在线体验 | https://www.miaogu.xyz/ |
| NovelAI V5 插件 | https://github.com/hhyufan/novelaiv5-prompt |

## 功能

* **沉浸式图片幻灯片**：全屏 `HorizontalPager`、双指缩放、双击复位、自动播放、屏幕常亮和底部缩略图胶片条。
* **薄涂提示词查看**：完整还原 MokiDown NovelAI V5 插件的 6 类语法染色与图例，支持一键复制正向、负向和 `novelaiv5 draw` 指令。
* **逐行提示词翻译**：新建和编辑时自动显示中英对照。默认使用免费的 Google Translate，下载中英模型后可在设备端翻译，也可使用自定义兼容接口。[Google 设备端翻译说明](https://developers.google.com/ml-kit/language/translation)
* **批量图库导入**：支持 `.zip`、`.naiv5`、常见图片格式和文件夹导入，兼容 UTF-8 与 Windows GBK 压缩包，自动解析相对路径图片和 NovelAI PNG 元数据。
* **年龄分级过滤**：支持五级上限切换，以及 `R-18*` / `R-18**` 等强制可见语法；分类结果与 MokiDown 插件语义对齐。R-18 / R-18G 只能靠调高分级上限或 `R-18**` 放行，被屏蔽时不提供「临时查看此图」。
* **原生 Android 体验**：Jetpack Compose + Material 3，适配横竖屏和 Edge-to-Edge。

## .naiv5 可见性与搜索

```text
@visibility: search-only
@search: tags, title, note
@tags: 猫咪, 夜景
```

* `@visibility` 默认是 `always`。`search-only` 只在搜索命中时显示，`hidden` 会从浏览和搜索结果中隐藏文档。
* `@search` 支持组合 `tags`、`filename`、`title`、`prompt`、`note`。`all` 默认允许全部字段，`none` 排除所有搜索结果。
* `@tags` 支持中英文逗号，可分多行填写。解析时会合并并去重。

## 界面截图

截图按设置步骤演示：关闭过滤占位 → 开启过滤占位 → 在 R-12 下临时查看 R-15 → 切到 R-15 后 R-18 依旧打不开。

| R-12，关闭已过滤图片占位 | R-12，开启已过滤图片占位 | R-12，临时查看 R-15 |
| :---: | :---: | :---: |
| ![关闭过滤占位](screenshots/library-filter-off.png) | ![开启过滤占位](screenshots/library-filter-on.png) | ![临时查看 R-15](screenshots/slideshow-r15-temp.png) |

| 上限 R-15 时的 R-18 屏蔽页 | 文档详情（少女伏床猫咪哈气） | 纯图查看（樱花树下抱猫的少女） |
| :---: | :---: | :---: |
| ![R-18 不提供临时查看](screenshots/slideshow-r18-blocked.png) | ![文档详情](screenshots/detail.png) | ![纯图查看](screenshots/pure-open.png) |

截图来自 Android 模拟器实际界面：图包使用应用内置的「MokiNaiv 示例合集」，R-18 屏蔽页另外导入 converted 中的 34- 示例拍摄。R-18 / R-18G 只以模糊占位和屏蔽页出现，不提供「临时查看此图」。

## 快速开始

需要：

* JDK 17
* Android SDK，包含 API 36、Build Tools 35/36、NDK 29
* Android 设备或模拟器

在仓库根目录构建：

```powershell
.\gradlew.bat :app:assembleDebug
```

Linux / macOS：

```bash
./gradlew :app:assembleDebug
```

构建产物：

```text
app/build/outputs/apk/debug/MokiNaiv.apk
```

安装：

```powershell
adb install -r "app\build\outputs\apk\debug\MokiNaiv.apk"
```

Windows 本地开发也可以使用 `run-android.ps1`，它会辅助设置本机 JDK 和 Android SDK 环境：

```powershell
Set-ExecutionPolicy -Scope Process Bypass
.\run-android.ps1 :app:assembleDebug
```

需要自行准备 `JAVA_HOME` 和 `ANDROID_HOME` 时，直接使用 `gradlew.bat` 即可。

## 项目状态

MokiNaiv 目前处于 Android 原生开发阶段，功能仍在持续补齐。

界面截图将在后续版本补充；当前 README 不放置占位截图。

## 反馈与贡献

* 问题反馈：[MokiNaiv Issues](https://github.com/hhyufan/MokiNaiv/issues)
* MokiDown 相关问题：[MokiDown Issues](https://github.com/hhyufan/mokidown/issues)
* 如果这个项目对你有帮助，欢迎 Star [MokiDown](https://github.com/hhyufan/mokidown) 和 [MokiNaiv](https://github.com/hhyufan/MokiNaiv)。
