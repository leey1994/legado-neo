# 25 · 设置、持久化与应用图标

## 1. 本阶段交付

| 文件 | 作用 |
|---|---|
| `ui/reader/ReaderPrefs.kt` | SharedPreferences 封装：字号、行距、背景、每本书进度 |
| `ui/reader/ReaderSettingsSheet.kt` | 阅读设置弹层：字号与行距滑杆 |
| `ui/reader/ReaderTheme.kt` | 增加字号 / 行距状态与读写 |
| `ui/reader/ChapterFragment.kt` | 新增 `refreshStyle()`，不重建页面即可改字号 |
| `res/mipmap-anydpi-v26/ic_launcher.xml` | 自适应图标 |
| `res/drawable/ic_launcher_foreground.xml` | 书本图形（双页 + 绿色书脊 + 书签） |

## 2. 行为说明

### 阅读设置

- 字号：14–24sp，滑杆实时生效，不重建页面（直接刷 `TextView`）
- 行际：1.40–2.40，滑杆 0–20 映射，步长 0.05
- 关闭弹层后设置保留，下次进入阅读器自动应用

### 持久化键

| Key | 类型 | 含义 |
|---|---|---|
| `neo_reader.font_size` | Int | 字号 sp |
| `neo_reader.line_spacing` | Float | 行距倍数 |
| `neo_reader.theme_index` | Int | 背景索引 0–3 |
| `neo_reader.ch_<bookId>` | Int | 该书最后阅读章 |

进入阅读器时：显式传入章节优先，否则读 `ch_<bookId>`；每次 `onPageSelected` 回写。

## 3. 应用图标

自适应图标：深色底 `#0F1411`，前景为翻开的书本（左页白、右页浅绿、书脊绿、顶部书签）。
因为 `minSdk 26`，只提供 `mipmap-anydpi-v26`，无需生成多尺寸 PNG。

## 4. 验证

- 构建：GitHub Actions 自动跑，失败会回写 `ci/last-build.log`
- 待真机确认：字号 24sp 时底部进度条不遮挡正文；夜间背景下控制层图标可辨识

## 5. 下一步

1. Room：`books` / `chapters` / `read_records` 三张表，替掉 `SampleBooks`
2. 书源引擎：规则解析 + 搜索 + 目录 + 正文
3. 发现页与订阅页从占位换成真页面
4. 启动页（SplashScreen API）与首次启动引导
