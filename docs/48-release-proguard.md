# 48 · release 构建的前置

## 问题

`app/build.gradle.kts` 的 release 配置引用了 `proguard-rules.pro`，但这个文件一直没建。后果：

- debug 一切正常（不混淆）；
- 一旦打 release，Gradle 先报找不到文件；就算跳过，Room 实体被混淆后字段名与列名对不上，打开数据库直接崩。

## 保留规则

- `io.legado.neo.data.**` 与 `data.source.**` 整包保留（Room 实体、`BookSource`、`SourceEntity` 都靠反射/字段名）；
- `* extends RoomDatabase` 保留无参构造；
- OkHttp / Okio / Coil 的 `-dontwarn`，避免 R8 因可选依赖报错；
- 保留 `SourceFile,LineNumberTable`，崩溃栈能对应到行号。

## 还没做的

- release 签名：目前只产出 unsigned release，可安装需要 debug 或用 `apksigner` 自签；
- `isMinifyEnabled = true` 但没真正跑过一次 release 包，规则是推断出来的，第一次打 release 必须验证「装得上 + 能开库」。

这两件事要用户确定签名方案（自建 keystore 放 CI secrets，还是继续只发 debug）后再推。
