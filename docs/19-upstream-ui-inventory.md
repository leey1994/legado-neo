# 上游 UI 资产全量清单（Phase 0 收口）

审计对象：`https://github.com/LegadoTeam/legado`，commit `330e606c4d57e08adc056ff8ab7a4132c784da9a`（2026-11-01，fix: 修复段落阅读模式背景未同步）。
审计方式：脚本扫描 `app/src/main/java` 与 `app/src/main/res`，逐项提取类名、`R.menu.*` 引用、Manifest 声明与资源目录。此前 docs/01、docs/13 中的“尚待审计”项在本文件收口。

## 0. 规模基线

| 指标 | 数量 | 说明 |
|---|---:|---|
| Kotlin 文件 | 1068 | `app/src/main/java` 全量 |
| UI 层 Kotlin 文件 | 483 | `io/legado/app/ui` |
| Activity 类 | 57 | Manifest 声明 59 条（含 6 个 Launcher 别名 Activity） |
| Fragment 类 | 19 | 含 2 个基类 |
| Dialog 类 | 97 | 含 2 个基类、1 个扩展文件 |
| layout | 253 | 另有 `layout-land` 横屏覆盖 |
| menu | 93 | 顶栏、多选、批量、阅读器全覆盖 |
| Preference XML | 16 | 7 个 `pref_config_*` + `pref_main` |
| 语言资源 | 9 套 | zh、zh-rTW、zh-rHK、en、ja、es、pt、vi + 默认 |
| 夜间资源 | `values-night` | 主题走自定义 Theme 体系而非纯 DayNight |

结论：这是“Activity 密集 + Dialog 密集”的经典 Android 结构，没有 Compose，也**没有任何 BottomSheet 实现**。所有弹层都由 `BaseDialogFragment` 承载。

## 1. Activity 全量映射

菜单列取自源码中的 `R.menu.*` 引用（`—` 表示无独立菜单，布局由 ViewBinding 绑定）。Neo 归属沿用 docs/05 的页面 ID。

### 1.1 启动、外壳与阅读

| Activity | 菜单 | Neo 归属 | 迁移策略 |
|---|---|---|---|
| MainActivity | main_bnv | AppShell | 保留 ViewPager 状态、启动副作用与返回语义，只换视觉层 |
| WelcomeActivity | — | LAUNCH-001 | 隐私协议与引导，保留原流程 |
| Launcher1–6 | — | LAUNCH-002 | 六个启动别名，仅换图标/主题，不改逻辑 |
| ReadBookActivity | book_read | READ-001 | Reader Shell 专项重构，业务解析不动 |
| ReadMangaActivity | book_manga | READ-MANGA | 专项，翻页与色彩滤镜独立 |
| AudioPlayActivity | audio_play | READ-AUDIO | 专项，前台服务与通知保留 |
| VideoPlayerActivity | video_play | READ-VIDEO | 专项，播放器内核保留 |

### 1.2 书籍、书架与目录

| Activity | 菜单 | Neo 归属 | 迁移策略 |
|---|---|---|---|
| BookInfoActivity | book_info | SHELF-009 | 重排信息层级，换源/编辑入口收进更多菜单 |
| BookInfoEditActivity | book_info_edit | SHELF-010 | 表单重做，字段与校验不变 |
| TocActivity | book_toc | READ-003 / SHELF-012 | 目录抽屉化，保留正序/倒序与缓存标记 |
| BookshelfManageActivity | bookshelf_manage, bookshelf_menage_sel | SHELF-006 | 批量选择模式统一到全局多选组件 |
| CacheActivity | book_cache | SHELF-015 | 缓存任务列表化，进度与失败可重试 |
| AllBookmarkActivity | bookmark | TOOL-007 | 书签/高亮合并为“笔记”入口 |
| SearchActivity | book_search | DISC-002/003 | 搜索页重做，多源结果保留 |
| SearchContentActivity | content_search | READ-013 | 正文搜索浮层，保留高亮跳转 |
| ExploreShowActivity | — | DISC-008 | 发现分类页 |

### 1.3 书源、规则与自动化

| Activity | 菜单 | Neo 归属 | 迁移策略 |
|---|---|---|---|
| BookSourceActivity | book_source, book_source_sel | SRC-001 | 列表重做，分组/启用/排序保留 |
| BookSourceEditActivity | source_edit | SRC-003 | 全屏编辑器，键盘与旋转状态恢复 |
| JsSourceEditActivity | — | SRC-003 | JS 编辑，代码高亮保留 |
| BookSourceDebugActivity | book_source_debug | SRC-004 | 调试面板，日志分区 |
| SourceLoginActivity | — | SRC-005 | 登录容器，WebView/表单双模式 |
| ReplaceRuleActivity | replace_rule, replace_rule_sel | TOOL-006 | 替换规则列表 |
| ReplaceEditActivity | replace_edit | TOOL-006 | 规则编辑 |
| DictRuleActivity | dict_rule, dict_rule_sel | TOOL-007 | 字典规则 |
| HighlightRuleActivity | highlight_rule, replace_rule_sel | TOOL-007 | 高亮规则 |
| AutoTaskActivity | auto_task, auto_task_sel | TOOL-008 | 自动任务 |
| AutoTaskEditActivity | auto_task_edit | TOOL-008 | 任务编辑 |
| AutoTaskDebugActivity | — | TOOL-008 | 任务调试 |
| TxtTocRuleActivity | txt_toc_rule, txt_toc_rule_sel | TOOL-014 | TXT 目录规则 |
| CodeEditActivity | code_edit_activity | EDITOR-001 | 通用代码编辑器，复用即可 |

### 1.4 RSS

| Activity | 菜单 | Neo 归属 | 迁移策略 |
|---|---|---|---|
| RssSourceActivity | rss_source, rss_source_sel | RSS-002 | 源列表 |
| RssSourceEditActivity | source_edit | RSS-003 | 源编辑 |
| RssSourceDebugActivity | rss_source_debug | RSS-006 | 调试 |
| RssSortActivity | rss_articles | RSS-004 | 文章列表 + 排序 |
| ReadRssActivity | rss_read | RSS-005 | 文章阅读，复用阅读器壳 |
| RssFavoritesActivity | rss_favorites | RSS-008 | 收藏 |
| RuleSubActivity | source_subscription | RSS-007 | 规则订阅 |

### 1.5 工具、设置与系统

| Activity | 菜单 | Neo 归属 | 迁移策略 |
|---|---|---|---|
| ConfigActivity | search_view | ME-002 | 设置聚合页 + 搜索 |
| BottomBarSkinActivity | bottom_bar_skin | ME-003 | 底栏外观 |
| BottomBarSkinAssignActivity | bottom_bar_skin_assign | ME-003 | 底栏分配 |
| AboutActivity | about | ME-004 | 关于 |
| ReadRecordActivity | book_read_record | TOOL-009 | 阅读记录 |
| FileManageActivity | — | TOOL-010 | 文件管理 |
| HandleFileActivity | — | TOOL-010 | 文件处理 |
| QrCodeActivity | qr_code_scan | TOOL-011 | 扫码导入 |
| WebViewActivity | web_view | COMMON-001 | 通用 WebView |
| PermissionActivity | — | SYSTEM-001 | 权限申请壳 |
| SharedReceiverActivity | — | ENTRY-001 | 分享/打开入口 |
| OnLineImportActivity | — | TOOL-001 | 在线导入 |
| VerificationCodeActivity | verification_code | SRC-005 | 验证码 |
| OpenUrlConfirmActivity | open_url_confirm | COMMON-002 | 外链确认 |
| FileAssociationActivity | — | SYSTEM-002 | 文件关联 |

### 1.6 导入弹窗族

11 个 `Import*Dialog`（书源、RSS 源、替换、字典、高亮、TXT 目录、HTTP TTS、主题、自动任务、数据、本地书）+ `AddToBookshelfDialog` 构成统一“导入向导”：选择来源 → 解析预览 → 冲突处理 → 结果汇总。Neo 侧收敛为一个 `ImportFlowHost`，业务解析仍调用各 `Import*` 的现有逻辑。

## 2. Fragment 清单

| Fragment | 归属 | 备注 |
|---|---|---|
| BaseBookshelfFragment | SHELF-001 | 两套书架共同基类 |
| BookshelfFragment1 + style1/* | SHELF-001 | 旧版：分组 + 三个 Adapter（Grid/List/List2） |
| BookshelfFragment2 + style2/* | SHELF-001 | 新版：分组项 + Grid/List Adapter |
| BooksFragment | SHELF-001 | style1 内部书列表 |
| ExploreFragment | DISC-001 | 书源发现 |
| RssFragment | RSS-001 | 订阅首页 |
| MyFragment | ME-001 | 我的（PreferenceFragmentCompat） |
| ChapterListFragment | READ-003 | 目录 |
| BookmarkFragment | READ-013 | 书签页签 |
| HighlightFragment | READ-012 | 高亮页签 |
| AboutFragment | ME-004 | 关于页 |
| BackupConfigFragment / CoverConfigFragment / CoverFontConfigFragment / OtherConfigFragment / ThemeConfigFragment / WelcomeConfigFragment | ME-002 | 设置子页 |
| RssArticlesFragment | RSS-004 | 文章列表 |
| RssFavoritesFragment | RSS-008 | 收藏 |
| WebViewLoginFragment | SRC-005 | 登录 |
| QrCodeFragment | TOOL-011 | 扫码 |

## 3. Dialog 全量分类

| 家族 | 数量 | 代表 | Neo 形态 |
|---|---:|---|---|
| 阅读器配置 | 15 | ReadStyle / BgText / Padding / ClickAction / PageKey / ReadAloud×3 / SpeakEngine / MoreConfig / TipConfig / ReaderMenuConfig / TextSelectMenuConfig / AutoRead / HttpTtsEdit | 统一“阅读设置”双层面板：常用（Sheet）+ 全部（全屏） |
| 阅读器内容 | 8 | ContentEdit / HighlightNote / HighlightStyle / ShadowEdit / UnderlineEdit / ReviewDetail / EffectiveReplaces / ManualReplaceRules | 编辑器全屏；说明类 Sheet |
| 书籍操作 | 16 | ChangeBookSource / ChangeChapterSource / ChangeSourceResultOptions / Bookmark / ChangeCover / GroupEdit / GroupSelect / SourcePicker / SearchScope / Servers / ServerConfig / Manga×3 / TxtTocRule×2 | 换源与分组用 Sheet；封面/服务器用 Dialog |
| 导入与关联 | 13 | Import×11 / AddToBookshelf / OpenUrlConfirm / VerificationCode | 统一 ImportFlow |
| 通用控件 | 11 | Text / TextList / Wait / Photo / Code / Variable / UrlOption / SleepTimer / BookMemo / NumberPicker / BottomWebView | 抽成 Dialog 宿主组件库 |
| 其它 | 18 | Dict / FontSelect / FilePicker / ThemeList / ChangeTheme / Settings×2 / CurlAnalyzeUrl / CoverRuleConfig / SourceLogin / Passphrase | 按用途拆分 |
| 分组管理 | 5 | 书籍/书源/替换/RSS/高亮各一套 | 合并为一个通用 `GroupManageSheet` |
| 关于与日志 | 4 | AppLog / CrashLogs / Update / ReadRecordEdit | 全屏日志查看器 |
| Preference 适配 | 3 | EditText / List / MultiSelect | 由新设置组件替代 |
| RSS | 2 | ReadRecord / RssFavorites | Sheet |
| 基类 | 2 | BaseDialogFragment / BasePrefDialogFragment | 新 UI 提供 `NeoDialogFragment` |

关键事实：**97 个 Dialog 中有 27 个复用 `dialog_recycler_view`**，即“标题 + 列表 + 取消”的同一模式。这是本轮最大的收敛机会：一个 `OptionSheet` 可覆盖约 28% 的弹窗，且天然适配 Android 预测返回与拖动关闭。

## 4. 资源与主题事实

- 93 个 menu 中，`book_read.xml` 单项最多（30+ 项，按 `menu_group_*` 分为在线/文本/本地/EPUB 组），说明阅读器“更多”必须分组分层，不能平铺。
- 顶栏菜单普遍 2–12 项，`main_bookshelf.xml` 12 项 → 书架“更多”需要 Sheet 承载而非溢出菜单堆叠。
- 7 个 `pref_config_*` 对应设置子页：read、aloud、aloud_controls、backup、cover、cover_font、theme、other、welcome。
- 存在 `layout-land`、`values-night`、`values-*` 9 语言，Neo 的颜色与间距必须走 Token，不能在布局里写死色值。

## 5. 导航与返回语义（源码核验）

| 事实 | 源码位置 | 设计含义 |
|---|---|---|
| 底栏 `labelVisibilityMode="unlabeled"` | activity_main.xml | 上游只有图标；Neo 加文字标签需重新测量高度（≥56dp） |
| `ViewPager.offscreenPageLimit = 3` | MainActivity.initView | 切 Tab 不销毁页面，滚动位置天然保留 |
| Tab 动态隐藏 | upBottomMenu / realPositions | 用户可关闭“发现/订阅”，Neo 必须支持可变入口数量 |
| 重选书架回顶、重选发现压缩搜索 | onNavigationItemReselected | 保留该语义并在规格中写死 |
| 返回键先回书架，根页双击退出 | onBackPressedDispatcher | 与 Sheet/Dialog 关闭顺序叠加时需明确优先级 |
| 启动串行任务：隐私→更新→密码→崩溃→备份同步→书源订阅→目录更新 | MainActivity.onPostCreate | 新 UI 不得把这些移入页面层 |

## 6. 对设计系统的直接结论

1. 需要 `OptionSheet`（替代 27 处列表弹窗）、`FormDialog`（替代文本/数字输入）、`FullScreenEditor`（代码/正文/规则）、`WaitDialog`、`ImportFlow`。
2. 阅读器设置不能做成一个长列表：上游 15 个配置弹窗 + 30 项菜单，必须“常用 4 项 + 全部设置”。
3. 分组管理 5 套实现合并为 1 个组件，降低后续维护成本。
4. “我的”页 24 个 key 需要按 docs/16 的 6 个分组呈现，并保留 `myMore` 自定义显示。
5. 由于存在 9 套语言与 `values-night`，所有新增文案必须走资源，颜色必须走 Token。

## 7. 仍未覆盖（不阻塞 Phase 1）

- drawable/selector 复用率与图标替换成本。
- 无障碍：现有 `contentDescription` 覆盖率未统计。
- 动效时长与插值器现状。
- 平板（`sw600dp`）无独立资源，横向仅 `layout-land`。

以上四项列入 Phase 2 基础设施任务，在组件库落地时一并处理。
