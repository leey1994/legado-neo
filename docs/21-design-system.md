# 21 · 设计系统与 Android 资源映射

> 原型（`prototype/*.css`）里的每一个 token，在这里都对应到 Android 侧的可实现物：一份 `res/values/{colors,dimens,type,themes}.xml`，以及一张“组件 → 上游 layout → Neo 实现”的映射表。

## 1. 设计原则

1. **内容优先**：页面只留一层卡片、一条分割线，不用多层容器包内容。
2. **一个动作一个入口**：每个页面顶部最多 2 个 icon button，其余收进 `OptionSheet`。
3. **弹层只有三种形态**：`OptionSheet` / `ConfirmDialog` / `FullScreenEditor`（見 docs/20），不再新增 Dialog 子类。
4. **单手可达**：所有主操作落在屏幕下半部 60%；底部导航高 58dp。
5. **状态齐全**：每个列表页必须具备 loading / empty / error 三态。

## 2. 颜色 Token

### 2.1 语义角色（浅色 / 深色）

| Token | Light | Dark | 用途 |
|---|---|---|---|
| `neo_bg` | `#F2F4F2` | `#0F1411` | 页面底色 |
| `neo_surface` | `#FFFFFF` | `#181F1A` | 卡片、弹层 |
| `neo_surface_variant` | `#EEF2EF` | `#202A23` | chip 容器、次级块 |
| `neo_surface_sunken` | `#E7ECE8` | `#27332B` | 进度条轨道、skel 基色 |
| `neo_on_surface` | `#141A16` | `#E9F0EA` | 主文字 |
| `neo_on_surface_variant` | `#6F7B73` | `#93A297` | 次级文字 |
| `neo_outline` | `#E3E9E4` | `#2A352D` | 分割线、描边 |
| `neo_primary` | `#12A05E` | `#2FBE7C` | 强调、按钮、当前 Tab |
| `neo_on_primary` | `#FFFFFF` | `#0B2318` | 主色上的文字 |
| `neo_primary_container` | `#E2F4EA` | `#16352A` | pill 背景 |
| `neo_on_primary_container` | `#0B7A46` | `#7EE0B0` | pill 文字 |
| `neo_error` | `#C4453F` | `#E0736C` | 危险动作 |
| `neo_error_container` | `#FBECEB` | `#33201F` | 危险按钮底色 |
| `neo_scrim` | `#0A0E0B` / 42% | `#000000` / 60% | 弹层遮罩 |

### 2.2 阅读器背景四套（与原型 `BG` 严格一致）

| 主题 | 背景 | 正文 | 次要 |
|---|---|---|---|
| 纸白 `reader_paper` | `#F7F6F1` | `#2B2B28` | `#9A978D` |
| 米黄 `reader_sepia` | `#F3E8D2` | `#3A3226` | `#A19680` |
| 护眼 `reader_green` | `#E4EEE2` | `#26312A` | `#7F8F84` |
| 夜间 `reader_night` | `#14171A` | `#C9D1CF` | `#6B7679` |

封面八组渐变色（`g1..g8`）保留在 `colors.xml` 的 `cover_g1_start/end` 中，供 `BookCoverView` 绘制。

### 2.3 使用规则

- 禁止在业务代码写十六进制色值；只允许 `?attr/colorXxx` 或 `@color/neo_*`。
- 深色模式不另建一套布局，只靠 `values-night` 覆盖颜色。
- 阅读器颜色由 `ReaderTheme` 数据类下发，不读系统夜间开关。

## 3. 尺寸与间距

| 语义 | dp | 来源 |
|---|---|---|
| `space_1..5` | 4 / 8 / 12 / 16 / 20 | 原型 `--sp1..--sp5` |
| `page_margin` | 16 | 内容区左右内边距 |
| `gap_grid` | 11（横）/ 16（纵） | 书架三列网格 |
| `radius_sm / md / lg / xl` | 10 / 14 / 18 / 24 | 卡片、Sheet 圆角 |
| `nav_height` | 58 | 底部导航 |
| `touch_min` | 48 | 可点区域最小边 |
| `sheet_handle_h` | 4 × 38 | 拖拽条 |
| `cover_aspect` | 3 : 4.15 | 封面比例（`CoverView` 重写 `onMeasure`） |

## 4. 字体与行高

行高统一用 `lineSpacingMultiplier`，不用固定 dp，避免系统字号放大后被截断。

| 样式 | 字号 | 字重 | 行高倍数 | 用途 |
|---|---|---|---|---|
| `Neo.Text.Brand` | 22sp | 800 | 1.2 | 书架标题 |
| `Neo.Text.Title` | 19sp | 700 | 1.3 | 页面标题、书名 |
| `Neo.Text.Headline` | 16sp | 700 | 1.35 | 分区标题 |
| `Neo.Text.Body` | 15sp | 400 | 1.5 | 正文 |
| `Neo.Text.BodyStrong` | 14sp | 600 | 1.45 | 列表主文 |
| `Neo.Text.Caption` | 12sp | 400 | 1.4 | 辅助说明 |
| `Neo.Text.Micro` | 11sp | 500 | 1.3 | 角标、底栏 |
| `Neo.Text.Reader` | 17sp（可调 14、24） | 400 | 1.85（可调 1.4、2.4） | 阅读正文 |

正文段落 `textIndent = 2em`、`textAlign = justify`，字距 0.02em。

## 5. 组件规格

### 5.1 BookCoverView（自绘）

- 层级：渐变底 → 顶部柔光 → 左侧书脊阴影 → 内描边 1dp（白 26%）→ 作者行（8.5sp）→ 书名（14sp，最多 3 行）。
- 不加载网络图时用 `g1..g8` 渐变 + 首字；有封面图时叠加 55% 黑色遮罩保证文字可读。
- 进度为 100% 时右上角 `已读完` 角标。

### 5.2 OptionSheet

- `BottomSheetDialogFragment` + `RoundedCornerShape(24.dp, 24.dp, 0, 0)`，最大高 88% 屏高。
- 分组标题 11sp、letterSpacing 0.06em；条目高 52dp，右侧 chevron 16dp。
- 列表超过 7 项时顶部加搜索框；超过 15 项时强制虚拟列表。
- 不提供“确定”，点即生效；破坏性动作放最后且文字用 `neo_error`。

### 5.3 ConfirmDialog

- 宽 `min(330dp, 86% 屏宽)`，圆角 18dp，标题 17sp，正文 13sp。
- 按钮左右等分，取消在左（描边钮），确认在右（危险钮）。

### 5.4 Chip / Pill

- Chip 高 32dp、圆角 999dp、选中时主色填底白字；Pill 高 24dp、11sp。
- 横滑容器 `HorizontalScrollView` 隐藏滚动条，左右再各留 4dp 溢出暗示。

### 5.5 底部导航

- 高 58dp + 手势区，四个 Tab 等分；未选中 `neo_on_surface_variant`，选中 `neo_primary`。
- 重选当前 Tab → 列表回顶；已在顶部再按一次 → 触发“回到上次阅读”。
- 根页面拦截返回键：连按两次退出，间隔 2s，附 Snackbar 提示。

### 5.6 ReaderChrome

- 控制层用 `alpha + translationY` 双动画，200ms `FastOutSlowIn`。
- 进度条自定义 `Drawable`（轨道 3dp、手柄 14dp），不用原生 `SeekBar` 默认样式。
- 目录抽屉高 62% 屏高，当前章自动居中；页签“目录 / 书签 / 笔记”共用同一 RecyclerView + 不同 Adapter。

## 6. 与上游布局的对照

| 上游 | 行数/结构 | Neo 处理 |
|---|---|---|
| `activity_main.xml` + `main_bottom_nav` | BottomNavigationView + 6 Fragment | 改 4 Tab，`labelVisibilityMode="labeled"` |
| `activity_book_info.xml` | 嵌套 ScrollView 5 层 | 单层 `NestedScrollView` + 3 个 section |
| `activity_read_book.xml` | FrameLayout + 30+ menu item | `ReaderShell` + 四个 `OptionSheet` 分组 |
| `dialog_recycler_view.xml`（27 处复用） | ListView + 标题 | 统一 `OptionSheet` |
| `activity_book_source_*.xml` | 3 个 Activity | 合并为 1 个页面 + 3 个页签 |

## 7. 无障碍与适配

- 所有图标按钮 `contentDescription` 必填；封面 `contentDescription` 为“书名，作者，进度 X%”。
- 系统字体放大到 1.3× 时列表行高自适应（禁止固定 `layout_height`）。
- 深色模式下封面渐变需降亮度 12%，否则白字发灰。
- 支持横屏：书架网格变 4 列，阅读器锁定竖屏（可在设置中解锁）。

## 8. 待定

- 是否引入 Compose：设计系统已按“资源 + 自定义 View”双轨准备，两种技术栈均可复用这些 token。
- 封面渐变色是否需要跟随深色模式调整，待真机对比后定。
