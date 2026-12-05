# 24 · 详情页与阅读器落地

## 1. 本阶段交付

| 文件 | 作用 |
|---|---|
| `ui/detail/BookDetailActivity.kt` | 详情页：封面、标题作者、进度、继续阅读、换源、简介、目录前四章 |
| `ui/reader/ReaderActivity.kt` | 阅读器壳：分区点击、控制层、进度拖动、四套背景 |
| `ui/reader/ChapterFragment.kt` | 单章滚动阅读页 |
| `ui/reader/ChapterPagerAdapter.kt` | ViewPager2 章节适配器 |
| `ui/reader/ReaderTheme.kt` | 纸白、米黄、护眼、夜间四套背景 |
| `res/layout/activity_book_detail.xml` | 详情页布局 |
| `res/layout/activity_reader.xml` | 阅读器布局 |
| `res/layout/fragment_chapter.xml` | 章节页布局 |

## 2. 交互规格

### 详情页

- 返回键左上角，无 ActionBar
- 封面 104dp 宽，按 3:4.15 自适应
- 「继续阅读」进第 1 章；目录前四章点击直接跳到对应章
- 「换源」弹 OptionSheet，三个候选书源

### 阅读器

| 手势 | 行为 |
|---|---|
| 左 1/3 点击 | 上一章 |
| 中间 1/3 点击 | 显示 / 隐藏控制层 |
| 右 1/3 点击 | 下一章 |
| 左右滑动 | ViewPager2 切章 |
| 拖动底部进度 | 跳章 |
| 底部背景按钮 | 纸白 → 米黄 → 护眼 → 夜间 循环 |

控制层上下各一块，200ms alpha + translationY 双动画；**隐藏后置 INVISIBLE**，避免不可见按钮吃点击。

### 已修复的冲突

首版把点击分区做在 `dispatchTouchEvent` 里，结果点「目录」按钮同时触发翻页。修正方式：

1. 命中点在控制层区域内时直接返回，不参与分区判定
2. 控制层隐藏时置 `INVISIBLE`，彻底断开点击

## 3. 构建验证

- run #9（commit `fd30b99`，含详情页 + 阅读器）：**success**
- 本轮只需一次修复（`windowDimAmount` → `backgroundDimAmount`），无 Kotlin 编译错误

## 4. 尚未完成

- 阅读设置 Sheet 目前只有四项只读展示，字号 / 行距未接真实控件
- 目录只有单页签（书签、笔记未接）
- 阅读进度未持久化，退出重进回到第 1 章
- 章节正文为演示文本（`SampleBooks.chapterText`）
- 详情页目录只显示前四章

## 5. 下一步

1. 阅读设置接 SeekBar（字号 14–24、行距 1.4–2.4），改完即时生效
2. 阅读进度用 SharedPreferences / Room 持久化
3. 接入 Room + 书源引擎，替掉 SampleBooks
4. 应用图标与启动页
