# 46 · 整库备份与恢复

## 为什么用 SAF 而不是应用私有目录

阅读器的数据是用户的：几百本书的进度、几十个书源。私有目录里的备份文件用户拿不出来，换机就丢。所以走系统文件选择器（`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`）：

- 导出：用户自己选位置和文件名（默认 `legado-neo-yyyyMMdd-HHmm.json`）；
- 恢复：用户自己选文件；
- 全程不需要存储权限，也不用处理 Android 10+ 的分区存储差异。

## 备份内容

```json
{
  "format": "legado-neo",
  "version": 1,
  "exportedAt": 1730000000000,
  "books": [ { "id": 123, "title": "...", "lastChapter": 42, "progress": 18 } ],
  "chapters": [ { "bookId": 123, "index": 0, "title": "第一章", "url": "..." } ],
  "sources": [ { "url": "...", "searchUrl": "...", "contentRule": "...", "charset": "...", "header": "...", "enabled": true } ]
}
```

- **不导出章正文**：正文是可再生的（按 `url` 重抓），带上会让文件从几百 KB 变成几十 MB；
- 目录必须导出：没有目录就得重抓 TOC，源挂了就再也进不去这本书；
- `lastOffset`、`progress`、`lastChapter` 一起带走，恢复后接着读。

## 恢复语义

- 按主键 `REPLACE` 覆盖：书以 `id`（由 bookUrl 推导，稳定）、书源以 `url`、章节以 `(bookId, index)`；
- 不删库：备份里没有的书不会消失，重复恢复是幂等的；
- 校验 `format`，版本高于当前支持则拒绝，避免读到未来字段时静默丢数据；
- 恢复完成后正文为空，第一次打开某章会自动抓取并回填。

## 边界

- 导出在协程里做整库序列化，书特别多（上千本 × 上千章）时会占用几秒；
- 没有自动备份/定时备份，也没有云端同步——这是刻意的：无账号、无网络依赖；
- 恢复中途被杀进程可能只写完一部分表，重来一次即可（幂等）。
