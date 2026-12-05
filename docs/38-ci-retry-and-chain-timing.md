# 38 · CI 重试与续读时序

## CI 不把网络抖动当代码错误

同一个 `KSP` 插件在两个提交之间会天然失败一次，日志是 `could not resolve plugin artifact ...`，耗时只要 30 秒——这不是代码问题。处理：

- job 级 `GRADLE_OPTS` 拉长连接 / 读超时到 60s，仓库重试 5 次，退避起始 3s；
- `Build debug APK` 包一层三次循环，每次失败等 20s 再试，全失败才 `exit 1`；
- 下载 gradle 发行包加 `curl --retry 3`；
- 单测步骤不重试（真失败就该停，重试只会浪费 3 分钟）。

## 续读的时序隐患

上一版用 `autoAdvance: Boolean` + `setCurrentItem(next, true)`（平滑滚动）。两个问题：

1. 平滑滚动下 `onPageSelected` 可能晚于 `post {}` 的复位任务，标记被提前清掉 → 朗读被当成手动翻页掐断；
2. 布尔标记无法区分“切到第 N 章”和“切到第 M 章”，间隔多次切页时会误判。

改成 `pendingAutoIndex: Int`：

- 续读时写入 `next`，并 `setCurrentItem(next, false)` 直接跳页（不带动画，`onPageSelected` 立即到）；
- 回调里 `position == pendingAutoIndex` 才算自动，消费掉标记后继续读；否则视为手动，停朗读；
- `stopSpeaking()` 里也清标记，避免残留。

## 边界

自动续读仍会在后台串行拓正文，弱网下可能追不上朗读速度（`continueSpeaking` 拓不到就停并提示）；下一版可加“预取失败时暂停而非停止”。
