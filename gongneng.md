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

---

## Byakuya-Rinne/bbspace 功能移植（feat/port-advanced-features，2026-12-07）

### 移植来源
- 参考仓库：`Byakuya-Rinne/bbspace`（基于上游二创，领先上游 4 个提交）
- 参考提交：fe04ebd（首页列数+播放器锁定）、f3f3f58（动态分类+PiP基础）、92e1a26（小窗重构）、60f42b6（PiP完整+小窗捏合+长按倍速修复）
- 移植范围：**8 个功能**，涉及 **20+ 文件**，新增 **6 个文件**

---

### 1. 首页推荐网格列数设置（竖屏/横屏独立）

**功能说明**：
- 用户可分别设置竖屏 2 列、横屏 4 列（范围 1-5）
- 设置持久化到 DataStore，实时生效

**修改文件**：
- `core/settings/.../AppPrefs.kt`：`FeedPrefs` 新增 `feedGridColumnsPortrait`、`feedGridColumnsLandscape`（int，范围 1-5，默认 2/4）
- `feature/settings/.../FeedSettingsScreen.kt`：新增 `FeedGridColumnsCard` 组件（FilterChip 1-5 列选择）+ ViewModel 暴露 `feedGridColumnsPortrait/Landscape` + `updateFeedGridColumnsPortrait/Landscape()`
- `feature/home/.../HomeViewModel.kt`：新增 `feedGridColumnsPortrait/Landscape: StateFlow<Int>`
- `feature/home/.../HomeScreen.kt`：按横竖屏读取列数传给四个子页面
- `feature/home/.../ListenHomePage.kt`、`HomeVideoPage.kt`、`HomeLivePage.kt`、`HomeArticlePage.kt`：接收 `columns: Int` 参数传给 `AdaptiveMediaGrid`

---

### 2. 双击侧边跳转（开关+秒数扩展）

**功能说明**：
- 双击屏幕左右两侧跳转秒数范围从 1-20 秒扩展至 1-600 秒
- 新增独立开关控制侧边跳转，关闭后双击侧边走播放/暂停

**修改文件**：
- `core/settings/.../AppPrefs.kt`：`PlaybackPrefs.doubleTapSeekSec` 范围改 `1..600`；新增 `doubleTapSideSeekEnabled: Boolean`（默认 true）
- `feature/video/.../VideoGestureController.kt`：新增 `sideSeekEnabled: Boolean` 参数，双击分支按开关判断
- `feature/video/.../VideoPlaybackSheet.kt`：秒数滑块 `valueRange = 1f..600f`；新增「双击侧边跳转」`SettingSwitchCard`
- `feature/video/.../VideoViewModel.kt`：新增 `doubleTapSideSeekEnabled: StateFlow<Boolean>`
- `feature/video/.../VideoPlayerPane.kt`：收集 `doubleTapSideSeekEnabled` 传给 `videoGestures`

---

### 3. 播放器锁定功能

**功能说明**：
- 全屏时可锁定手势（单击/双击/长按/拖动全部禁用）
- 锁定按钮左右各一个（CenterStart/CenterEnd），单击切换锁定状态
- 锁定后控制栏隐藏，单击改为呼出解锁按钮，2 秒自动隐藏
- 退出全屏自动解锁

**修改文件**：
- `feature/video/.../VideoGestureController.kt`：新增 `locked: Boolean` 参数，长按/拖动/双击全部拦截
- `feature/video/.../VideoPlayerPane.kt`：新增 `locked/showLocks` 状态（rememberSaveable）；退出全屏 `LaunchedEffect` 自动解锁；锁定按钮 2 秒 `LaunchedEffect` 自动隐藏；`VideoPlayerOverlay` 控件栏 `if (showCtrl && !locked)`；新增 `PlayerLockButton` 组件（`Icons.Filled.Lock`）

---

### 4. 长按倍速 bug 修复（实时倍速恢复）

**功能说明**：
- 修复连续快速长按时"松手倍速卡住"问题
- 改为直接读 `playbackController.player.value?.playbackParameters?.speed` 作为恢复基准
- `setSpeed()` 手动选倍速时重置 `gestureSpeedActive`，选中后松手不再恢复旧值

**修改文件**：
- `feature/video/.../VideoViewModel.kt`：新增 `gestureSpeedActive/speedBeforeGesture` 状态；`setSpeed()` 重置 `gestureSpeedActive`；新增 `startGestureSpeed(speed: Float)`、`stopGestureSpeed()`
- `feature/video/.../VideoPlayerPane.kt`：`onStartSpeedUp` 改用 `viewModel.startGestureSpeed()`；移除局部 `speedBeforeGesture` 变量

---

### 5. 动态页分类页签（全部/视频/专栏）

**功能说明**：
- 动态页顶部新增「全部/视频/专栏」页签，横向 Pager 滑动切换
- 视频页签只显示 `DynamicBody.Archive`，专栏页签只显示 `DynamicBody.Article`
- 筛选页签连续 6 次自动加载无新增时停止，提供手动续载按钮
- 最常访问用户栏为上游原有功能，未二改（上游已实现，不再加开关）

**修改文件**：
- `feature/dynamic/.../DynamicScreen.kt`：重构为 `HorizontalPager` 三页签；按 `DynamicBody` 类型筛选各页签；`MAX_STALE_AUTO_LOADS = 6` 保护；新增 `DynamicTabPage` 组件；用户栏仅在「全部」页签显示
- `feature/dynamic/.../DynamicFeed.kt`：新增 `manualLoadMore: Boolean`、`onManualLoadMore: () -> Unit` 参数；末尾新增手动续载按钮

---

### 6. 原生画中画（PiP）完整移植

**功能说明**：
- 开启「原生画中画」开关后，离开应用（回桌面、切其他应用）时自动进入系统画中画
- Android 12+ PiP 菜单显示快退/快进/暂停播放自定义按钮
- 适配当前项目 `PlayerEngine` 单例（无 `StreamPlaybackSession`）

**新增文件**：
- `app/.../playback/PipPlayback.kt`：PiP 状态管理 + 按宽高构建比例参数 + Android 12+ 自定义按钮
- `app/.../playback/PipActionReceiver.kt`：接收 PiP 菜单按钮回调（快退/快进/暂停播放），适配 `PlayerEngine` 单例
- `app/src/main/res/drawable/ic_pip_pause.xml`、`ic_pip_play.xml`、`ic_pip_rewind.xml`、`ic_pip_fast_forward.xml`：PiP 菜单图标

**修改文件**：
- `app/.../MainActivity.kt`：注入 `playbackHostViewModel`；`onUserLeaveHint()` 自动进入 PiP（开关开启+播放中）；`onPictureInPictureModeChanged()` 同步状态给 `PipPlayback`
- `app/.../playback/PlaybackHostViewModel.kt`：新增 `pipEnabled: StateFlow<Boolean>`；新增 `shouldEnterPip()` 方法（开关+宿主可见+播放中三重判断）
- `app/.../playback/PlaybackHost.kt`：PiP 激活时整窗口只渲染播放器；无目标时 `moveTaskToBack`
- `app/AndroidManifest.xml`：`MainActivity` 加 `supportsPictureInPicture="true"`；新增 `PipActionReceiver` 声明
- `core/settings/.../AppPrefs.kt`：`PlaybackPrefs` 新增 `pipEnabled: Boolean`（默认 false）
- `feature/video/.../VideoPlaybackSheet.kt`：播放设置新增「原生画中画」`Triple`

---

### 7. 新版小窗（点按呼出控件+捏合缩放+记忆尺寸）可切换

**功能说明**：
- 新版小窗：点按呼出控件（关闭右上/播放中/全屏下中），双击暂停/播放，3 秒自动隐藏
- 双指捏合缩放（120dp-屏幕宽），比例跟随视频实际画面，进程级记忆尺寸位置
- 默认关闭走原版，设置「新版小窗」开关切换

**新增文件**：
- `app/.../playback/InAppMiniPlayerV2.kt`：点按呼出控件+双击暂停/播放（`CompactIconButtonV2` 组件）
- `app/.../playback/DraggableMiniPlayerHostV2.kt`：捏合缩放+比例跟随+记忆尺寸（`MiniPlayerGeometryMemoryV2` 单例）

**修改文件**：
- `app/.../playback/PlaybackHost.kt`：按 `newMiniPlayerEnabled` 开关切换原版/新版；新版从 `Player.videoSize` 取画面比例传给 V2 宿主
- `app/.../playback/PlaybackHostViewModel.kt`：新增 `newMiniPlayerEnabled: StateFlow<Boolean>`
- `core/settings/.../AppPrefs.kt`：`PlaybackPrefs` 新增 `newMiniPlayer: Boolean`（默认 false）
- `feature/video/.../VideoPlaybackSheet.kt`：播放设置新增「新版小窗」`Triple`

---

### 上游合并注意

1. **`core/settings/AppPrefs.kt` 多处新增字段**：`FeedPrefs.feedGridColumnsPortrait/Landscape/dynamicUpList`、`PlaybackPrefs.doubleTapSideSeekEnabled/doubleTapSeekSec（范围改 1-600）/pipEnabled/newMiniPlayer`，上游若也改这些类需对比合并
2. **`feature/video/.../VideoGestureController.kt` 新增 4 个参数**：`sideSeekEnabled/locked`（`videoGestures` 签名变更），上游若也改该函数需合并
3. **`feature/video/.../VideoPlayerPane.kt` 新增锁定状态+PiP 开关+新版小窗**：`VideoPlayerOverlay` 签名变更（`locked/showLockButtons/onLockButtonClick/onToggleLocks`），`DraggableMiniPlayerHost` 按开关分支渲染，上游若重构此处需仔细对比
4. **`feature/dynamic/.../DynamicScreen.kt` 大幅重构**：从单列表改为 `HorizontalPager` 三页签，上游若也重构该页需对比合并
5. **`app/.../MainActivity.kt` 新增 PiP 回调**：`onUserLeaveHint()`、`onPictureInPictureModeChanged()`、`@Inject playbackHostViewModel`，上游若也加 PiP 需对比
6. **新增 6 个文件**（PiP 3 个 + 新版小窗 2 个 + 图标 4 个 XML）：完全新增无冲突
7. **`feature/settings/.../FeedSettingsScreen.kt` 多处新增 UI**：列数卡片，上游若也改该页需对比

---

### 上游参考
- 参考 `Byakuya-Rinne/bbspace` 的 `fe04ebd`（首页列数+播放器锁定）、`f3f3f58`（动态分类+PiP基础）、`92e1a26`（小窗重构）、`60f42b6`（PiP完整+小窗捏合+长按倍速修复）
- 上游 `naaammme/bbspace` 未实现 PiP、动态分类、首页列数设置、播放器锁定、新版小窗（2026-12-07 核对）
- 上游有 `doubleTapSeekSec` 但范围 1-20 秒，本仓库扩展至 1-600 秒并新增独立开关

---

## 首页 Tab 自定义 + 热门 tab（feat/home-tab-custom，2026-12-08）

### 新增文件

| 文件 | 位置 | 说明 |
|------|------|------|
| `PopularVideo.kt` | `core/model/.../core/model/video/` | 热门视频数据类（aid/bvid/cid/title/cover/duration/owner/stat 等） |
| `PopularRepository.kt` | `core/video/.../core/video/` | 热门仓库，调用 `GET x/web-interface/popular?pn=&ps=`（无需 WBI 签名，走 `BiliRestClient.getPlain`），解析 `data.list[]` |
| `HomeTab.kt` | `feature/home/.../feature/home/` | tab 类型枚举：LISTEN/RECOMMEND（固定）/POPULAR/LIVE/ARTICLE |
| `HomePopularUiState.kt` | `feature/home/.../feature/home/popular/` | 热门页状态：items/isRefreshing/isLoadingMore/hasMore/errorMessage |
| `HomePopularViewModel.kt` | `feature/home/.../feature/home/popular/` | 热门页 VM，调 `PopularRepository.fetchPopularPage()`，懒加载 `ensureLoaded()` |
| `HomePopularPage.kt` | `feature/home/.../feature/home/popular/` | 热门 tab 页面，`AdaptiveMediaGrid` 展示；点击 `openVideo(VideoTarget.Ugc)` |
| `HomeTabSettingsViewModel.kt` | `feature/settings/.../feature/settings/homeTab/` | 管理 5 个 tab 显隐开关 + 顺序（`moveUp/moveDown`、`tabOrder` StateFlow、持久化 `homeTabOrder`） |
| `HomeTabSettingsScreen.kt` | `feature/settings/.../feature/settings/homeTab/` | 独立设置页，每行含显隐开关 + 上移/下移按钮；推荐开关锁定为开但可移动排序 |

### 改动文件

| 文件 | 位置 | 改动内容 |
|------|------|----------|
| `AppPrefs.kt` | `core/settings/` | `FeedPrefs` 新增 5 个 boolean 设置：`homeTabListen/Recommend/Popular/Live/Article`，默认全 `true`；推荐开关仅用于状态存储，UI 锁定。另加 `homeTabOrder`（String，逗号分隔 tab 名，默认 `"LISTEN,RECOMMEND,POPULAR,LIVE,ARTICLE"`）控制顺序 |
| `HomeScreen.kt` | `feature/home/` | tab 列表改为动态（从 `homeTabs` Flow 取），`rememberPagerState` 用 `key(homeTabs)` 包裹防止索引越界；抽出 `HomePagerContent` 子组件隔离 pager；`FilledTabRow` 标签由 `HomeTab.label` 映射 |
| `HomeViewModel.kt` | `feature/home/` | 新增 `homeTabs: StateFlow<List<HomeTab>>`，用 `combine` 4 个 Flow 动态生成 tab 列表，推荐固定 |
| `build.gradle.kts` | `feature/home/` | 新增 `implementation(project(":core:video"))`，热门页依赖 `PopularRepository` |
| `AppearanceSettingsScreen.kt` | `feature/settings/.../appearance/` | 顶部新增"首页 Tab"入口卡片（`SettingActionCard`），点击跳转 `HOME_TAB_ROUTE` |
| `SettingsNavigation.kt` | `feature/settings/.../navigation/` | 新增 `HOME_TAB_ROUTE = "settings/home_tab"` 常量；注册 `composable(HOME_TAB_ROUTE)`；`APPEARANCE_ROUTE` 加 `onNavigateToHomeTab` 回调 |
| `AppPrefs.kt`（SettingStore） | `core/settings/` | `SettingStore` 新增 `internal fun string(key, default): Setting<String>` 创建方法（`createSetting` 默认恒等 normalize），供 `homeTabOrder` 使用 |

### tab 顺序与固定规则

```
默认顺序：FM (LISTEN) → 推荐 (RECOMMEND) → 热门 (POPULAR) → 直播 (LIVE) → 专栏 (ARTICLE)
```

- **顺序可调**：「外观设计 → 首页 Tab」页每个 tab 行右侧有上移/下移箭头，点击交换相邻项，顺序持久化到 `FeedPrefs.homeTabOrder`（逗号分隔的 tab name 字符串）
- 推荐固定显示（开关锁定为开、不可隐藏），但**位置可移动**
- 其余 4 个 tab 可单独开关显隐 + 调整顺序
- `HomeViewModel.homeTabs` 按 `homeTabOrder` 排列，过滤掉被隐藏的 tab，再补入 orderStr 缺失的新增 tab
- tab 列表变化时 `key(homeTabs)` 重建 pager，`initialPage` 重定位到推荐

### 热门接口

- 端点：`GET https://api.bilibili.com/x/web-interface/popular?pn={page}&ps=30`
- 无需 WBI 签名，走 `BiliRestClient.getPlain`（与 hotword 接口同风格）
- 响应解析：`data.list[]` → `PopularVideo`（aid/bvid/cid/title/pic/duration/pubdate/owner.{mid,name,face}/stat.{view,danmaku}/tid/tname）
- 参考：BiliPai `VideoCatalogRepository.getPopularVideos`

### 上游合并注意

1. `core/settings/AppPrefs.kt` 的 `FeedPrefs` 又新增 6 个成员（5 个 `home_tab_show_*` boolean + `homeTabOrder` string），`SettingStore` 新增 `string()` 方法；若上游也改 `FeedPrefs`/`SettingStore` 需对比合并
2. `feature/home/HomeScreen.kt` 结构重构（抽出 `HomePagerContent`），上游若也改首页结构需仔细对比
3. `feature/home/HomeViewModel.kt` `homeTabs` 为 5-flow `combine`（含 `homeTabOrder`），上游若也改该 VM 需合并
4. `feature/settings/.../navigation/SettingsNavigation.kt` 新增路由和 import，上游若也加设置页需合并
5. `feature/home/build.gradle.kts` 新增 `core:video` 依赖，上游若也改该依赖需合并
6. `feature/settings/.../homeTab/HomeTabSettingsScreen.kt` 用到 `KeyboardArrowUp/Down`（`material-icons-core` 基础集合，已 `api` 引入），无需额外依赖

---

## 弹幕发送（feat/danmaku-send，2026-12-09）

### 新增文件

| 文件 | 位置 | 说明 |
|------|------|------|
| `DanmakuSendRepository.kt` | `core/video/.../core/video/` | 视频弹幕发送仓库，走 web 端点（Cookie + csrf 鉴权，非 appkey 签名）。`send()` 普通/彩色弹幕、`sendAttentionCommand()` 内嵌关注按钮弹幕、`canSend()` 判断登录态。companion 暴露 `DEFAULT_COLOR/MODE_ROLLING/MODE_TOP/MODE_BOTTOM/DEFAULT_FONT_SIZE/MAX_LENGTH` 常量。**二改补充：加 Logger 日志**——请求参数（aid/cid/进度/颜色/模式/字号）、成功 dmid、失败原因、登录态缺失细节（cookie/csrf 有无），TAG=`DanmakuSend` |
| `DanmakuSendPanel.kt` | `feature/video/.../feature/video/player/` | 弹幕发送底部面板（ModalBottomSheet）：输入栏（TextFormat 样式按钮 + 输入框 + 清空 + 发送）+ 样式区（字体大小/弹幕位置/弹幕颜色/更多发送选项→内嵌关注按钮）。颜色色块单行横向滚动不裁切 |

### 改动文件

| 文件 | 位置 | 改动内容 |
|------|------|----------|
| `BiliRestClient.kt` | `infra/network-http/` | 新增 `postForm(url, params, headers, profile)`：web 端点表单 POST（不做 appkey 签名），调用方自行传 Cookie/Referer/Origin，返回 JSONObject 由调用方校验 code |
| `DanmakuSendRepository.kt` 注入 | `core/video/` | `@Inject` 注入 `BiliRestClient` + `AuthStore`；`resolveAuth()` 从 `AuthStore.getSavedCredential().cookies` 取 bili_jct 做 csrf、拼 Cookie header |
| `VideoViewModel.kt` | `feature/video/` | 注入 `DanmakuSendRepository`；新增 `danmakuSendVisible`/`isSendingDanmaku`/`toast` StateFlow 与 `showDanmakuSendPanel()`/`hideDanmakuSendPanel()`/`sendDanmaku()`/`showToast()`/`clearToast()`/`isLoggedIn()`。发送取 `videoState.value.ids`(aid/cid) + `player.value.currentPosition`(progress)。已移除误加的 authStore 注入（feature:video 无法直接依赖 core:auth） |
| `VideoPlayerPane.kt` | `feature/video/` | 顶栏「弹幕」开关**左侧**新增发送按钮（`Icons.Outlined.TextFormat`）；底部播放器层级外挂 `DanmakuSendPanel`（横竖屏全宽、不遮挡现有 UI）；`LaunchedEffect(message)` 弹 toast 并延时 clearToast |
| `DanmakuSendPanel.kt` | `feature/video/.../player/` | 面板内容 Column 加 `.windowInsetsPadding(WindowInsets.displayCutout)`：横屏时避开挖孔屏左右切口，防止「字体大小」等文字被圆孔遮挡（竖屏 displayCutout 左右 insets 为 0 不受影响） |
| `DanmakuSendIcon.kt`（新增） | `feature/video/.../player/` | **二改新增：弹幕发送按钮图标**，照搬 BiliPai `PiliPlusDanmakuSendIcon`——圆角方框 + 两条天线 + 中间「弹」字 + 右下角发送箭头，纯 Canvas 绘制**不依赖自定义字体**（BiliPai 原版依赖 piliplus_custom_icons 字体，但那只用于设置齿轮图标）。参数 `size`（默认 24dp）+ `tint`（默认白色） |
| `VideoPlayerPane.kt`（顶栏按钮） | `feature/video/` | 发送按钮图标从 `Icons.Outlined.TextFormat` 换成自定义 `DanmakuSendIcon`（与 BiliPai 一致），并移除无用的 TextFormat import |
| `DanmakuOverlayState.kt` | `infra/player/.../danmaku/` | **二改补充：新增 `appendSentDanmaku(text, color, mode, fontSize)`**——把"自己发送的弹幕"本地即时上屏，文本套 `『 』` 书名号作为是自己发的视觉标记（参照 BiliPai addLocalDanmaku）；显示时间 = 当前播放位置 + 100ms、priority=2、weight=Int.MAX_VALUE 避免被本地规则过滤。新增常量 `SENT_DANMAKU_LEAD_MS/PRIORITY/ID` |
| `VideoPlayerPane.kt`（事件收集） | `feature/video/` | 在 `VideoDanmakuLayer` 下方新增 `LaunchedEffect(viewModel)` 收集 `viewModel.danmakuSentEvent`，收到后调 `danmakuOverlayState.appendSentDanmaku()` 即时上屏（不依赖服务端刷新弹幕列表） |
| `build.gradle.kts` | `feature/video/` | 新增 `implementation(libs.androidx.compose.material.icons.extended)`（TextFormat/Check 图标；feature/search、feature/settings 已有先例） |

### 发送端点

- 普通弹幕：`POST https://api.bilibili.com/x/v2/dm/post`
  - 表单字段：`oid`(cid)、`aid`、`type=1`、`msg`、`progress`(ms)、`color`(十进制 RGB)、`fontsize`(18/25)、`mode`(1滚动/5置顶/4置底)、`pool=0`、`plat=1`、`csrf`(=bili_jct)
  - Header：`Cookie`(SESSDATA+bili_jct)、`Referer`/`Origin`=https://www.bilibili.com
  - 响应：`data.dmid` / `data.dmid_str`
- 内嵌关注按钮：`POST https://api.bilibili.com/x/v2/dm/command/post`
  - 表单字段：`type=5`、`aid`、`cid`、`progress`、`plat=1`、`data={"duration":6000,"posX":240,"posY":160}`、`csrf`

### 视觉参考

- 参考 BiliPai `DanmakuSendDialog.kt` + `DanmakuColorOptions.kt` + `DanmakuComposerPolicy.kt`
- 颜色预设（12 色）：白 0xFFFFFF / 红 0xFE0302 / 橙 0xFF7204 / 金 0xFFAA02 / 黄 0xFFD302 / 黄绿 0xA0EE00 / 绿 0x00CD00 / 青 0x019899 / 蓝 0x4266BE / 天蓝 0x89D5FF / 紫 0xCC0273 / 黑 0x222222

### 待验证（克喵实测）

1. **登录态 cookie 是否含 bili_jct**：`AuthRepository.parseCredential` 全量存了登录响应 cookie，但未确认一定含 bili_jct。若缺失，`canSend()` 返回 false、发送抛 "当前登录态不支持发送弹幕"，需重新登录（web 登录）才能用
2. **command 弹幕（内嵌关注按钮）是 UP 主/特定权益功能**：普通账号发送可能返回错误，属预期
3. 横竖屏均正常：面板在播放器 Box 层级外，全宽 ModalBottomSheet + imePadding/navigationBarsPadding，不遮挡不裁切现有 UI

### 上游合并注意

1. `BiliRestClient.kt` 新增 `postForm()` 方法，若上游改动该文件需对比合并
2. `VideoViewModel.kt` 构造函数新增 `DanmakuSendRepository` 注入 + 多个 StateFlow，上游若也改该 VM 需仔细对比
3. `VideoPlayerPane.kt` 顶栏 Row 新增发送按钮 + 底部挂面板，上游若重构顶栏需合并
4. `feature/video/build.gradle.kts` 新增 `icons-extended` 依赖，上游若也改需合并
5. **弹幕拉取走 gRPC、发送走 HTTP web 端点**（两套协议/鉴权），勿混用

---

## 播放器控制栏图标化（feat/player-ctrl-icons，2026-12-09）

参考 BiliPai 横屏控制栏截图，把本项目播放器底部控制栏从「纯文字均分按钮」改成「图标 + 紧凑胶囊」，解决画质/倍速占比过大的问题。

### 新增文件

| 文件 | 位置 | 说明 |
|------|------|------|
| `PlayerCtrlIcons.kt` | `feature/video/.../player/` | 播放器控制栏圆形图标集合，全部纯 Canvas 绘制（不依赖图标字体/资源）。`CircleIconButton`（半透明白底 alpha 0.16 圆形容器）、`PlayIcon`（右向三角）、`PauseIcon`（双竖条）、`FullscreenIcon`（四角朝外）、`ExitFullscreenIcon`（四角朝内）、`DanmakuToggleIcon`（A 字，关态加斜杠） |

### 改动文件

| 文件 | 位置 | 改动内容 |
|------|------|----------|
| `VideoPlayerPane.kt` | `feature/video/` | **顶栏弹幕开关**：「弹幕/弹幕关」文字按钮 → `DanmakuToggleIcon` 圆形图标（开态白色、关态半透明 + 斜杠）。**底部控制栏**：① 播放/暂停文字按钮 → `CircleIconButton` + Play/Pause 图标；② 全屏/还原文字按钮 → `CircleIconButton` + Fullscreen/ExitFullscreen 图标；③ 画质/倍速/音频 `CtrlBtn`（`weight(1f)` 均分占满）→ `CtrlPill` 紧凑胶囊（自适应内容宽、去 weight）；④ 时间「00:04 / 00:41」横排 → 竖排两行（当前位置白 + 总时长半透明），中间用 `Spacer(weight(1f))` 把图标按钮组推到右侧（对齐 BiliPai 布局） |

### PlayerCtrlBar 参数变更

```kotlin
// 旧（文本驱动）
playText: String, timeText: String, fullText: String
// 新（状态驱动，播放/全屏由 UI 根据 isPlaying/isFull 决定画哪个图标）
isPlaying: Boolean, positionText: String, durationText: String, isFull: Boolean
```

调用处：`positionText = formatDuration(barMs)`、`durationText = formatDuration(durationMs)`、`isPlaying = state.isPlaying`、`isFull = isFull`。

### 清理

- 删除 `CtrlBtn`（被 `CtrlPill` 取代）
- 删除 `formatPlaybackTime(posMs, durMs)`（时间改竖排后无人调用，改用 `formatDuration` 分别格式化）

### 上游合并注意

1. `PlayerCtrlBar` 签名变更（playText/timeText/fullText → isPlaying/positionText/durationText/isFull），上游若也改播放器控制栏需仔细对比
2. `VideoPlayerPane.kt` 底部 Row 结构重构（图标 + 竖排时间 + Spacer + 胶囊），上游若也改需合并
3. `PlayerCtrlIcons.kt` 是本仓库独有，同步上游时属新增文件、无冲突

### 待实测（克喵）

- 横屏控制栏：播放/暂停、全屏/半屏图标是否清晰可点，画质/倍速胶囊是否紧凑不再占满
- 顶栏弹幕开关图标：开/关态区分是否明显（关态半透明 + 斜杠）

### 修复（首轮实测反馈，2026-12-09）

克喵实测截图反馈：**弹幕开关图标没了、播放/全屏图标太小且错位到左上角**。

根因（`PlayerCtrlIcons.kt`）：所有图标用**固定像素坐标**绘制（如 `moveTo(3f, 2f)`），而 Canvas 实际是 16dp 小区域——图标只占左上一小块，再被 `contentAlignment=Center` 居中，视觉上又小又偏；弹幕 A 字图标在顶栏 24dp IconButton 里更显小、被顶部渐变背景吃掉看不清。

修复：
1. **全部图标改相对坐标**——`Canvas` 内先取 `val w = size.width; val h = size.height`，所有点用 `w/h` 百分比表示，图标自动撑满给定区域、不再偏移
2. **`CircleIconButton` 嵌套居中 Box**——`content` 包在 `size * 0.55f` 的居中 Box 里，图标明确居中在按钮中央（按钮默认 36→40dp）
3. **`DanmakuToggleIcon` 加大**——Canvas 默认 18→22dp，顶栏调用处显式传 `Modifier.size(24.dp)`，与发送按钮一致

### 二次修复（对齐 BiliPai 图标风格，2026-12-09）

克喵反馈图标大小已 OK，但希望弹幕开关和全屏/缩放按钮**与 BiliPai 完全一致**。

读了 BiliPai 源码确认它用的图标：
- 播放/暂停：`Icons.Filled.PlayArrow` / `Icons.Filled.Pause`（`PortraitPlayerChrome.kt:191`）
- 全屏/退出全屏：`Icons.Outlined.Fullscreen` / `Icons.Outlined.FullscreenExit`（`BottomControlBar.kt:12-13`）
- 弹幕开关：PiliPlus 自定义图标字体 `dm_on (\uE803)` / `dm_off (\uE802)`，22dp（`NativeDanmakuToggleButton.kt`）

`PlayerCtrlIcons.kt` 重做：
- **播放/暂停/全屏/退出全屏** 全部从手绘 Canvas 改为 **Material Icons**（本项目 `feature/video` 已依赖 `icons-extended`，与 BiliPai 同款图标、同规格），删掉四角/三角/双竖条手绘逻辑
- **弹幕开关**：BiliPai 的 dm_on/dm_off 是自定义图标字体（需 `.ttf` 资源，本仓库不引入），改为 **Canvas 复刻 PiliPlus 弹幕气泡字形**——圆角矩形气泡 + 右下角小指针 + 内部两条短竖线代表弹幕文字，关闭态加贯穿斜杠；尺寸对齐 24dp
- `CircleIconButton` 去掉多余的嵌套居中 Box（图标自带正确尺寸，Material Icon 居中由容器 `contentAlignment` 处理）

## 播放器内悬浮操作栏（feat/player-action-bar，2026-12-09）

参照 BiliPai，**全屏时**在顶栏下方右侧加一排**横排**圆形图标 + 数字角标：评论 / 点赞 / 投币 / 收藏 / 分享。逻辑复用已有 `VideoInteractionViewModel` / `VideoReactionRepository`。

克喵关键反馈（两轮）：
1. 初版做成竖排在右侧居中、半屏也显示 → 克喵要求**半屏不显示、全屏改横排**（参照截图：全屏顶栏下方一排）
2. 据此重做：显示条件加 `isFull`，布局改 `Row` 横排，位置对齐 `TopEnd` + 顶栏下方

### 新增文件

| 文件 | 模块 | 说明 |
|------|------|------|
| `PlayerActionBar.kt` | `feature/video/.../player/` | 全屏悬浮操作栏（横排 `Row`）+ 单项 `PlayerActionItem`（圆形半透明底 + 居中图标 + 下方数字角标）+ 投币对话框 `PlayerCoinDialog`。图标全走 `AppIcons`（ThumbUp/Star/Coin/Share/Comment），按图标约定不手绘 |
| `PlayerSidePanels.kt` | `feature/video/.../player/` | `PlayerCommentSidebar`（横屏评论右侧抽屉，内嵌 `CommentPanel`）+ `PlayerFavoriteSidebar`（横屏收藏右侧浮层，复用 favoriteEditor）。含遮罩点击关闭 + BackHandler |

### 改动文件

| 文件 | 模块 | 说明 |
|------|------|------|
| `VideoPlayerPane.kt` | `feature/video/.../player/` | 签名加 `interactionViewModel`/`onOpenComments`/`onOpenFavoritePanel`；主 Box 内挂横排操作栏（`isFull && showCtrl` 才显示、对齐 `TopEnd` + statusBarsPadding + top 44dp）；局部变量 `playerSrc` 规避委托属性智能转换 |
| `VideoScreen.kt` | `feature/video/` | 新增 `playerCommentsOn`/`playerFavoriteOn` 状态；全屏 `SideEffect` bindDetail（半屏交给详情页）；派生 `playerCommentSubject`；全屏收集 `messages` toast（`fullOn` 作 key）；给 Pane 传新参；渲染评论/收藏侧边面板（仅 fullOn） |

### 交互逻辑（复用，未改后端）

- 点赞 `toggleLike`；投币 `addCoins`（对话框选 1/2 枚）；收藏 `openFavorites`→全屏右侧浮层；分享暂占位
- 数据源 `VideoDetail.stat`（reply/like/coin/fav/share 均 String）+ `isLiked`/`hasCoin`/`isFavorite`
- 可见性：点赞/投币需 UGC 且 reactionTarget 非空；收藏需 actionId 非空且非 PUGV

### 上游合并注意

1. `VideoPlayerPane.kt` 签名加 3 参数 + 主 Box 内新增横排操作栏块
2. `VideoScreen.kt` 新增 bindDetail/toast/评论 subject/面板状态与渲染
3. `PlayerActionBar`/`PlayerSidePanels` 为二改独有新文件

### 修复 + 竖屏全屏布局重做（2026-12-09 第三轮）

克喵实测反馈三个问题：① 收藏/分享点击无反应 ② 竖屏全屏评论从右侧出来（应从底部）③ 竖屏全屏布局需对齐 BiliPai。

**1. 收藏/分享无反应修复**
- 根因：全屏收藏 `onOpenFavoritePanel()` 只设了 `playerFavoriteOn=true`，**没调 `interactionViewModel.openFavorites()` 加载收藏夹数据**，导致 `favoriteEditor` 为 null、`PlayerFavoriteSidebar` 直接 return
- 修复：`onFavoriteClick` 先 `openFavorites(playerBiz, reactionTarget)` 加载数据，再 `onOpenFavoritePanel()`
- 分享：原来是空实现，加 `Toast "分享功能开发中"`

**2. 竖屏评论/收藏改底部弹出**
- `VideoScreen` 用 `BoxWithConstraints` 派生 `isPortraitScreen = maxWidth < maxHeight`（实际屏幕方向）
- 评论：横屏 `PlayerCommentSidebar`（右侧抽屉）／竖屏 `ModalBottomSheet` 包 `CommentPanel`
- 收藏：横屏 `PlayerFavoriteSidebar`（右侧浮层）／竖屏复用现有 `VideoFavoriteSheet`（底部弹窗，即 image#1 样式）

**3. 竖屏全屏布局对齐 BiliPai（image#3）**
- `VideoPlayerPane`/`VideoPlayerOverlay` 签名加 `isPortraitScreen`
- **顶栏**：竖屏全屏只显示返回+首页按钮（不显示标题）；横屏全屏显示标题；半屏显示首页按钮（三态合并到一段 if/else）
- **操作栏**：`PlayerActionBar` 加 `vertical` 参数——竖屏右侧竖排（`Column` + `CenterEnd`）、横屏顶栏下方横排（`Row` + `TopEnd`）；共用 `ActionBarItems` 生成按钮
- **隐藏截图/UI锁定**：`showLockButtons && !isPortraitScreen` 才显示

| 改动文件 | 说明 |
|------|------|
| `PlayerActionBar.kt` | 加 `vertical` 参数，竖排 `Column`/横排 `Row` 切换，抽出 `ActionBarItems` 复用 |
| `VideoPlayerPane.kt` | 签名/`VideoPlayerOverlay` 加 `isPortraitScreen`；顶栏三态；操作栏按方向切布局；锁定截图按钮竖屏隐藏 |
| `VideoScreen.kt` | 派生 `isPortraitScreen`；评论/收藏按方向选底部弹窗或右侧抽屉；给 Pane 传 `isPortraitScreen && fullOn` |

### 待实测（克喵第四轮）

- 竖屏全屏：顶栏是否只剩返回+首页、操作栏是否右侧竖排、截图/锁定是否隐藏
- 竖屏全屏点评论：是否从底部弹出（不再从右侧）
- 竖屏全屏点收藏：是否底部弹出收藏夹（image#1 样式）
- 横屏全屏点收藏/分享：是否正常（收藏出右侧浮层、分享出提示）
- 半屏：操作栏是否完全不显示

## 竖屏全屏弹幕按钮移到底部（feat/player-action-bar，2026-12-09 第五轮）

克喵要求：竖屏全屏时把弹幕发送 + 弹幕开关从顶栏移到**底部控制栏**（参照 BiliPai `PortraitBottomInputBar`——弹幕开关/发送在底部右侧集中排列）。

### 改动文件

| 文件 | 说明 |
|------|------|
| `VideoPlayerPane.kt` | ① `VideoPlayerOverlay` 签名加 `danmakuOn`/`onDanmakuToggle`/`onDanmakuSendClick`；② `PlayerCtrlBarHost`/`PlayerCtrlBar` 加 `showDanmakuControls`/`danmakuOn`/弹幕回调；③ 底部控制栏图标行 `showDanmakuControls`（= `isFull && isPortraitScreen`）时在时间右侧渲染弹幕开关 + 发送圆形图标；④ 顶栏 `!(isFull && isPortraitScreen)` 才显示弹幕发送/开关（竖屏全屏隐藏，横屏全屏/半屏保留） |

### 参数传递链

`VideoPlayerPane`（`danmakuOn` 来自 `danmakuConfig.enabled`）→ `VideoPlayerOverlay`（加 3 参数）→ `PlayerCtrlBarHost`（加 4 参数，`showDanmakuControls = isFull && isPortraitScreen`）→ `PlayerCtrlBar`（底部图标行条件渲染）

### 逻辑说明

- **竖屏全屏**：弹幕发送/开关移到底部控制栏（时间右侧、音频/画质/倍速左侧），顶栏不再显示
- **横屏全屏/半屏**：弹幕发送/开关仍在顶栏（原位置不变）
- 弹幕开关点击 `viewModel.toggleDanmaku()`，发送按钮点击 `viewModel.showDanmakuSendPanel()`，与顶栏原逻辑一致

### 六轮修正：弹幕按钮位置改为偏好开关（2026-12-09）

克喵反馈：竖屏全屏无条件把弹幕按钮移到底部后，**倍速和全屏按钮被挤出屏幕**（窄屏宽度不够，底部栏塞不下）。要求改为：
- **默认放顶栏**（原布局，不动）
- 设置的**音视频**里加开关，开启后才移到底部
- 参考 BiliPai 可滑动切换控制层保留全部按钮（本项目简化为偏好开关取舍）

### 新增偏好开关

| 文件 | 说明 |
|------|------|
| `AppPrefs.kt`（`PlaybackPrefs`） | 加 `danmakuButtonsAtBottom`（`store.boolean("danmaku_buttons_at_bottom", false)`，默认 false=顶栏） |
| `VideoViewModel.kt` | 加 `danmakuButtonsAtBottom: StateFlow<Boolean>`（`playbackPrefs.danmakuButtonsAtBottom.stateIn`） |
| `VideoPlayerPane.kt` | ① 收集 `danmakuButtonsAtBottom`；② 传给 `VideoPlayerOverlay`；③ 顶栏显示条件改 `!(isFull && isPortraitScreen && danmakuButtonsAtBottom)`（仅竖屏全屏+开关开启才隐藏顶栏按钮）；④ `VideoPlayerOverlay` 签名加 `danmakuButtonsAtBottom`；⑤ 底部栏 `showDanmakuControls = isFull && isPortraitScreen && danmakuButtonsAtBottom` |
| `AudioVideoSettingsScreen.kt` | 手势区块后加 `SettingSwitch`「竖屏全屏弹幕按钮放底部」，绑定 `prefs.danmakuButtonsAtBottom` |

### 行为逻辑

- **默认（开关关闭）**：弹幕发送/开关在**顶栏**（横竖屏全屏、半屏都保持原布局，底部栏不塞弹幕按钮，倍速/全屏不被挤占）
- **开启开关后**：仅**竖屏全屏**把弹幕发送/开关移到**底部控制栏**，顶栏隐藏（避免重复）
- 横屏全屏/半屏：无论开关如何，弹幕按钮始终在顶栏
- 设置路径：音视频设置 → 手势区块 →「竖屏全屏弹幕按钮放底部」

### 待实测（克喵第七轮）

- 默认（开关关闭）：竖屏全屏弹幕按钮是否在顶栏、底部栏倍速/全屏是否正常显示（不被挤占）
- 开启开关后：竖屏全屏弹幕按钮是否移到底部、顶栏是否隐藏
- 设置页音视频 → 手势：是否有「竖屏全屏弹幕按钮放底部」开关且能切换生效

### 七轮修正：弹幕按钮改独立分层避免挤压（2026-12-09）

克喵截图反馈：竖屏全屏 + 开关开启时，弹幕按钮塞进控制行导致**右侧全屏按钮被截断/挤掉**（截图 `41d4ee4d`）。要求参考 BiliPai 修复。

**根因**：上一轮把弹幕开关/发送塞进**底部控制行同一行**（时间/音频/画质/倍速/全屏同行），窄屏宽度不够就被挤出去。

**BiliPai 参考**：读了 `PortraitBottomInputBar`，它把弹幕输入栏做成**独立一层**（`Alignment.BottomCenter` 悬浮），和播放控制按钮不在同一行，互不挤压。

**修复**：`PlayerCtrlBar`（`VideoPlayerPane.kt`）把弹幕开关/发送从控制行移出，做成**独立一行**——插在进度条和控制行之间、靠右对齐（`Spacer(weight(1f))` 推右侧）。控制行恢复原样（播放/时间/音频/画质/倍速/全屏），不再含弹幕按钮，倍速/全屏不被挤占。

| 文件 | 说明 |
|------|------|
| `VideoPlayerPane.kt` | `PlayerCtrlBar`：弹幕开关/发送改为独立 `Row`（进度条与控制行之间、靠右），从控制行移除旧的弹幕按钮块 |

### 待实测（克喵第八轮）

- 竖屏全屏 + 开关开启：弹幕按钮是否在独立行（进度条下方、控制行上方、靠右），全屏/倍速/画质按钮是否完整不被挤占
- 竖屏全屏 + 开关关闭（默认）：弹幕按钮是否在顶栏、底部无独立弹幕行
- 横屏全屏/半屏：弹幕按钮是否仍在顶栏、底部无独立弹幕行

### 九轮修正：控制栏改用 BiliPai 滚动布局（2026-12-09）

克喵反馈：独立分层方案效果不好，要求参考 BiliPai 实际做法——**中间功能按钮组可水平滚动，播放/时间固定左，全屏固定右**（截图 `ab7ce660`/`d3934771`）。

**BiliPai 方案**：底部控制行分三段——
1. 左固定：播放/暂停按钮 + 时间显示（`00:13 / 00:32`）
2. 中间可滚动：弹幕开关/发送/CC/画质/倍速等按钮，`horizontalScroll` 包裹
3. 右固定：全屏/半屏按钮

窄屏时中间按钮放不下可左右滑动查看，全屏**永远不会被挤出屏幕**。

**修复**：`PlayerCtrlBar`（`VideoPlayerPane.kt`）删除独立的弹幕分层行，控制行改为三段式：
- `CircleIconButton`（播放/暂停）+ `Column`（时间竖排）——左固定
- 新增内层 `Row`（`weight(1f)` + `horizontalScroll(rememberScrollState())`）——中间可滚动区，放弹幕开关/发送（`showDanmakuControls` 时）+ 音频/画质/倍速胶囊
- `CircleIconButton`（全屏/半屏）——右固定

| 文件 | 说明 |
|------|------|
| `VideoPlayerPane.kt` | `PlayerCtrlBar`：① 删除独立弹幕分层 `Row`；② 控制行改三段式——左固定播放+时间、中间 `weight(1f)` + `horizontalScroll` 可滚动区（含弹幕/音频/画质/倍速）、右固定全屏；③ 新增 `horizontalScroll`/`rememberScrollState` import |

### 待实测（克喵第九轮）

- 竖屏全屏 + 开关开启：底部控制行是否呈三段式——左播放+时间、中间（弹幕开关+发送+音频+画质+倍速）可滑动、右全屏固定
- 竖屏全屏窄屏放不下：中间按钮组能否水平滑动查看全部、全屏按钮是否始终可见不被挤出
- 横屏全屏/半屏：横屏宽度充足时中间按钮是否全显（无需滑动）、全屏/播放是否仍两端固定
- 半屏：底部栏是否无弹幕按钮（`showDanmakuControls=false`）、布局正常


---

## 分享功能（feat/video-share，2026-12-10）

参考 BiliPai `feature/video/share/VideoShareSheet.kt` 的目标横排形态，实现视频分享。

### 功能范围

- **复制链接**：复制干净的视频链接到剪贴板（无跟踪参数）
- **微信**：定向分享到微信（未安装时降级到系统分享面板）
- **QQ**：定向分享到 QQ（未安装时降级到系统分享面板）
- **更多**：系统分享面板（`ACTION_SEND` chooser）

**注**：B 站好友 / 分享到动态 / 分享卡片图放后续阶段（需动态转发接口/私信模块/图片渲染）。

### 分享文本格式

```
【视频标题】
https://www.bilibili.com/video/{bvid}
```

### 新增文件

| 文件 | 说明 |
|------|------|
| `core/common/.../VideoShareUtils.kt` | 分享工具：`cleanVideoUrl(bvid)`/`cleanUrl(url)`/`buildShareText(title,url)`/`copyLink(context,label,url)`/`shareToTarget(context,packageName,title,text)`/`shareToSystem(context,title,text,chooserTitle)`；常量 `WECHAT_PACKAGE`/`QQ_PACKAGE`；跟踪参数过滤 |
| `feature/video/.../player/VideoSharePanel.kt` | `VideoSharePayload`（title/bvid/coverUrl/upName/playCountText）+ `VideoSharePanel`（底部弹窗，横排 4 个圆形图标按钮：复制链接/微信/QQ/更多）；`shareText` 计算属性；`ShareTargetItem` 加 `brandIconRes` 支持品牌彩色图占满整圆 |
| `feature/video/src/main/res/drawable/ic_wechat.xml` | 微信品牌图标（绿色圆底+双气泡+眼睛，图标库无此字形，自建 vector） |
| `feature/video/src/main/res/drawable/ic_qq.xml` | QQ 品牌图标（蓝色圆底+企鹅，图标库无此字形，自建 vector） |

### 改动文件

| 文件 | 说明 |
|------|------|
| `feature/video/.../interaction/VideoActions.kt` | 加 `onShareClick: () -> Unit = {}` 参数；分享 chip 接回调 |
| `feature/video/.../detail/VideoDetailPage.kt` | 加 `onShareClick: () -> Unit = {}` 参数；透传给 `VideoActions` |
| `feature/video/.../player/VideoPlayerPane.kt` | 加 `onOpenSharePanel: () -> Unit = {}` 参数；替换原来的占位 Toast |
| `feature/video/VideoScreen.kt` | ① 新增 `sharePanelOn` 状态 + `sharePayload` 派生（从 `ids.bvid` + `detail` 构造） + `openSharePanel` lambda；② `VideoPlayerPane` 传 `onOpenSharePanel`；③ `VideoDetailPage` 传 `onShareClick`；④ 挂 `VideoSharePanel`（不依赖 `fullOn`，详情页 chip 与播放器按钮共用） |

### 关键设计

- **分享数据源**：`playback.value.ids.bvid`（`ResolvedVideoIds` 已有 bvid 字段）+ `playback.value.detail`（标题/封面/UP主/播放数）
- **图标**：复制链接 `Icons.Outlined.Link`；更多 `Icons.Outlined.MoreHoriz`；微信/QQ 用**品牌彩色图标**（`feature/video/src/main/res/drawable/ic_wechat.xml` / `ic_qq.xml`，Material Icons 无此品牌字形，按约定自建 vector 复刻官方 logo，占满整圆渲染）
- **不依赖 `fullOn`**：详情页半屏时的分享 chip 和播放器全屏时的分享按钮共用同一面板，`sharePanelOn` 状态全局控制
- **未安装目标应用回退**：`shareToTarget` 返回 false 时自动降级到系统分享面板（提示"未安装微信/QQ"后仍可分享）

---

## 高能进度条（弹幕密度山脊）（feat/energy-progress-bar，2026-12-10）

### 功能说明

- 参照 BiliPai 播放器实现，在进度条上叠加**弹幕密度山脊曲线**，高亮视频高能片段，优化原单调进度条
- 「更多设置 > 音视频设置 > 进度条」新增**「是否开启高能进度条」**开关，**默认关闭**
- 数据源走**弹幕密度兜底**（官方 pbp 接口 `bvc.bilivideo.com/pbp/data` 已 404，沿用 BiliPai 的兜底方案）：gRPC 拉全量分段弹幕 → 按秒桶聚合 → 归一化 → 分级（QUIET/NORMAL/HOT）
- 渲染层参照 BiliPai `VideoProgressBar`：磨砂底轨 + 山脊渐变填充 + 山脊描边/辉光 + HOT 段加亮线 + 右侧圆点滑块；赞助片段（SponsorBlock）标记保留

### 新增文件

| 文件 | 说明 |
|------|------|
| `feature/video/.../player/EnergyProgressCalculator.kt` | 高能进度条核心计算：`EnergyDensity`（QUIET/NORMAL/HOT）+ `EnergyRidgeSample`（fraction/intensity/density）；`buildDanmakuDensityCounts`（弹幕时间按秒桶聚合，目标约 240 桶）/`normalizeDensityCounts`（按峰值归一化）/`resolveEnergyDensity`（分级阈值 0.30/0.70）/`buildEnergyRidgeSamples`（生成渲染层采样点） |

### 修改文件

| 文件 | 说明 |
|------|------|
| `core/danmaku/.../VodDanmakuRepository.kt` | 新增 `fetchAllProgressMs(ids, durationMs)`：按 6 分钟窗口并发拉全量分段弹幕，汇总 `DanmakuItem.progressMs`；单段失败跳过不影响其它段；补 `ResolvedVideoIds`/`danmakuWindowStartMs`/`toDanmakuWindowId` + 协程 `async`/`awaitAll`/`coroutineScope` import |
| `core/video/.../playback/VideoPlaybackController.kt` | ① 构造函数 `danmakuRepository` 由参数提升为 `private val`；② 新增 `fetchAllDanmakuProgressMs()`：从 `vodSession` 取 ids + playbackSource/player duration，调仓库拉全量弹幕时间 |
| `core/settings/.../AppPrefs.kt` | `PlaybackPrefs` 加 `energyProgressBar = store.boolean("energy_progress_bar", false)` |
| `feature/video/VideoViewModel.kt` | ① 暴露 `energyProgressBarEnabled`（开关 StateFlow）+ `energyRidgeSamples`（采样点 StateFlow）；② `observeEnergyProgressBar()` combine 开关+视频状态+进度，按 cid 去重、`loadingEnergy` 防并发重复拉取；③ `loadEnergyRidgeSamples()` 调 controller 拉弹幕 → 聚合归一化 → 生成采样点 |
| `feature/video/.../player/VideoPlayerPane.kt` | ① 数据链路：`VideoPlayerPane` → `VideoPlayerOverlay` → `PlayerCtrlBarHost` → `PlayerCtrlBar` 逐层传 `energyRidgeSamples`；② `PlayerCtrlBarHost` 计算并传 `bufferedFraction`（缓冲比例）；③ **绘制层**：M3 Slider 保留手势与 SponsorBlock 标记（`trackMarkers()` 仍挂在其 Track modifier，轨道颜色改透明），thumb 改 1dp 透明占位，其下叠 `drawWithCache` Canvas 视觉层画磨砂底轨 + 山脊渐变/描边/辉光/HOT 加亮线 + 缓冲条 + 已播放进度 + 圆点滑块 |
| `feature/settings/.../audioVideo/AudioVideoSettingsScreen.kt` | 新增「进度条」分组 header + 「是否开启高能进度条」`SettingSwitch`（`prefs.energyProgressBar`，默认关闭） |

### 上游合并注意

- **`VideoPlayerPane.kt` 高冲突**：本次重构了 `PlayerCtrlBar` 的 Slider 区（透明化 + Canvas 叠加），并在 `VideoPlayerPane`/`VideoPlayerOverlay`/`PlayerCtrlBarHost`/`PlayerCtrlBar` 四层加了 `energyRidgeSamples` 参数；上游若改动播放器控制栏，合并时需重点比对这几处
- **`AppPrefs.kt` FeedPrefs**：本次仅加 `energyProgressBar` 一个 boolean，风险低；`SettingStore` 未新增方法（复用已有 `boolean()`）
- **`VodDanmakuRepository` / `VideoPlaybackController`**：新增方法不改已有签名；`danmakuRepository` 提升为 `private val` 是唯一构造改动，上游若改该构造参数列表需注意
- **图标约定**：本次未用任何图标（纯 Canvas 绘制），符合「图标用图标库」约定
