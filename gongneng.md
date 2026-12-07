# 功能改动记录

> 本文件记录二改新增的功能及其涉及的文件位置，方便后续更新合并上游时识别本仓库独有的改动。
> 每次新增功能或改动代码文件，追加到本文件。

---

## 搜索页热搜 + 搜索历史增强（feat/search-hot-search，2026-12-06）

### 功能说明
- **大家都在搜**：搜索页空白态顶部展示 B 站热搜，双列网格 + 徽标（前三名"热"），固定显示 10 个，完整列表走「完整榜单」独立页，点击词条直接搜索
- **热搜操作**：标题行提供「完整榜单」入口（右箭头）、刷新（Refresh）、显示/隐藏开关（眼睛图标 `Outlined.Visibility/VisibilityOff`，关闭后隐藏词条但保留面板，随时可恢复）
- **完整榜单页**：独立路由页，按排名展示（前三名彩色高亮），带刷新，点击词条跳到搜索结果页
- **搜索历史增强**：新增「记录开关」（眼睛图标切换，关闭后新搜索不写入历史，已有记录保留）、「清空」按钮（带确认弹窗）、排序切换（最新/最热）

### 数据来源
- 热搜接口：`https://api.bilibili.com/main/hotword?limit=30`（公开接口，无需 WBI 签名）

### 新增文件
| 文件 | 说明 |
|------|------|
| `core/model/src/main/java/com/naaammme/bbspace/core/model/search/HotSearchModels.kt` | 热搜数据模型 `HotSearchItem` / `HotSearchResult` |
| `feature/search/src/main/java/com/naaammme/bbspace/feature/search/hot/HotSearchPanel.kt` | 搜索页「大家都在搜」面板组件 |
| `feature/search/src/main/java/com/naaammme/bbspace/feature/search/hot/HotSearchRankingScreen.kt` | 完整榜单页 Screen |
| `feature/search/src/main/java/com/naaammme/bbspace/feature/search/hot/HotSearchRankingViewModel.kt` | 完整榜单页 ViewModel |
| `feature/search/src/main/java/com/naaammme/bbspace/feature/search/hot/HotSearchRankingNavigation.kt` | 榜单页路由 + `navigateToHotSearchRanking()` |

### 修改文件
| 文件 | 改动 |
|------|------|
| `infra/network-http/.../BiliRestClient.kt` | 新增 `getPlain()`：无签名 GET 请求（供公开 hotword 接口用） |
| `core/search/.../SearchHistoryDao.kt` | 新增 `clearAll()`：清空全部搜索历史 |
| `core/search/.../SearchRepository.kt` | 新增 `fetchHotSearch()` 拉热搜、`clearHistory()`；注入 `BiliRestClient`；新增端点常量 |
| `core/search/build.gradle.kts` | 新增依赖 `:core:settings`、`:infra:network-http` |
| `core/settings/.../AppPrefs.kt` | 新增 `SearchPrefs`（`hotSearchEnabled`、`recordSearchHistory` 两个开关） |
| `feature/search/.../SearchViewModel.kt` | 新增热搜状态/加载、开关切换、清空历史；`submitSearch` 尊重记录开关 |
| `feature/search/.../SearchScreen.kt` | 空白态接入热搜面板 + 历史面板；新增 `initialKeyword`、`onOpenRanking` 参数 |
| `feature/search/.../history/SearchHistoryPanel.kt` | 新增记录开关、清空按钮、关闭提示；签名新增 `onClear`/`recordEnabled`/`onToggleRecord` |
| `feature/search/.../navigation/SearchNavigation.kt` | 新增 `onOpenRanking` 回调；支持 `?keyword=` 带词进入自动搜索 |
| `feature/search/build.gradle.kts` | 新增依赖 `:core:settings` |
| `app/.../navigation/AppNavHost.kt` | 注册 `hotSearchRankingScreen` 路由；传入 `onOpenRanking`；热搜词跳转用 `navigateToSearchWithKeyword` |

### 上游合并注意
- 这些改动全部标注了 `// 二改新增` 或 `// 二改` 注释，合并冲突时优先保留本仓库改动
- `SearchHistoryPanel` / `SearchScreen` / `SearchViewModel` 签名有变更，若上游也改了这几个文件需仔细对比
- **已引入 `material-icons-extended` 依赖**（`libs.versions.toml` + `feature/search/build.gradle.kts`），用于热搜/搜索历史的眼睛图标（`Outlined.Visibility/VisibilityOff`）。R8 会按需裁剪，APK 增量可忽略。若上游也加了此依赖可能冲突
- **热搜接口返回的 `list` 在顶层，不在 `data.list`**（2026-12-06 修复）。若换成 WBI `search/square` 则 `list` 在 `data.trending.list`，需重新解析
- **hotword 接口无 `name_type` 字段**，所以徽标只有前三名"热"标，没有"梗""新""爆"等区分。完整徽标需要换 WBI `search/square` 接口并实现 WBI 签名（暂未做）
- `SearchHistoryPanel` 内部用 `Column` 而非 `LazyColumn`（避免嵌套在搜索页外层 `LazyColumn` 中收到无限高度约束崩溃）

---

## 视频自动播放开关（feat/video-autoplay-setting，2026-12-06）

### 功能说明
- 播放器「更多 → 播放设置」里新增「自动播放」开关，控制打开视频是否自动起播
- 关闭后：打开视频、自动连播切下一集都停在暂停状态，需手动点播放
- DataStore 持久化，与其他播放设置一致；默认开启（保持现有自动播行为）

### 修改文件
| 文件 | 改动 |
|------|------|
| `core/settings/.../AppPrefs.kt` | `PlaybackPrefs` 新增 `autoPlay` 布尔项（DataStore 持久化，默认 `true`） |
| `core/video/.../VideoPlaybackController.kt` | `openVideo` / `switchTo` / 错误恢复 三处 `nextPlayWhenReady` 从硬编码 `true` 改为读 `playbackPrefs.autoPlay.current`；`play()` 用户主动点播保持 `true` |
| `feature/video/.../player/VideoPlaybackSheet.kt` | 播放设置 `switches` 列表新增「自动播放」开关项 |

### 上游合并注意
- `VideoPlaybackController` 的 `openVideo` / `switchTo` / catch 块内 `nextPlayWhenReady = ...` 赋值行是二改点，上游若改动这三处需重点对比
- `PlaybackPrefs` 与 `PlaybackSettingsSection` 的 switches 列表是高频追加区，冲突概率中等

---

## 设置备份导入导出（feat/backup-restore，2026-12-06）

### 功能说明
- 设置页「恢复默认设置」卡片上方新增「备份与恢复」卡片
- **导出备份**：一键把「设置页全部配置 + 播放器『更多』面板的播放/弹幕设置 + B 站账号登录态」打包导出为 JSON 文件，走系统 SAF 文件选择器选保存位置，默认文件名 `bbspace_backup_yyyyMMdd_HHmmss.json`
- **导入备份**：从备份文件恢复上述全部内容，走 SAF 选文件，导入前弹窗二次确认（覆盖式恢复，不可撤销）
- 设置配置与播放器「更多」设置同存于 `app_settings` DataStore，文件层面无法拆分，故**整包备份**（克喵确认）
- 登录态**原样导出**（含 access_token/refresh_token/cookies，克喵确认），备份文件含敏感凭证需自行妥善保管
- 导出跳过运行时状态键 `interest_done`（非用户配置）；导入按原始类型精确还原（boolean/int/long/float/string），版本号校验防止高版本备份误导入
- **导入前弹窗提示「导入后请重启应用以确保登录态生效」**（覆盖式恢复 + 登录态需重启同步）

### 新增文件
| 文件 | 说明 |
|------|------|
| `core/settings/.../backup/BackupManager.kt` | 备份核心逻辑：`exportBackup()` 导出设置+账号 JSON、`importBackup()` 解析并恢复；`BackupResult` 结果统计 |
| `feature/settings/.../BackupSettingsCard.kt` | 设置页备份入口卡片（SAF 导出/导入 + 导入确认弹窗） |
| `feature/settings/.../BackupViewModel.kt` | 备份 ViewModel：调用 BackupManager 读写 SAF Uri，管理 `BackupUiState` 处理状态与结果反馈 |

### 修改文件
| 文件 | 改动 |
|------|------|
| `core/settings/.../AppPrefs.kt` | `SettingStore` 新增 `readAllRaw()` / `writeAllRaw()`（internal，按原始类型读写全部键值对，供备份用） |
| `core/auth/.../AuthStore.kt` | 二改修复：新增 `exportCurrentAuth()` / `importCurrentAuth()`，备份时同步当前登录态（当前凭证 `mid/access_token/cookies_json` 与账号列表是两组独立键，原逻辑漏了这块导致导入后未登录） |
| `core/settings/build.gradle.kts` | 新增依赖 `:core:auth`（BackupManager 需读取 AuthStore 账号登录态） |
| `feature/settings/.../SettingsScreen.kt` | home 列表在「恢复默认设置」卡片前插入「备份与恢复」卡片项 |
| `feature/settings/build.gradle.kts` | 新增依赖 `material-icons-extended`（备份图标）、`androidx.activity.compose`（SAF 文件选择器） |

### 备份文件格式（JSON）
```
{
  "version": 1,
  "export_time": 1765012345678,
  "settings": { "<key>": {"type": "boolean|int|long|float|string", "value": "..."} },
  "auth": [ { "mid": ..., "access_token": ..., "refresh_token": ..., "cookies": [...] } ]
}
```

### 上游合并注意
- 全部改动标注了 `// 二改新增` 注释，冲突时优先保留本仓库改动
- `SettingStore` 新增的 `readAllRaw`/`writeAllRaw` 是二改独有，上游若也改 `AppPrefs.kt` 的 `resetAllSettings` 附近需对比
- `core/settings` 新增了 `:core:auth` 依赖（auth 不反向依赖 settings，无循环），上游若调整 settings 模块依赖需留意
- `BackupSettingsCard` / `BackupViewModel` 是全新文件，无冲突风险
- 设置页新增了 `material-icons-extended` 和 `activity-compose` 依赖，上游若也引入这两个依赖可能重复声明

---

## 视频播放器中部滑动切换全屏（feat/center-swipe-fullscreen，2026-12-06）

### 功能说明
- 画面中部竖向滑动进入/退出全屏，参照复刻 BiliPai：非全屏上滑进全屏、全屏下滑退全屏（可反向）
- 判定逻辑：屏幕左侧区域=亮度、右侧区域=音量、中间区域=全屏功能区；竖向拖动累积超过阈值（50dp）后松手触发
- 适配三类播放器：普通视频（VideoPlayerPane）、直播（LivePlayerPane）、下载视频（DownloadPlayerPane）
- 适配横竖屏：横屏全屏时中间区域竖向滑动同样响应（下滑退全屏/上滑退全屏）
- **音视频设置新增「手势」分区，两个开关（默认全关）**：
  - 中部滑动切换全屏（总开关）
  - 全屏滑动手势方向反转（开启后下滑进全屏/上滑退全屏；仅在总开关开启时可调）

### 判定逻辑核心（复用 infra/player）
- 非全屏 + 非反向：上滑进全屏
- 非全屏 + 反向：下滑进全屏
- 全屏 + 非反向：下滑退全屏
- 全屏 + 反向：上滑退全屏

### 新增文件
| 文件 | 说明 |
|------|------|
| `infra/player/.../CenterSwipeFullscreen.kt` | 纯判定逻辑：`resolveSwipeZone`（分区）、`shouldToggleFullscreenBySwipe`（阈值触发）、`fullscreenSwipeHintFraction`（跟随提示进度） |
| `infra/player/.../SwipeFullscreenGesture.kt` | 可复用 `Modifier.centerSwipeFullscreenGesture(...)`：给直播/下载等无手势基础设施的播放器叠加中部竖滑全屏检测 |
| `infra/player/src/test/.../CenterSwipeFullscreenTest.kt` | 判定逻辑单元测试（分区、阈值触发、方向反转、提示进度），JUnit 4 |

### 修改文件
| 文件 | 改动 |
|------|------|
| `infra/player/build.gradle.kts` | 新增 `testImplementation(libs.junit)` 测试依赖 |
| `core/settings/.../AppPrefs.kt` | `PlaybackPrefs` 新增 `centerSwipeFullscreenEnabled` / `fullscreenSwipeReverse` 两个开关（默认 false） |
| `feature/settings/.../SettingsUi.kt` | `SettingSwitch` 新增可选 `enabled` 参数（控制方向反转项在主开关关闭时置灰） |
| `feature/settings/.../AudioVideoSettingsScreen.kt` | 音视频设置新增「手势」分区 + 两个开关；收集主开关状态控制反转项可用性 |
| `feature/video/.../VideoGestureController.kt` | `DragType` 新增 `FullscreenSwipe`；`videoGestures` 新增 `centerSwipeFullscreenEnabled`/`fullscreenSwipeReverse`/`isFullscreen`/`onToggleFullscreen` 参数；中部竖滑进入全屏手势，Drag 阶段更新提示 fraction，DragEnd 阶段按阈值回调 `onToggleFullscreen` |
| `feature/video/.../VideoPlayerPane.kt` | 收集两个开关，透传给 `VideoPlayerOverlay` 和 `videoGestures`；`VideoPlayerOverlay` 签名新增两个参数 |
| `feature/video/.../VideoViewModel.kt` | 新增 `centerSwipeFullscreenEnabled` / `fullscreenSwipeReverse` 两个 StateFlow |
| `feature/live/.../LiveViewModel.kt` | 同上，新增两个 StateFlow |
| `feature/live/.../LiveScreen.kt` | 收集两个开关，透传给 `LivePlayerPane` |
| `feature/live/.../LivePlayerPane.kt` | 签名新增 `centerSwipeFullscreenEnabled`/`fullscreenSwipeReverse`；手势区叠加 `centerSwipeFullscreenGesture(...)` |
| `feature/download/.../DownloadPlayerViewModel.kt` | 新增两个 StateFlow |
| `feature/download/.../DownloadPlayerPane.kt` | 内部收集开关，手势区叠加 `centerSwipeFullscreenGesture(...)` |

### 上游合并注意
- 全部改动标注 `// 二改新增` 注释，冲突时优先保留本仓库改动
- **`infra/player` 新增了 `testImplementation(libs.junit)`**，上游若也加 junit 依赖可能重复声明（低风险）
- **`VideoGestureController.videoGestures` 签名有变更**（新增 4 个尾部参数），上游若也改这个函数需仔细对比
- **`VideoPlayerOverlay` / `LivePlayerPane` / `DownloadPlayerPane` 签名有变更**，上游若同步改动这些 Composable 需留意
- `SwipeFullscreenThresholdDp` 保持 public（跨模块被 feature/video 访问），上游合并时若有人改它为 internal 会编译失败
- **视频播放器走 `videoGestures` 内部集成**（避免与中央手势区事件竞争），直播/下载走 `Modifier.centerSwipeFullscreenGesture(...)` 叠加——两条路径都要留意
- 中部滑动仅识别起点在画面中间区域（左右各 20% 留给亮度/音量，与 BiliPai 一致），横竖屏均响应
- **功能分支 `feat/interaction-icon` 已合并回 `app`（2026-12-07 克喵测试确认后合并，功能分支已删除）**

---

## 交互栏图标化（feat/interaction-icon，2026-12-07）

### 功能说明
- **新增设置开关**：外观设置页新增「交互栏图标化」开关（默认关闭），开启后视频交互栏和动态页统计从纯文字改为**图标+数字/文字**展示
- **视频交互栏图标化**：`VideoActions.kt` 的点赞/点踩/投币/收藏/分享/下载 chip 增加图标（图标左文字右），激活状态图标切换为 Filled 变体并用 `primary` 色突出
- **动态页统计图标化**：
  - 动态卡片 `DynamicFeed.kt` 的「转发 X 评论 Y 点赞 Z」文本 → 横排图标+数字
  - 动态详情页 `DynamicDetailScreen.kt` 的统计区 → 横排图标+数字（保持「计数>0 才显示」原语义）
- **交互逻辑不变**：点击/长按回调、数据流、状态更新逻辑完全保留，仅渲染层增加图标

### 新增文件
无（全部改动在已有文件内）

### 修改文件
| 文件 | 改动 |
|------|------|
| `core/designsystem/.../icon/AppIcons.kt` | 新增图标：`ThumbDownFilled/ThumbDownOutline`（垂直翻转 ThumbUp）、`StarFilled/StarOutline`（五角星）、`Coin`（硬币+竖线）、`Share`（向上箭头+托盘）、`Download`（向下箭头+托盘）、`Comment`（对话气泡） |
| `core/settings/.../AppPrefs.kt` | `AppearancePrefs` 新增 `useInteractionIcon: Setting<Boolean>`（key `use_interaction_icon`，默认 `false`） |
| `feature/settings/.../appearance/AppearanceSettingsScreen.kt` | 外观设置页新增 `SettingSwitch`（title「交互栏图标化」，subtitle「视频交互栏和动态页统计改为图标+数字展示」，key `interaction_icon`） |
| `feature/video/.../interaction/VideoInteractionViewModel.kt` | 注入 `AppearancePrefs`，暴露 `useInteractionIcon: Boolean` 属性（`appearancePrefs.useInteractionIcon.current`） |
| `feature/video/.../interaction/VideoActions.kt` | `ActionChip` 签名新增 `icon: ImageVector?` 参数，渲染在文字左侧（20dp，激活时 `primary` 色）；各 chip 按开关传入对应图标 |
| `feature/dynamic/.../DynamicViewModel.kt` | 注入 `AppearancePrefs`，暴露 `useInteractionIcon: Boolean` |
| `feature/dynamic/.../DynamicDetailViewModel.kt` | 同上 |
| `feature/dynamic/.../DynamicScreen.kt` | `DynamicFeed(...)` 调用新增 `useInteractionIcon = viewModel.useInteractionIcon` |
| `feature/dynamic/.../feed/DynamicFeed.kt` | `DynamicFeed`/`DynamicCard`/`DynamicCardContent` 签名新增 `useInteractionIcon`；`DynamicCardContent` 内根据开关切换图标+数字或纯文本；新增 `FeedStatIcon()` Composable |
| `feature/dynamic/.../detail/DynamicDetailScreen.kt` | 顶层读取开关，传给 `DetailContent`/`detailContentItems`/`DynamicDetailStats`；`DynamicDetailStats` 签名新增参数，图标化模式下用图标+数字；新增 `StatIconText()` Composable |
| `feature/dynamic/build.gradle.kts` | 新增 `implementation(project(":core:settings"))` 依赖 |

### 上游合并注意
- **`AppIcons.kt` 新增多个图标 val 和 private fun**，上游若也新增同名图标（`ThumbDown`/`Star`/`Coin`/`Share`/`Download`/`Comment`）会重复声明冲突——冲突时保留本仓库自定义矢量（更贴近 B 站原生）
- **`ActionChip` 签名有变更**（新增 `icon` 参数），上游若也改此函数需对比
- **`VideoInteractionViewModel` / `DynamicViewModel` / `DynamicDetailViewModel` 新增构造参数和属性**，上游合并时留意构造签名
- **`DynamicFeed` / `DynamicCardContent` / `DetailContent` / `detailContentItems` / `DynamicDetailStats` 签名有变更**（新增 `useInteractionIcon` 参数），上游若同步改动这些函数需仔细合并
- **`feature/dynamic` 新增 `core:settings` 依赖**，上游若也加此依赖会重复声明（低风险）
- 全部改动标注 `// 二改新增` 注释，冲突时优先保留本仓库改动
- **图标全部为自定义矢量**（不依赖 material-icons-extended），避免引入新依赖；如后续需要更丰富的图标集可再评估

---

## 长按选择复制（feat/text-selection-sheet，2026-12-07）

### 功能说明
- **替换原有长按直接复制**：此前简介、评论等文本长按只能整体复制全文，现长按呼出「选择复制」底栏
- **底栏交互**（参照 BiliPai 的 `TextSelectionBottomSheet`）：基于只读 `BasicTextField`，初始全选并展示系统水滴游标，用户可拖动缩小选区；底部操作栏动态联动选区
  - 有局部选区时：主按钮「复制所选 (X字)」+「复制全部」+「分享」
  - 无局部选区时：主按钮「复制全部」+「全选」+「分享」
- **两条长按路径统一到底栏**：
  - `copyTextOnLongPress`（评论/视频简介/IM 等富文本场景）：长按呼出底栏，替换原先直接复制全文
  - `SelectableText`（动态详情页/空间页/更新弹窗的自绘拖选场景）：改为呼出底栏，补齐原先缺失的「复制全部」
- **全局 controller 模式**（与项目 `LocalContentNavigator` 同模式）：顶层挂一次 `ProvideTextSelectionHost`，各业务组件通过 `LocalTextSelectionController` 呼出底栏；调用方零改动
- 兜底：若某处未挂 Host，`copyTextOnLongPress` 退回直接复制全文，功能不退化

### 新增文件
| 文件 | 说明 |
|------|------|
| `core/designsystem/.../component/TextSelectionSheet.kt` | 选择复制底栏 UI：只读 TextField 水滴游标划选 + 动态复制按钮 + 分享 |
| `core/designsystem/.../component/TextSelectionController.kt` | 全局文字选择控制器 `TextSelectionController`/`LocalTextSelectionController` + 顶层宿主 `ProvideTextSelectionHost` |

### 修改文件
| 文件 | 改动 |
|------|------|
| `core/designsystem/.../component/CopyTextOnLongPress.kt` | 长按改为呼出 `LocalTextSelectionController` 底栏，无 Host 时兜底直接复制；签名不变 |
| `core/designsystem/.../component/SelectableText.kt` | 移除自绘拖选实现，改为长按呼出底栏；签名兼容（新增可选 `onTextLayout`） |
| `core/designsystem/build.gradle.kts` | 新增依赖 `material-icons-extended`（底栏 Copy/SelectAll/Share 图标） |
| `app/.../MainActivity.kt` | `BiliTheme` 内用 `ProvideTextSelectionHost` 包裹 `AppNavHost`；新增 import |

### 上游合并注意
- 全部改动标注 `// 二改` / `// 二改新增` 注释，冲突时优先保留本仓库改动
- **`TextSelectionSheet.kt` / `TextSelectionController.kt` 是全新文件**，无冲突风险
- **`core/designsystem` 新增了 `material-icons-extended` 依赖**，上游若也引入会重复声明（低风险）；该依赖此前已在 `feature/search`、`feature/settings` 中使用
- **`CopyTextOnLongPress.kt` / `SelectableText.kt` 内部实现为二改改动，但对外签名保持兼容**：`copyTextOnLongPress(text, label)` 完全不变；`SelectableText` 新增可选尾部参数 `onTextLayout`，默认 null，不影响既有调用
- **`MainActivity.kt` 的 `AppNavHost` 被 `ProvideTextSelectionHost { }` 包裹**：上游若改动 `AppNavHost` 调用处需合并该包裹层
- 底栏基于 `ModalBottomSheet` + `BasicTextField`，`minSdk=24` 兼容；无新增外部依赖（仅 material-icons-extended）

---

## 检查更新 Token 认证（feat/update-token，2026-12-07）

### 功能说明
- **修复"有更新时点击就显示接口限流"**：未认证 GitHub API 限额 60 次/小时，有新版本时用户反复点击检查更新会打满额度，触发 403/429 限流
- **解决方案**：给请求带 GitHub Token 认证，限额提到 5000 次/小时
- **Token 来源**：CI 构建时从 `secrets.UPDATE_CHECK_TOKEN`（用户配置的只读 fine-grained PAT）读出，通过 `-PGITHUB_TOKEN` gradle property 注入到 `core/settings` 的 BuildConfig
- **兜底**：本地 debug 无 Token 时 `GITHUB_TOKEN` 为空串，`AppUpdateChecker` 自动退回未认证裸请求（与原行为一致，不报错）

### 修改文件
| 文件 | 改动 |
|------|------|
| `core/settings/build.gradle.kts` | `defaultConfig` 加 `buildConfigField("String", "GITHUB_TOKEN", ...)`（从 gradle property / 环境变量读取，空串兜底）；启用 `buildConfig` |
| `core/settings/.../update/AppUpdateChecker.kt` | `fetchLatestRelease()` 加 `Authorization: Bearer <token>` 头（token 非空时）；新增 `BuildConfig` import |
| `.github/workflows/build-fork.yml` | debug/release 构建步骤均从 `secrets.UPDATE_CHECK_TOKEN` 读 Token、通过 `-PGITHUB_TOKEN` 传给 gradle；Token 缺失时告警并跳过 |

### 上游合并注意
- **`core/settings/build.gradle.kts` 的 `buildConfigField` 是二改新增**：上游若也改该文件需合并（低冲突风险，改动在 `defaultConfig` 内）
- **`AppUpdateChecker.kt` 的 `Authorization` 头是二改新增**：上游若也改 `fetchLatestRelease()` 的请求头需对比
- **`build-fork.yml` 新增了 `UPDATE_CHECK_TOKEN` env 与 `-PGITHUB_TOKEN` 传递**：上游若也改构建步骤需合并（低风险）
- **安全说明**：用的是用户配置的只读 fine-grained PAT（secret 名 `UPDATE_CHECK_TOKEN`）。**不能用 `GITHUB_TOKEN` 这个名字**——该名被 Actions 自带 token 占用，手动配置会被覆盖失效。PAT 权限只给 `Contents: Read-only`，泄露也无风险
- **本地开发**：`gradle-local.properties` 加 `GITHUB_TOKEN=ghp_xxx` 即可用 Token 测试（该文件已被 gitignore）

### 运维配置（已采用 PAT 方案）
1. 建 GitHub fine-grained PAT，权限只需 `Contents: Read`（路径：Settings → Developer settings → Personal access tokens → Fine-grained tokens）
2. 存到仓库 secret `UPDATE_CHECK_TOKEN`（路径：Settings → Secrets and variables → Actions）
3. 工作流已改为 `UPDATE_CHECK_TOKEN: ${{ secrets.UPDATE_CHECK_TOKEN }}`
4. 这样即使 Token 泄露，也只能读公开仓库，无法写或跨仓库操作

### 测试验证（待克喵确认）
- [ ] CI 构建 APK，装到手机
- [ ] 有新版本时反复点击"检查更新" 5-10 次，应不再触发限流
- [ ] 无新版本时点击"检查更新"，显示"已是最新版本"（Token 生效不影响正常逻辑）

### 上游参考
- BiliPai 走同一个 `api.github.com` 未认证请求，**同样存在限流风险**（`GithubMirrorPolicy` 只镜像 APK 下载，不镜像 API 查询）
- 本方案是二改独有改进，上游未实现

