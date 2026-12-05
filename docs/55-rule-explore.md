# 55 · ruleExplore 入库

## 改动

- `BookSource` / `SourceEntity` 新增 5 个字段：`exploreListRule`、`exploreNameRule`、`exploreAuthorRule`、`exploreUrlRule`、`exploreCoverRule`，对应 Legado 的 `ruleExplore.{bookList,name,author,bookUrl,coverUrl}`；
- `SourceJson` 从 `ruleExplore` 映射，导入时随书源一起落库；
- `SourceEngine.explore()` 先用发现规则，**逐字段回退**到搜索规则（源里只有 `bookList` 而没写 `name` 时仍能用）；
- DB 升到 **v9**（仍销毁式迁移）。

## 为什么逐字段回退

真实书源的 `ruleExplore` 往往只写 `bookList` + `bookUrl`，书名作者直接复用搜索的。整块替换会让这些源从“能浏览”变成“不能”，逐字段 `ifEmpty` 更接近 Legado 的实际行为。

## 测试

`SourceJsonExploreTest` 覆盖：只有 discovering 的源不再被丢弃、5 个发现规则字段映射正确、空壳源被计入 `dropped`、`normalizeSearchUrl` 占位符替换。
