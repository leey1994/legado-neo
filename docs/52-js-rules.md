# 52 · @js: 与 {{ }} 规则支持

## 为什么接 JS

那份 854 源订阅里，`searchUrl` / 封面 / 正文 / 发现地址大量使用 `@js:` 与 `{{...}}`（如 `{{cookie.getCookie('https://x.com')}}`）。只靠 CSS / JSON 路径，这类源永远搜不出东西。现在引入 **Rhino**（`org.mozilla:rhino:1.7.14`，约 1.2MB）做解释执行。

## 能力边界

规则里两种位置都支持：

1. 整条规则就是脚本：`@js:result.replace(/\s/g,'')`
2. 作为最后一层变换：`class.book-list@tag.a@text@js:result.trim()`（前缀规则取到的值会放进 `result`）
3. `{{表达式}}` 插值：`searchUrl` 里的 `{{page}}`、`{{key}}`，以及 `{{cookie.getCookie('...')}}`

注入的变量：`result`（上一段结果）、`key`、`page`、`baseUrl`、`book`（书名/作者）、`source`（bookSourceName / bookSourceUrl）。

`java` 桥只给了常用函数：`ajax/get/post`、`base64Encode/base64Decode`、`md5Encode`、`timeFormat`、`htmlFormat`、`urlEncode`、`log`。调用不存在的函数会报错 → 规则降级为空串（不会崩 App）。

## 必须注意的两点

- **不能开字节码优化**：Android 上 Rhino 必须 `optimizationLevel = -1`，否则运行时崩。
- **不是完整 Legado 沙箱**：`source.getKey()`、`book.getVariable()`、`result.getElements()`、`@put/@get` 变量、CookieJar 持久化仍未实现。靠这些的书源仍然会空结果，但不会再报「导入失败」。

## 性能

每条 `@js` 规则都新建一个 `Context` + `initStandardObjects`，单次开销在毫秒级；阅读一章最多几条规则，可接受。若后续发现卡顿，再改成线程内复用 scope。

## 包体

Rhino 让 release APK 大约增大 1MB（R8 后可能只保留用到的部分）。
