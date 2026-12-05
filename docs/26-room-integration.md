# 26 · Room 接入

## 1. 表结构

```
books(id PK, title, author, groupName, intro, startColor, endColor,
      chapterCount, lastChapter, progress, updatedAt)
chapters(bookId FK→books.id ON DELETE CASCADE,
         chapterIndex, title, content)  PK(bookId, chapterIndex)
```

- `chapterIndex` 而非 `index`，避开 SQL 关键字
- `groupName` 而非 `group`，同上
- `chapters.bookId` 建索引，书架查询不扫正文表
- 正文单独成表，书架列表查询不付正文 IO 代价

## 2. 数据流

```
NeoApp.onCreate → NeoDatabase.get() → 首次启动 seed（若 books 为空）
ShelfFragment  ← Flow<List<BookEntity>>  ← bookDao.observeAll()
BookDetailActivity ← suspend get(id) + head(id, 4)
ReaderActivity ← suspend get(id) + all(id)
ChapterFragment ← suspend get(bookId, index)（按页懒加载）
阅读翻页 → bookDao.updateProgress(id, chapter, percent, now)
```

## 3. 行为变化

| 项 | 之前 | 现在 |
|---|---|---|
| 书架数据源 | `SampleBooks.all` 常量 | Room Flow，增删自动刷新 |
| 章节正文 | `SampleBooks.chapterText()` 生成 | `chapters` 表，首次启动一次性种子 |
| 阅读进度 | 只存在 SharedPreferences | 写入 `books.lastChapter/progress`，详情页显示真实百分比 |
| 继续阅读 | 固定第 0 章 | `lastChapter`，无记录时为 0 |
| 移出书架 | Toast（演示） | `DELETE FROM books`，级联删章节 |

字号、行距、背景仍走 SharedPreferences（`ReaderPrefs`），因为它们与库无关。

## 4. 待接

1. 书源引擎（规则解析 / 搜索 / 目录 / 正文）写入同一套表
2. 章节正文分页缓存，避免每次进入重建
3. 阅读进度改为章内字符偏移（当前只到章）

## 5. 已知取舍

- seed 数据约 150KB，首次启动在 IO 线程写入，不影响首帧
- `ChapterFragment` 每次绑定查一次库，12 章合计约 20KB，可接受；正文变大后改内存 LRU
