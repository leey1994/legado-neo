# 37 · 换源同步 bookUrl、朗读续章、失败重试

## 换源漏掉的字段

`updateSource()` 之前只写 `sourceName / chapterCount / coverUrl`，`bookUrl` 还是旧源地址。后果是换源后点「更新目录」会去旧站拓目录，拓不到就报“目录抓取失败”——看起来像书源坏了，其实是自己指错了地址。

现在 `updateSource(id, source, chapters, cover, bookUrl, time)` 一并把 `bookUrl` 换成新源详情页；`BookSync` 也传自己的 `book.bookUrl`。

## 朗读续章

`UtteranceProgressListener.onDone(LAST_SEGMENT)` 不再直接停下：

1. 若 `speaking` 仍为 true，取下一章；
2. 置 `autoAdvance = true`，`setCurrentItem(next)`；
3. `onPageSelected` 看到该标记得知是自动切章，**不停朗读**，进入 `continueSpeaking()`：取正文（库里没有就拓一次）→ `speak()`；
4. 到最后一章才 `setSpeaking(false)` 并提示。

手动切章、退出、切后台仍会走 `stopSpeaking()`，不会被自动续读干扰。`stopSpeaking()` 里也会清 `autoAdvance`，避免残留标记影响下一次翻页。

`loadText(index)` 把“取正文”抽成单一入口，TTS 与预缓存都复用，不再各写一套抓取逻辑。

## 抓取失败可重试

正文抓空或异常时，正文区显示原因并挂一个一次性点击：点一下重新 `loadChapter()`。之前是一段死文字，只能退出去重进。成功渲染后会 `setOnClickListener(null)`，避免正文区域的点击被误当作重试。

## 边界

自动续读会持续消耗流量（每章一次请求），长时间朗读需注意；未做“只读已缓存章节”的选项。
