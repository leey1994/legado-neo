# 30 · 章内进度、TTS 与详情补全

## 1. 章内字符偏移

之前只记到章，重进回到章首。现在记到字符：

- `books.lastOffset`（DB v4）保存**当前章内的字符偏移**，不是像素
- 保存：`ScrollView` 滚动 → `layout.getLineForVertical(scrollY)` → `getLineStart(line)`；600ms 防抖写库，`onPause` 补一次
- 恢复：仅当 `book.lastChapter == chapterIndex` 时生效，`getLineForOffset` → `getLineTop` → `scrollTo`

用字符而非像素的原因：换字号、换行距、转屏后像素值全部作废，字符偏移仍能落到同一句。

切章时 `updateReadingState(offset = 0)`，避免新章继承旧章的偏移。

## 2. TTS

- 底栏加第五个按钮（之前 4 个）：上一章 / 目录 / 朗读 / 背景 / 设置
- `TextToSpeech` + `UtteranceProgressListener`，语言优先 `zh-CN`，不支持时回退 `en-US`
- 正文分片：`getMaxSpeechInputLength() - 64`，首段 `QUEUE_FLUSH`、后续 `QUEUE_ADD`，最后一段用 id `seg-last` 判定播完
- 当前章正文未抓取时，先拓一次正文再读
- 切章、切后台、退出都会停
- `AndroidManifest` 加了 `<queries>` 声明 `TTS_SERVICE`（targetSdk 30+ 必需）

## 3. 详情补全

`ruleBookInfo.intro` 加入书源模型，解析 → 存 `sources.infoIntroRule` → 加书架时拓一次详情页：

- 拓到且长度 ≥ 12：用真实简介
- 拓不到 / 未配规则：回落到“来自某源。目录已抓取 N 章……”

没配规则的源不会多一次请求。

## 4. 背景切换不再重建页面

之前切背景会重建 adapter，丢失滚动位置。现在 `applyTheme` 只遍历已创建的 `ChapterFragment` 调 `refreshStyle()`，滚动位置与偏移都不受影响。

## 5. 翻车记录

| run | 错误 | 原因 |
|---|---|---|
| #27 | `Unresolved reference: updateProgress` | 改了 `BookDao` 接口但 `ReaderActivity` 还在调旧方法 |
| #28 | 语法错误 | TTS 局部变量 `engine` 遮蔽了同名属性，且误写了 `engine@SourceEngine()` |

两条都是“改了一边没改另一边”。之后改 DAO 接口会先全仓搜方法名。

## 6. 下一步

1. 真实封面：`share.ruleBookInfo.coverUrl` → Coil 加载，`BookCoverView` 叠高斯模糊底
2. 阅读进度按“章 + 段”展示在详情页
3. 朗读语速 / 音色选择
4. 缓存队列：预拓后 3 章
