# 28 · 书源导入与管理

## 1. 导入格式

接受 Legado 书源 JSON（对象或数组），只读取下面这些字段：

| Legado 字段 | 映射 |
|---|---|
| `bookSourceName` | `BookSource.name` |
| `bookSourceUrl` | `baseUrl`（兼做表主键） |
| `bookSourceGroup` | `group` |
| `searchUrl` | `searchUrl`（`{{key}}` 换成 `%s`） |
| `ruleSearch.bookList` | `searchListRule`（必需，缺则丢弃） |
| `ruleSearch.name` / `author` / `bookUrl` / `coverUrl` | 对应 `search*Rule` |
| `ruleToc.chapterList` / `chapterName` / `chapterUrl` | 对应 `toc*Rule` |
| `ruleContent.content` | `contentRule` |

忽略：`loginUrl`、`jsLib`、`enabledCookieJar`、`concurrentRate`、`header`、`{{page}}` 分页、脚本字段。
理由：这些都会拉进脚本引擎或 Cookie 管理，前一版本已明确不做。

## 2. URL 归一化

- `{{key}}` / `{{searchKey}}` / `{key}` 统一为 `%s`
- 丢弃 `,{"method":"POST",...}` 配置尾巴
- 相对路径拼到 `baseUrl`，以 `/` 开头直接接

`normalizeSearchUrl` 是 public，单测直接拉它。

## 3. 表与种子

`sources` 表主键为 `url`（归一化后的 baseUrl），重复导入同一源会覆盖而不是重复。
首次启动若 `sources` 为空，自动写入演示书源。

数据库升到 v3（`books` / `chapters` / `sources`）。

## 4. 书源管理页

`SourceManagerActivity`：

- 列表：名称 / 域名 / 分组 / 搜索规则是否齐备
- 长按删除（带确认）
- 右上「导入」：弹框粘贴 JSON → 解析 → 写入 → Toast 报数量

## 5. 多书源并发搜索

```
enabled sources ──┬─ async search(sourceA) ─┐
                  ├─ async search(sourceB) ─┼─ flatten → distinctBy(title|author)
                  └─ async search(sourceC) ─┘
```

- 单源失败不拖死整体（`runCatching` 包在 `async` 内）
- 去重键为 `title|author`，保留先返回的那个源
- 状态栏显示「关键词 · N 个书源 · M 条结果」

## 6. 单测

`SourceJsonTest` 6 个用例：单对象 / 数组 / 缺 bookList 丢源 / 绝对 searchUrl 保留 / 非法 JSON / 占位符替换。
加上 `RuleParserTest` 8 个，CI 共执行 14 个用例。

## 7. 已知限制

- 不支持 POST 搜索与自定义 header，对部分站点（需要 token 的）无效
- 不支持 `{{page}}` 翻页，搜索结果只取第一页
- 不支持登录 / Cookie

这些都属于“导入即用但不保证覆盖全网”的取舍，后续可按需加 header 字段。
