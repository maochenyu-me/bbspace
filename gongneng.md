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
