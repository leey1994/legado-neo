# 29 · 三个一级页面从占位换真页

## 1. 发现

`DiscoverFragment`：按 `bookSourceGroup` 分组列出已导入书源。

- 顶部标题 + 副标题（源数量 / 启用数）
- 行：书源名 / baseUrl / 分组
- 点击行 → 进入搜索页；底部「管理书源」→ 书源页
- 空态提示去导入

## 2. 订阅

`SubsFragment`：“追更看板”。

| 指标 | 口径 |
|---|---|
| 在读 | `progress in 1..99` |
| 未读 | `progress == 0` |
| 已读 | `progress >= 100` |

正在追的列表按 `updatedAt` 降序，行内显示「作者 · 第 N 章 / 共 M 章 · 进度%」。数据全部来自 `books` 表，没有额外报表逻辑。

## 3. 我的

`MeFragment`：五行，全部可点且真生效。

| 行 | 行为 |
|---|---|
| 阅读设置 | 拉起 `ReaderSettingsSheet`，改字号 / 行距并持久化 |
| 阅读背景 | 循环切四套背景，行内副文案同步 |
| 书源管理 | 跳 `SourceManagerActivity` |
| 清理正文缓存 | `UPDATE chapters SET content = ''`，Toast 报清理章数 |
| 关于 | 显示 `BuildConfig.VERSION_NAME` |

版本号从 `BuildConfig` 读，不再写死。

## 4. 导航变化

`MainActivity.createFragment(tag)` 变成 when 分支映射，占位页只作为未知 tag 的兼底。仍然是 add + show/hide，切 Tab 不丢滚动位置。

## 5. 构建记录

- run #25 失败：`Unresolved reference 'subs'`——推送时 `SubsFragment.kt` 没真正写进仓库（本地文件清单里根本没有这个文件）
- 已通过拉远端 tree 确认缺失后补推，run #26 绿
- 教训：多文件推送后应用 `ls` 校验关键文件是否存在，而不是只看 API 返回的 sha

## 6. 下一步

1. 章内字符偏移进度（当前只到章）
2. TTS 朗读
3. 加入书架时走 `ruleBookInfo` 补简介与封面
4. 搜索页缓存最近关键词
