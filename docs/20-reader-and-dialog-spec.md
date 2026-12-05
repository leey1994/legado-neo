# 阅读器与弹层规格 v0.1（Phase 1）

依据：`ReadBookActivity`、`book_read.xml`（30+ 项按 `menu_group_*` 分组）、`pref_config_read.xml`（38 个 key）、15 个阅读器配置弹窗、`PageView.kt` / `ReadView.kt` / `AutoPager.kt`。

## 1. READ-001 分层结构

```
ReaderShell (沉浸式窗口 / 系统栏 / 亮度 / 屏幕方向)
├── PageSurface        正文绘制与翻页（复用 PageView，不改解析）
├── TextLayer          选词、高亮、下划线、批注
├── ControlLayer       顶部栏 + 底部栏（点击中部唤起）
├── ChapterDrawer      目录 / 书签 / 笔记 三页签
└── PanelHost          设置、换源、听书、搜索等面板
```

约束：ControlLayer 与 ChapterDrawer 不得触发正文重新分页；面板开关期间保持阅读位置像素级不变。

## 2. 手势与点击区

| 区域 | 单击 | 双击 | 长按 | 横滑 |
|---|---|---|---|---|
| 左 1/3 | 上一页 | 唤起控制层 | 选词 | 翻页 |
| 中 1/3 | 唤起/收起控制层 | 选词 | 选词 | 翻页 |
| 右 1/3 | 下一页 | 唤起控制层 | 选词 | 翻页 |
| 顶部 24dp | — | — | — | 下拉显示状态栏（可配） |
| 底栏拖动 | 进度跳转 | — | — | — |

上游提供 `clickRegionalConfig`、`pageTouchSlop`、`pageTouchClick`、`customPageKey`，Neo 必须保留可配置能力，并在设置中提供“点击区域示意图”可视化（原实现为纯文字项）。

翻页动画保留上游枚举（无动画/覆盖/滑动/仿真/上下/滚动），`noAnimScrollPage` 与 `autoPager` 行为不变。

## 3. 控制层内容

顶部：返回、书名+章节名（可点开目录）、搜索、更多。
底部：进度条（可拖动，显示百分比与页码）、上一章/下一章、目录、夜间、朗读、设置。

“更多”按上游 4 组呈现，不新增功能：

| 组 | 项目 |
|---|---|
| 在线 | 换源、刷新、缓存、目录更新 |
| 文本 | TXT 目录规则、设置编码、重新分段、正文校对、生效替换、手动替换、去重标题、删除 ruby/h 标签、图片样式 |
| 本地 | 页面动画、获取进度、封面进度、反转内容、模拟阅读、书签、高亮规则、编辑内容、日志、帮助 |
| EPUB | 重导入书源、更新目录 |

> 上游 `menu_reader_more` 与 `menu_reader_all_features` 表明已存在“常用/全部”分层，Neo 沿用该分层，避免 30 项平铺。

## 4. 目录抽屉（READ-003）

- 三页签：目录 / 书签 / 笔记（对应 `ChapterListFragment`、`BookmarkFragment`、`HighlightFragment`）。
- 目录项：序号、标题、缓存标记、VIP/失效标记；当前章高亮并自动滚动到可视区。
- 顶部分组操作：正序/倒序、跳转进度、缓存范围、更新目录。
- 抽屉高度 65%，可上拖至 92%；拖动条与列表滚动不冲突（列表到顶后才交还手势）。
- 关闭后回到原页，不重置滚动位置。

## 5. 阅读设置面板（替代 15 个配置弹窗）

分两层：**常用面板**（Sheet，首屏可见 6 项）+ **全部设置**（全屏，按 6 组折叠）。

| 分组 | 承载内容 | 上游来源 |
|---|---|---|
| 排版 | 字号、行距、段距、首行缩进、两端对齐、标点压缩、简繁 | ReadStyleDialog、pref_config_read |
| 页面 | 页边距、双击翻页、音量键翻页、点击区域、翻页动画、滚动模式 | PaddingConfigDialog、ClickActionConfigDialog、PageKeyDialog |
| 背景 | 纯色/图片/透明度、夜间模式、护眼、亮度跟随 | BgTextConfigDialog、TipConfigDialog |
| 字体 | 字体选择、字重、字体缩放、封面字体 | FontSelectDialog、CoverFontConfig |
| 朗读 | 引擎、语速、音色、自动朗读、朗读控制条、HTTP TTS | ReadAloudDialog、ReadAloudControlsDialog、SpeakEngineDialog、HttpTtsEditDialog |
| 内容 | 替换规则、段落模式、重新分段、校对、EPUB 处理 | MoreConfigDialog、ManualReplaceRulesDialog、EffectiveReplacesDialog |

交互：所有改动即时预览（改动直接作用于当前页，取消则回滚），底部固定“恢复默认”。数值项使用滑杆 + 数字步进，不用输入框。

## 6. 选词与笔记

- 长按选词后浮出菜单：高亮、下划线、批注、复制、搜索、字典、朗读、分享（`TextSelectMenuConfigDialog` 可配置顺序与显隐）。
- 高亮样式：颜色 + 样式（背景/波浪线/虚线下划线），`HighlightStyleDialog` 合并为颜色网格 + 样式切换。
- 笔记：批注编辑用 Sheet，含原文引用、备注、时间；列表在目录抽屉“笔记”页签。
- 拖动选择手柄触控热区 ≥ 24dp，选词后正文不位移。

## 7. 状态与异常

| 状态 | 呈现 |
|---|---|
| 章节加载中 | 正文区骨架（保留当前页位置），底栏进度不变 |
| 加载失败 | 居中错误卡：原因 + 重试 + 换源，可返回目录 |
| 目录为空 | 空态卡：更新目录 / 换源 / 手动填目录地址 |
| 正文为空/VIP | 提示卡 + 换源入口，不自动跳章 |
| 缓存中 | 底栏进度条叠加细进度，不遮挡正文 |
| 朗读中 | 底部迷你控制条（播放/暂停/上一句/下一句/退出），随朗读高亮当前句 |
| 后台被杀 | 恢复到最后阅读位置，恢复提示 1.5s 自动消失 |

## 8. 性能与无障碍

- 首屏可读 < 500ms（缓存章节），翻页帧时间 < 16ms，长按选词响应 < 100ms。
- 分页结果缓存与 `PageView` 复用；面板开关不触发 `reSegment`。
- TalkBack：正文按段朗读；控制层按钮具备 `contentDescription`；进度条支持无障碍增减。
- 字体放大 200% 时底栏图标不换行、进度条仍可拖动。

## 9. 弹层形态决策规则（覆盖 97 个 Dialog）

| 判定 | 形态 | 适用 |
|---|---|---|
| 纯选项 ≤ 7 项、无输入 | `OptionSheet` | 27 个 `dialog_recycler_view` 弹窗、排序、分组选择、换源结果 |
| 二选一/危险确认 | `ConfirmDialog` | 删除、覆盖、退出、清空 |
| 单字段输入（名称/URL/密码） | `FormDialog` | 重命名、服务器、密码 |
| 多字段或需键盘长驻 | `FullScreenEditor` | 书源编辑、规则编辑、正文编辑、代码 |
| 需要对照原文/长内容 | `FullScreenPanel` | 校对、生效替换、日志、导入预览 |
| 纯反馈、无决策 | `Snackbar` / `Toast` | 保存成功、复制成功 |

统一要求：遮罩 40% 黑、顶部圆角 24dp、拖动把手 38×4dp、最大高度 92%、返回键先关弹层、键盘弹出时主体上移且操作按钮常驻、深色模式对比度 ≥ 4.5:1。

## 10. 与上游的接口边界

新 UI 只消费以下既有能力，不复制实现：

- `ReadBookActivity` 的章节加载、换源、缓存、朗读服务绑定。
- `PageView` 的排版与翻页绘制。
- `ReadBookViewModel` / `bookshelf` 的进度写入与同步。
- `pref_config_read` 的全部 key 与默认值（不做重命名，必要时加兼容读取层）。

验收：迁移后同一本书的 `durChapterIndex`、`durChapterPos`、书签、高亮、朗读进度、阅读设置全部保持一致。
