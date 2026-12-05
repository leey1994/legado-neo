# 53 · 变量表与发现地址

## `@put` / `@get`

不少书源要“先登录 / 先取 token 再搜”，写法是：

- `searchUrl` 里 `@put:{token:"@js:..."}` 把值存起来
- 后面规则里 `{{@get:{token}}}` 或 `@get:{token}` 读出来

现在 `RuleParser.value()` 开头就处理这两个前缀：`@put` 把右值当规则求值后存进 `VarStore`，返回空串；`@get` 直接取。变量按 **书源隔离**（key = `sourceUrl#name`），避免 A 站 token 被 B 站读到。

限制：内存级，进程重启就清空；不支持跨章节持久化。对“一次性 token”类源够用，对“登录后续期”类源不够。

## `exploreUrl` 入库

`SourceJson` 以前会把“只有发现地址、没有搜索列表”的源整条丢弃（那份 854 源合集里占比不小）。现在：

- `BookSource` 加了 `exploreUrl` 字段，`exploreEntries()` 把 `分组::url` 换行格式拆成入口列表；
- `SourceEntity` 加列，DB 升到 **v8**（仍 `fallbackToDestructiveMigration`，升级会清库，个人自用可接受）；
- 导入时“有搜索列表 **或** 有发现地址”即入库，只剩空壳的才跳过。

发现页的浏览逻辑下一步接（要用 `ruleExplore` 或回退搜索规则解析列表）。
