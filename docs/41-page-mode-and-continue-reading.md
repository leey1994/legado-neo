# 41 · 翻页方向与续读入口

## 翻页方向可切换

阅读器从“只能横向翻章”变成两档：

- **左右翻章**（默认）：ViewPager2 横向，点左右 1/3 切章；
- **上下滑动**：ViewPager2 纵向，点上下 1/3 切章，中间仍是控制层。

实现要点：

- 方向在 `installPager` 首次装载时定好，避免注册回调后再切方向导致 `onPageSelected(0)` 把进度写回第 0 章；
- 设置面板里切换时走 `applyPageMode()`：先记住 `currentItem`，切完 `setCurrentItem(target, false)` 补回，位置不丢；
- `dispatchTouchEvent` 的点击判定仍是 16px / 350ms 阈值的“点击 vs 滑动”区分，纵向滑动不会被误判成点击切章。

布局未改动——ViewPager2 自带方向支持，不需要第二套页面。

## 书架“继续阅读”直进阅读器

之前长按菜单里“继续阅读”和“书籍详情”都跳详情页，等于摆设。现在：

- 继续阅读 → `ReaderActivity` + `EXTRA_CHAPTER = book.lastChapter`，直接落到上次读到的那章；
- 书籍详情 / 目录 → 仍进详情页。

## 版本号

`versionCode 1 → 2`，`versionName 0.1.0-alpha01 → 0.2.0-alpha01`，对应本轮功能面（书源 JSON 规则、自定义头、书源自检、翻页方向）。APK 产物名不含版本号，靠 artifact 里的 sha 区分。

## 未验证

纵向模式下 `ChapterFragment` 的内容高度仍按“一页一章”排版，不是连续滚动阅读；`setCurrentItem(target, false)` 在方向刚切换、adapter 未重排时的行为只靠 ViewPager2 官方语义推断，未在真机确认。
