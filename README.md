# EYU文件管理器

一个开源、可扩展的 Android 文件管理器。提供双面板管理、多存储引擎切换、完整的压缩包处理、APK 工具链与媒体浏览，代码按功能拆分为多个文件，便于维护和二次开发。

> 当前处于积极开发阶段，功能和接口可能随版本调整。

---

## 功能特性

### 文件浏览与管理
- **双面板**：横屏/平板自动双面板，竖屏单面板，可手动切换
- **多标签页**：左右面板各自维护独立标签；编辑器也支持多标签
- **视图切换**：列表 / 网格；**按类型分组显示**（图片/视频/音频/文档/压缩包/安装包/文件夹/其他，带吸顶标题）
- **抽屉按功能类型分组折叠**：侧边栏分为 存储位置 / 网络与远程 / 系统工具 / 文件管理 / 清理与分析 / 安全与隐私 / 同步与备份 / 显示与手势 / 其他，默认全收起，点分组标题展开
- **排序与过滤**：名称、大小、时间、类型排序；**自然排序**（`file2` 排在 `file10` 前）；隐藏文件、按扩展名隐藏、只看星标
- **路径记忆**：按目录记住滚动位置，返回时自动恢复
- **星标 / 书签**：文件星标、只看星标、目录书签与最近访问
- **搜索**：文件名搜索（含历史）、全文内容搜索；`.EYU_Vault` 隐私空间自动排除
- **回收站**：删除二次确认、可恢复、可清空、自动清理（7/30/90 天）
- **拖拽移动**：长按条目拖到另一侧面板，松手确认后移动
- **桌面快捷方式 / 小组件**：当前目录放桌面；AppWidget 一键打开指定目录

### 文件操作
- 复制、移动、重命名、删除、新建文件夹；**批量新建文件夹**（多行）
- 多选菜单：全选、反选、按类型选择、复制/移动、批量重命名、批量压缩、批量校验和（SHA-256，可导出 CSV）、复制路径/文件名、星标、创建硬/软链接
- **文件属性面板**：路径、类型、大小、时间、权限位，可按需计算 SHA-256
- **权限修改 (chmod)**：仅 Root 通道；`/sdcard` 等 FUSE 文件系统会明确提示无效
- **隐私空间 Vault**：PBKDF2(12 万次) + AES-256-GCM；文件/文件夹加密存放，忘记密码不可恢复；支持改密码（全量重加密）、后台/闲置自动锁定、全局排除
- **应用锁**：4–8 位 PIN（PBKDF2），退到后台自动上锁
- **定时增量备份**：按大小+mtime 判断，可选镜像删除，启动时自动跑到期任务
- **安全模式**：连续崩溃自动降级，关闭文件夹大小扫描

### 存储与分析
- **文件夹真实大小**：并发扫描、缓存、120k 文件上限，跳过 `Android/data|obb|media`
- **空间分析**：大文件 Top 100 + 文件夹占用，支持批量删除（走回收站）
- **磁盘占用方块图（Treemap）**：面积代表大小，点击下钻、返回上级
- **存储用量总览**：各卷已用/空闲进度、内部存储按扩展名占用 Top 12
- **任务中心**：统一显示传输/压缩进度，支持筛选、排序、复制错误、失败重试（SFTP/WebDAV）

### 压缩包
- **压缩**：ZIP、TAR、TAR.GZ/BZ2/XZ/ZST、7Z；ZIP 支持 AES-256，**7Z 支持密码加密**（内置 arm64 `7zz`）
- **解压**：支持常见格式；加密包解压时弹出密码框重试
- **包内浏览与预览**：查看条目、预览包内图片、提取单个/全部
- **包内编辑（ZIP）**：删除条目、重命名、添加文件；先写临时包再原子替换，失败不破坏原文件
- **批量解压**：多选压缩包分别解压到各自同名目录
- **分卷**：打包后按指定 MB 拆分；普通文件分卷/合并；损坏 ZIP 顺序扫描修复

### 网络
- **FTP 服务器**、**WebDAV 客户端与服务器**、**SMB**、**SFTP**（密码 / 私钥 + 口令）
- 局域网扫描
- **更新下载多线程**：Range 探测，≥2MB 拆 4 段并行，失败自动回退单线程断点续传

### 媒体与工具
- **视频播放**：续播、双击左右 ±10 秒、常亮、外挂字幕
- **音频播放**：续播、倍速记忆、均衡器（5 段预设）、同名 `.lrc` 歌词滚动显示、点歌词跳转、ID3 标签编辑
- **图片**：画廊、大图浏览、旋转/翻转、EXIF 查看与编辑（描述/作者/时间）、批量缩放与转格式（JPEG/WebP/PNG）、文字水印
- **文本编辑器**：查找替换、跳转行、字号调节、撤销/重做（80 步）、**自动保存延时可配置**、系统 TTS 朗读
- **Hex 查看/编辑**：字节级查看与编辑，保存走临时文件替换
- **PDF 预览**：系统 `PdfRenderer` 逐页渲染（无新增依赖）
- **其他**：SQLite 浏览器、文本 Diff、字体预览、APK 安装/签名/克隆/浏览/Manifest/分卷安装、Dex 浏览、校验和、日志查看、终端、剪贴板历史

---

## 构建

### 环境要求
- JDK 17
- Android SDK：compileSdk **37.1**（`compileSdk = 37` + `compileSdkMinor = 1`）、minSdk **26**、targetSdk **28**（刻意保留，用于 `requestLegacyExternalStorage`）
- Gradle **9.9.3**（CI 指定版本；AGP 9.5.3）
- 仅构建 **arm64-v8a**，内置 `lib7zz.so` 与 `libc++_shared.so`

> 目标 ABI 为 arm64-v8a。如使用 `./gradlew`，请先确认本机 Gradle 版本兼容。

### 命令行构建

```bash
# Debug
gradle assembleDebug

# Release（需配置签名）
gradle assembleRelease
```

产物位于 `app/build/outputs/apk/`。

Release 构建需要在 `app/build.gradle.kts` 或环境变量中配置签名信息，请勿将 keystore 提交到仓库。

### 关于 7z 加密组件

加密 7z 写入依赖内置 arm64 的 `7zz`（7-Zip 23.01），位于 `app/src/main/jniLibs/arm64-v8a/`。
构建该二进制的 NDK 打包仓库：<https://github.com/y3881811-oss/android-ndk-arm64>
7-Zip 组件遵循其原有 LGPL 许可。

### 应用图标

启动图标为青绿色文件夹 + 白色 EYU 镂空字，采用 Android 自适应图标（前景层 + 背景色 + mask），
兼容新旧启动器。资源位于 `app/src/main/res/mipmap-*`，颜色定义于 `values/ic_launcher_colors.xml`。

图标基于开源文件夹造型（Tabler Icons，MIT / Material Design Icons，Apache-2.0）用代码原创重绘，
字体为 DejaVu Sans Bold；均可商用与再分发。详见 `app/src/main/LAUNCHER_ICON_LICENSE.txt`。

---

## 项目结构

```
app/src/main/java/com/ertyu/
├── MainActivity.kt / AppRoot.kt / MainScreen.kt   # 入口与全屏页面路由
├── MainViewModel.kt + MainViewModel*.kt           # ViewModel 扩展文件（按功能拆分）
├── FilePanel.kt / FilePanelRow.kt / FilePanelToolbar.kt / FileActionDock.kt
├── DrawerContent.kt / DrawerContentGrouped.kt     # 抽屉入口 / 按类型分组折叠版
├── LogViewerScreen.kt / LogViewerScreenFixed.kt   # 日志查看器 / 紧凑布局修复版
├── ui/                                            # 选择操作面板、各类对话框
├── engine/                                        # 存储引擎、压缩包、加密、网络、分析等
│   └── audio/                                     # 播放服务与均衡器
├── model/                                         # 数据模型与 StateFlow Holder
└── widget/                                        # 桌面小组件
```

架构约定：
- 新增功能优先**新建文件**，尽量不修改已有文件；旧文件需要大改时，复制为 `*Fixed.kt` 后再把调用处改一行
- ViewModel 功能用 `fun MainViewModel.xxx()` 扩展文件拆分
- 页面状态用全局 `object XxxHolder { val state = MutableStateFlow(...) }`
- 全屏页面在 `AppRoot.kt` 的 `when` 链中分支（新页面放在 `else -> MainScreen(vm)` 之前）

---

## 技术栈

- **语言**：Kotlin 2.5.0
- **UI**：Jetpack Compose（BOM 2026.12.00）+ Material 3
- **构建**：AGP 9.5.3 / Gradle 9.9.3 / JDK 17
- **架构**：ViewModel + StateFlow，按功能拆分为多个扩展文件
- **存储**：SAF / Shizuku / Root 三级可切换
- **压缩**：Commons Compress / zip4j / junrar / xz / zstd-jni / 内置 7zz
- **媒体**：Media3 ExoPlayer / MediaController、系统 TextToSpeech、PdfRenderer
- **加密**：AES-256-GCM、PBKDF2-HmacSHA256、Android Keystore 风格存储
- **异步**：Kotlin Coroutines + Flow

---

## 路线图

- ☑ 双面板基础文件管理
- ☑ 选择模式、批量操作、回收站、压缩包
- ☑ Shizuku / Root 引擎接入
- ☑ APK 工具链（签名、克隆、浏览、Manifest、分卷安装）
- ☑ WebDAV / SFTP / SMB / FTP / 局域网扫描
- ☑ 主题、快捷键、隐私空间、任务中心、空间分析
- ☑ 媒体播放 / 编辑器 / 图像与 PDF 工具
- ☐ 真正的云盘客户端（OAuth 账号体系，暂不规划）

---

## 贡献

欢迎提交 Issue 和 Pull Request。

1. Fork 本仓库
2. 新建分支：`git checkout -b feature/your-feature`
3. 提交改动：`git commit -m "feat: add your feature"`
4. 推送分支：`git push origin feature/your-feature`
5. 提交 Pull Request

提交前请确保 Debug 构建通过。

---

## 许可证

本项目采用 GPL-3.0 许可证，详见 LICENSE。

GPL-3.0 具有传染性：基于本项目的衍生作品需以相同许可证开源。如需闭源或商业授权，请联系维护者。

---

## 联系

- 仓库：<https://github.com/y3881811-oss/ertyu>
- Issue：<https://github.com/y3881811-oss/ertyu/issues>
