# BBSpace 二改 Agent Guide

> 本文件是给 AI coding agent 的项目理解文档。修改代码前请通读。

## 项目背景

**BBSpace（哔哔空间）** 是一个第三方 B 站 Android 客户端，基于 Jetpack Compose + Media3 + 自实现 gRPC 协议。

- **上游仓库**：`naaammme/bbspace`（https://github.com/naaammme/bbspace）
- **二改仓库**：`maochenyu-me/bbspace`（本仓库）
- **License**：GPL-3.0（二改须保持开源）

## Git 分支策略

| 分支 | 用途 | 说明 |
|------|------|------|
| `main` | 对比/合并上游更新 | 保持与上游同步，不直接改动 |
| `app` | 二改基线分支 | 已合入的二改改动都先落在这里，是所有功能分支的起点 |
| `feat/<名称>` | 单个功能的开发分支 | 从 `app` 切出，完成后合回 `app`（详见下方「功能开发流程」） |

**约定：功能开发必须走功能分支，不要直接在 `app` 上写代码。**

理由：功能分支的生命周期短、改动范围可控，合并回 `app` 时如果和上游冲突，只需要 rebase 这一个功能分支，不会污染整个 `app` 历史。

**同步上游流程**（定期做）：

```bash
# 添加上游 remote（只需一次）
git remote add upstream https://github.com/naaammme/bbspace.git

# 拉取上游并合并
git fetch upstream
git checkout main
git merge upstream/main

# 切到二改基线分支，合并 main 的更新
git checkout app
git merge main   # 或 git rebase main
```

> ⚠️ rebase/merge 时如遇冲突，**优先保留自己的改动**，上游变更按需吸收。冲突高发区域：`feature/video/`（SponsorBlock 相关文件是二改独有的）。

**功能开发流程**（每次做新功能都走这一套）：

```bash
# 1. 确保 app 是最新的
git checkout app
git pull origin app

# 2. 从 app 切出功能分支
git checkout -b feat/xxx        # xxx 用简短的英文标识，如 feat/sponsor-block-skip

# 3. 开发、提交
#    小步提交，每个 commit 只做一件事

# 4. 同步上游时，先合 main 到 app
git checkout app
git fetch upstream
git merge main                  # 把上游最新改动合进来

# 5. 把功能分支 rebase 到最新 app 上，再合回
git checkout feat/xxx
git rebase app                  # 如果有冲突，只解决这一个功能范围内的
git checkout app
git merge feat/xxx              # fast-forward 或 no-ff 均可

# 6. 清理
git branch -d feat/xxx
git push origin app
```

**原则**：
- **不要直接在 `app` 上提交功能代码** — `app` 只用来合入已验证的功能分支
- **功能分支保持短命** — 一个分支对应一个功能/一个 PR，完成就合、合完就删
- **改动范围最小化** — 新功能尽量新建文件，少改已有文件；非要改就在改动处加清晰注释
- **和上游强耦合的文件谨慎改** — `settings.gradle.kts`、`libs.versions.toml`、`build-logic/` 这些文件上游改动频繁，二改能不碰就不碰；确需修改时单独一个 commit，方便 rebase 时识别

## 技术栈（当前版本）

| 类别 | 技术 | 版本 |
|------|------|------|
| 语言 | Kotlin | 2.2.21 |
| 构建 | AGP | 8.13.2 |
| UI | Jetpack Compose BOM | 2026.06.00 |
| 设计 | Material 3 | BOM 内置 |
| DI | Hilt | 2.58 |
| 播放器 | Media3 | 1.11.1 |
| 弹幕 | DanmakuFlameMaster | 1.0.7（jitpack） |
| 数据库 | Room | 2.8.5 |
| 存储 | DataStore | 1.3.0 |
| 网络 | OkHttp 4.12.0 + Retrofit 2.11.0 + Protobuf 4.29.2 |
| 序列化 | kotlinx.serialization | 1.9.0 |
| 图片 | Coil | 3.4.0 |
| 导航 | Navigation Compose | 2.9.8 |
| 协程 | kotlinx.coroutines | 1.10.1 |
| KSP | ksp | 2.2.21-2.0.5 |

**SDK 配置**：`compileSdk = 36`, `minSdk = 24`, `targetSdk = 36`, `JVM target = 17`

所有版本集中在 `gradle/libs.versions.toml`（Version Catalog），升级依赖只改这一个文件。

## 架构分层

采用三层 Clean Architecture 多模块设计，共 45 个 module。

```
app/                        ← 应用入口（MainActivity, PlaybackHost, 导航实现）
  ├── navigation/           ← AppContentNavigator: ContentNavigator 接口实现
  ├── playback/             ← 小窗播放宿主 + Media3 PlaybackService
  └── BiliApplication.kt    ← @HiltAndroidApp

infra/ (基础设施层，7 模块)
  ├── protobuf/             ← B 站 Protobuf 协议定义
  ├── crypto/               ← 设备指纹、签名算法（DeviceIdentity）
  ├── network-http/         ← OkHttp + Retrofit + DNS 解析（阿里/腾讯/Cloudflare DoH）
  ├── network-grpc/         ← 自实现 B 站 gRPC over HTTP/1.1
  ├── network-web/          ← WebView 相关
  ├── coldstart/            ← 冷启动优化
  └── player/               ← Media3 封装

core/ (业务逻辑层，21 模块)
  ├── model/                ← 纯数据类 + 路由模型（VideoTarget, LiveRoute 等）
  ├── common/               ← 日志、常量、UA 构造
  ├── auth/                 ← 登录/账号管理
  ├── video/                ← 视频播放业务（PlaybackController, SponsorBlock, 弹幕会话）
  ├── feed/ / dynamic/ / search/ / ...  ← 各业务领域
  ├── designsystem/         ← 设计系统（主题、颜色、通用组件）
  └── navigation/           ← ContentNavigator 接口 + LocalContentNavigator

feature/ (UI 功能层，17 模块)
  ├── home/ / video/ / live/ / ...     ← 各功能入口
  └── 每个 feature 模块 = bbspace.android.feature 约定插件
       自动应用 library + compose + hilt
```

**依赖规则**：
- `feature` → 依赖 `core` 各模块，不依赖 `infra`（间接依赖）
- `core` → 可依赖 `infra`，不依赖 `feature`
- `infra` → 不依赖上层
- `app` → 依赖所有需要的模块

## 关键约定（必须遵守）

### 约定插件（build-logic/convention）

新建模块时不要手写 Gradle 配置，直接应用对应约定插件：

```kotlin
// feature 模块 build.gradle.kts
plugins {
    alias(libs.plugins.bbspace.android.feature)
}

// core 模块（需 Hilt + Room）
plugins {
    alias(libs.plugins.bbspace.android.library)
    alias(libs.plugins.bbspace.android.hilt)
    alias(libs.plugins.bbspace.android.room)  // 如需 Room
}

// core 模块（需 Compose 预览）
plugins {
    alias(libs.plugins.bbspace.android.library)
    alias(libs.plugins.bbspace.android.compose)
}
```

### 包名

统一使用 `com.naaammme.bbspace.*`，不要改名。debug 构建自动加 `.debug` 后缀。

### 导航模式

- 每个跨模块的跳转通过 `ContentNavigator` 接口（`core/navigation`）
- 各 feature 模块暴露 `navigateToXxx()` 扩展函数给 `NavHostController`
- `app/navigation/AppContentNavigator.kt` 是唯一实现类
- UI 中通过 `LocalContentNavigator.current` 使用（Compose CompositionLocal）

新增跳转页面时：
1. 在 `core/navigation/ContentNavigator.kt` 加接口方法（如需跨模块跳转）
2. 在 `app/navigation/AppContentNavigator.kt` 实现它
3. 在对应 feature 模块加 `navigateToXxx(navController, ...)` 扩展函数

### ViewModel 模式

- 使用 `@HiltViewModel` + `@Inject constructor`
- 状态用 `StateFlow`，一次性事件用 `Channel` 或 `SharedFlow`
- 用 `stateIn` / `stateInWhileSubscribed` 转换 Flow 为 StateFlow
- 不使用已废弃的 `kotlin-android-extensions` 或 Synthetic

### Compose 规范

- 页面级 Composable 拆分：`XxxScreen`（入口）→ 各子组件
- 状态提升到 ViewModel，UI 层只做渲染
- `remember` / `derivedStateOf` / `key` 按需使用，避免不必要重组
- `@Stable` 标注导航器等稳定对象

## 二改改动清单（app 分支已加的功能）

以下改动属于本仓库独有，同步上游时需重点关注冲突：

### SponsorBlock（跳过赞助片段）

- `core/video/src/main/java/.../core/video/playback/sponsorblock/SponsorBlockClient.kt`
- `core/video/src/main/java/.../core/video/playback/sponsorblock/SponsorBlockSession.kt`
- `feature/video/src/main/java/.../feature/video/player/SponsorBlockUi.kt`
- 相关：`VideoViewModel.sponsorBlockState` / `performSponsorBlockAction()`
- 相关：`VideoPlaybackController.sponsorBlockState`

## 代码风格

- **语言**：Kotlin，注释和日志用中文
- **日志**：统一用 `com.naaammme.bbspace.core.common.log.Logger`（`Logger.d/w/e`），不用 `Log.e` 或 `println`
- **命名**：类 PascalCase，函数/变量 camelCase，常量 UPPER_SNAKE
- **依赖声明**：全部通过 Version Catalog (`libs.xxx`)，不硬编码版本号
- **不要加多余注释**，代码自解释；复杂逻辑写简短中文注释

## 常用命令

> ⚠️ **验证代码能不能编译，不要用 `assembleDebug`**（包含打包+R8混淆+lint，十来分钟，对验证编译毫无必要）。用下面的分层命令。

### 编译验证（agent 默认用这个）

```bash
# 改哪个模块就验哪个模块（最快，只编译该模块 Kotlin，跳过打包/混淆/lint）
bash .workbuddy/verify.sh :feature:video
bash .workbuddy/verify.sh :core:video

# 改了业务逻辑要确认测试（编译 + 该模块单元测试）
bash .workbuddy/verify.sh :core:video --test

# 改了跨模块公共代码，验证整个 app 编译链（不出 APK）
bash .workbuddy/verify.sh

# 全量编译验证（最慢，一般不用）
bash .workbuddy/verify.sh --all
```

**实测**：`verify.sh :core:model` 约 34s；对比完整 `assembleDebug` 十几分钟。
**关键**：`verify.sh` 默认 `--no-daemon`，避开和后台 `build.sh` 抢缓存锁（否则会报 `fileHashes.lock 拒绝访问`）。

### 打包（只有「要装到手机」才用）

```bash
# 构建 APK（arm64 单架构 + release，签名）
bash .workbuddy/build.sh --arm64 --release

# 其它选项：--debug / --armv7 / --abi <列表> / --install / --clean / --no-parallel
# 本地网络拉不动依赖时，改用 CI：gh workflow run build-fork.yml --ref app -f abi=arm64-v8a -f build_type=release
```

### 其它

```bash
# 静态检查
./gradlew lint

# 清理
./gradlew clean
```

## 测试

- **框架**：JUnit 4 + MockK + MockWebServer（见 `libs.versions.toml`）
- **CI**：GitHub Actions 自动跑 `testDebugUnitTest`（`.github/workflows/test.yml`）
- **已有测试**：
  - `infra/network-grpc/` → `GrpcFrameCodecTest`
  - `infra/network-http/` → `BiliRestClientTest`
  - `feature/bbspace/` → `CommentFootprintMapperTest`
- **约定**：新增业务逻辑尽量写单元测试，放 `src/test/java/`

## 踩坑注意事项

1. **`gradle.properties` 有中文注释但被存成了 GBK**（显示 `??`）：这是历史遗留，文件里实际是 GBK 编码的中文注释。修改该文件时不要把注释改坏，用 UTF-8 保存会乱码。只改值就行。

2. **lint 已禁用 `NullSafeMutableLiveData`**：在 `build.gradle.kts`（根级）全局禁用了这个规则，不要重复配置。

3. **`settings.gradle.kts` 里 DanmakuFlameMaster 的 includeBuild 被注释掉**：当前用的是 jitpack 版本。如果需要本地调试弹幕库，取消注释并确保 `../DanmakuFlameMaster` 目录存在。

4. **abi splits 启用**：构建会产出 `app-arm64-v8a-debug.apk` 和 `app-armeabi-v7a-debug.apk` 两个文件，不是通用的。

5. **`buildConfig = true`**：`BuildConfig.DEBUG` 在各模块可用，日志初始化依赖它。

6. **`usesCleartextTraffic="true"`**：AndroidManifest 里开了明文流量，不要去掉（某些 CDN 需要）。

7. **B 站 API 是私有的**：所有接口来自逆向分析，上游更新频繁会改接口，同步上游前先看上游 changelog。

8. **不要引入新依赖**：除非确有必要，优先用项目已有的库解决。引入新依赖要更新 `libs.versions.toml` 并说明原因。

## 给 Agent 的行为约定

- **改完代码的验证方式**（最重要，详见「常用命令」）：
  - 默认 `bash .workbuddy/verify.sh :模块名` — 只编译该模块 Kotlin，几秒到几十秒
  - 改业务逻辑加 `--test` — 顺带跑单元测试
  - **禁止**把 `assembleDebug` 当「编译验证」用 — 那是打包，慢十倍且对验证编译没意义
  - 只有「要装到手机/出 APK」才用 `build.sh`
- **改动前先读**：涉及哪个模块就先读那个模块已有的代码，遵循现有风格
- **最小改动**：不做无关重构，一次改动只解决一个问题
- **测试优先**：新增业务逻辑先写测试（参考 superpowers TDD 流程）
- **同步安全**：跨模块改动后跑一遍 `testDebugUnitTest` 确认没破坏
- **文档同步**：改了架构或新增模块要更新本文件
