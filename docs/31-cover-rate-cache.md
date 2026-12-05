# 31 · 真实封面、语速与预缓存

三个此前悬着的项一次补齐：书架/详情用真实封面、朗读语速可调、后三章进本地缓存。

## 真实封面

数据链路：`ruleSearch.coverUrl` → `SearchHit.cover`，加书架时 `ruleBookInfo.coverUrl` 若拓到更清晰的图就覆盖，最终落到 `books.coverUrl`。

渲染在 `BookCoverView` 内部完成，外部三处调用只多传一个 `coverUrl`，布局零改动：

- Coil `ImageRequest` + `allowHardware(false)`（软件位图，避免自绘 canvas 拿到 hardware bitmap 崩）；
- `centerCrop` 手动算缩放：取 `max(w/dw, h/dh)` 的 scale，居中平移后 `setBounds` 绘制；
- 圆角用 `Path.addRoundRect` + `clipPath` 裁，不再靠 `drawRoundRect`（那是给渐变底用的）；
- 图上叠一层从 42% 高度开始的黑色渐变遮罩（`0x00 → 0xE6`），保证底部三行书名在任何封面上都可读；
- 加载成功前仍显示渐变占位，失败回落到渐变，不出现空白块。

URL 变化才重新请求，`RecyclerView` 复用时不会重复拉同一张图。

## 语速

- 存储：`ReaderPrefs.speech_rate`，范围 0.7x–2.0x，步长 0.05，滑杆 0–26 档映射；
- 生效时机：引擎初始化时读一次（`configureTts`）、设置里拖动即时 `setSpeechRate`、每次开始朗读前再对一次；
- 弹层三行滑杆统一由 `sliderRow` 生成，回调 `onStyleChanged` 同时刷新排版与语速，不重建页面。

## 预缓存

`ReaderActivity.prefetch(position)`：每次翻页后预取 `position+1 .. position+3`，只抓 `content` 为空且有 `url` 的章，串行执行（避免同时打三个请求被站点限速），成功即 `UPDATE chapters SET content=...`。

效果：正常顺序阅读时，往后翻基本不出现加载态；退出重进也能读已抓过的章——这是离线的**最小可用单元**，不是完整「缓存全本」。

`prefetching` 记录在途章节，翻页来回切不会重复请求同一章。语速与预缓存都只依赖已有表结构，本轮不需要升 DB 版本。

## 已知边界

- 封面图直接按原尺寸解码，大图（>2000px）在小屏上会浪费内存，后续接 Coil 的 `size()` 约束；
- 语速只作用于系统 TTS，第三方引擎可能不自持该参数；
- 预缓存不判断网络类型，流量敏感场景应加 `ConnectivityManager` 判断。
