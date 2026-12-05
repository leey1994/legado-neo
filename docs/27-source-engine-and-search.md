# 27 · 书源引擎与搜索

## 1. 规则语法（受限子集）

选择器段用 `@` 串联，末段可为属性指令：

| 写法 | 含义 |
|---|---|
| `tag.li` | 标签选择 |
| `class.book-list` | class 选择 |
| `id.content` | id 选择 |
| `css:.list > li` | 原始 CSS 选择器逃生口 |
| `class.book-list.0` | 索引，取第 0 个 |
| `@text` / `@ownText` / `@html` | 文本 / 自有文本 / 内部 HTML |
| `@href` / `@src` | 原样属性 |
| `@abs:href` / `@abs:src` | 按页面 baseUrl 补全的绝对地址 |
| `@attr(data-id)` | 任意属性 |

示例：`class.book-list@tag.li` 取列表，`tag.a@abs:href` 取链接。

不支持（有意白名单）：`text.正则`、`{{js}}`、`&&` / `||` 多规则、`@js:`，避免引入脚本引擎带来的性能与安全成本。

## 2. 执行器

`SourceEngine`：

- GET + 移动端 UA，15s 连接 / 20s 读取超时
- 编码：先读 `Content-Type` 的 charset；没有声明时用替换符密度（>3 个 `\uFFFD`）启发式判 GBK
- URL：相对地址用 `URI.resolve` 补全
- 正文：优先取规则节点的 `html`，按 `<p>` 拆段；无 `<p>` 时按 `<br>` 切行；滤掉 `script/style/ins/iframe`
- 所有网络调用 `withContext(Dispatchers.IO)`

## 3. 演示书源

书源不写死在代码里拉第三方站点，而是指向本仓库的静态页：

```
https://raw.githubusercontent.com/leey1994/legado-neo/main/android/demo-source/
  search.html   → 2 本
  toc-1.html    → 3 章
  toc-2.html    → 3 章
  read-a/b/c.html → 正文各 4 段
```

好处：链路可重复验证、不依赖第三方站点存活、不会因为书源站改动而莫名失效。
验证结果：三个页面均 200，`book-list` 下 2 个 `li`，`chapter-list` 下 3 个 `li`，正文页 `#content` 各 4 个 `<p>`。

## 4. 搜索页

```
输入关键词 → SourceEngine.search() → SearchHit 列表
点“加入” → SourceEngine.toc() → books + chapters(url, content="") 落库
打开阅读 → ChapterFragment 发现 content 为空 → 按 url 抓正文 → updateContent 回填
```

- 入书架后第二次阅读不再走网络
- `books.sourceName` 记录来源，`SourceRegistry.byName` 找回规则
- 书 id 用 `bookUrl.hashCode()` 无符号化，同一本书重复加入不会产生两份

## 5. 数据库 v2

| 表 | 新增列 |
|---|---|
| `books` | `sourceName` |
| `chapters` | `url` |

`fallbackToDestructiveMigration()` 仍在，开发期升级会清库重播种子，后续稳定后再补 Migration。

## 6. CI

`Run unit tests` 步骤在 `assembleDebug` 之前，失败即停，日志同样 rsync 到 `ci/last-build.log`。
当前 8 个用例：列表 / 文本 / 绝对链 / 索引 / HTML / 缺失规则 / css 前缀 / attr。

## 7. 下一步

1. 书源导入：解析 Legado JSON（`ruleSearch` / `ruleToc` / `ruleContent`），建 `sources` 表
2. 发现页：书源分组浏览
3. 多书源并发搜索 + 去重
4. TTS 朗读与缓存队列
