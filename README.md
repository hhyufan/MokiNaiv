# MokiNaiv

MokiNaiv 是 MokiDown 的 Android 移动端伴侣应用，用于浏览、整理和放映 NovelAI V5 `.naiv5` 提示词与图片库。

基于 **Jetpack Compose + Material 3 + Kotlin + Coil** 原生开发。

## 核心特性

1. **沉浸式图片幻灯片**
   - 全屏 Edge-to-Edge `HorizontalPager`
   - 双指捏合缩放（1x ~ 4.5x）与双击定点放大/复位
   - 自动播放、播放进度条、循环播放和屏幕常亮
   - 底部缩略图胶片条，支持点击跳转和分级色点提示

2. **薄涂提示词展示**
   - 6 类语法染色与图例：
     - 权重强化 `1.3::...::` / `{...}` · 琥珀黄
     - 负权重 `-0.8::...::` · 绯红
     - 弱化 `[...]` · 钢蓝
     - 画师 `artist:...` · 紫罗兰
     - 互动 `source#` / `target#` / `mutual#` · 翡翠绿
     - 文字 `Text: ...` · 樱粉
   - 一键复制正向、负向和 `novelaiv5 draw` 指令
   - 参数详情、多角色分段和 `@note` 备注

3. **批量导入与图片解析**
   - 支持 `.zip`、`.naiv5`、PNG/JPG/WebP/GIF/AVIF 和整个文件夹
   - 兼容 UTF-8 与 Windows GBK 编码压缩包
   - 支持相对路径图片、历史盘符路径后缀回退、同名配对
   - 读取 NovelAI PNG 内嵌 `tEXt/iTXt Comment` 元数据
   - 数字文件名自然排序

4. **年龄分级过滤**
   - 支持 `G`、`R-12`、`R-15`、`R-18`、`R-18G` 五级上限
   - 支持 `R-18*` / `R-18**` 等强制可见语法

## 构建

需要：

- JDK 17
- Android SDK，包含 API 36、Build Tools 35/36、NDK 29
- 可用的 Android 设备或模拟器

在项目目录直接构建：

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

安装到设备：

```powershell
adb install -r "app\build\outputs\apk\debug\MokiNaiv.apk"
```

## 可选辅助脚本

`run-android.ps1` 会在 Windows 上自动设置 JDK、Android SDK 和 Gradle 缓存环境：

```powershell
Set-ExecutionPolicy -Scope Process Bypass
.\run-android.ps1 :app:assembleDebug
```

如果只需要构建 APK，不依赖这个脚本也可以直接使用 `gradlew.bat`。
