# 59 · 阅读器进度条：拖动预览，松手才跳

## 旧行为的问题

`onProgressChanged(fromUser = true)` 直接 `pager.setCurrentItem(progress, true)`：手指滑过 20 章，就发 20 次切页，`onPageSelected` 连环触发，每次都去 `prefetch()` + 写库（`saveState`），弱网下还会连环抓正文。

## 新行为

- 拖动过程中只更新文案：左下角页码变成 `12/240`，顶部章节名显示「第 12 章 xxx（松手跳转）」；
- `onStopTrackingTouch` 才真正 `setCurrentItem`，并在原页时把标签恢复；
- 一次拖动只产生一次切页、一次状态保存、一次预取。

## 注意

松手后标签由 `onPageSelected` 统一回写，不另存状态，避免两边文案不一致。
