# Legado Neo

Legado Neo 是基于 [Legado](https://github.com/LegadoTeam/legado) 的 Android 小说阅读器 UI 重构项目。保留上游成熟的书源规则能力，重做视觉系统、导航、页面布局、阅读器与弹层。

**现在是一个可编译、可安装的 Android 工程**，不再是只有文档和原型的仓库。

## 装 APK

1. 打开 [Actions](https://github.com/leey1994/legado-neo/actions)，选最新一条绿色的 `Android Debug APK`；
2. 页面底部 Artifacts 下载 `legado-neo-debug-<sha>`（保留 14 天）；
3. 解压得到 `app-debug.apk`，直接侧载安装。

每次 push 到 `main` 自动跑单测 → 构建 debug APK。构建失败会把日志回写到 `ci/last-build.log`，方便定位。

## 已实现

| 模块 | 状态 |
|---|---|
| 四个一级页面（书架 / 发现 / 订阅 / 我的） | 真页面，接 Room |
| 书架 | 分组 chips、3 列网格、进度条、长按移出书架 |
| 书籍详情 | 真封面、简介、目录、继续阅读、真实换源、整本缓存 |
| 阅读器 | 翻页、章内偏移恢复、目录、四套背景、字号/行距/字体/段距、TTS 朗读（可调语速） |
| 发现 | 按书源分组浏览，点击进搜索 |
| 订阅 | 追更看板（在读 / 未读 / 已读 三分） |
| 我的 | 阅读设置、背景切换、书源管理、清理正文缓存、版本信息 |
| 搜索 | 多书源并发、去重、加入书架（带目录 / 简介 / 封面） |
| 书源 | Legado JSON 导入（粘贴或填 URL）、长按删除、规则子集解析 |
| 数据 | Room 三表：books / chapters / sources |
| 图片 | Coil 加载真实封面，失败回落渐变占位 |

## 书源规则支持范围

支持选择器子集：

```
tag.a@text          class.list@tag.li@text       id.content@html
tag.a@href           tag.img@abs:src              .0 索引    attr(x)
```

多规则用 `@` 串联，末段取值：`text` / `ownText` / `html` / `href` / `src` / `abs:href` / `abs:src` / `attr(name)`。

**不支持**：`{{js}}` 脚本、`text.正则`、`&&` / `||` 多规则合并、登录态、POST 搜索、自定义 header。遇到这类书源会解析失败或抓空，不会崩溃。

## 工程结构

```
app/src/main/java/io/legado/neo/
├── data/            Room 实体、DAO、NeoApp
│   └── source/      规则解析、抓取引擎、JSON 导入
├── ui/
│   ├── shell/       四 Tab 外壳
│   ├── shelf/       书架
│   ├── detail/      详情
│   ├── reader/      阅读器、设置、主题
│   ├── search/      搜索
│   ├── discover/    发现
│   ├── subs/        订阅
│   ├── source/      书源管理
│   └── me/          我的
├── widget/          自绘封面、统一 OptionSheet
design-system/res/   颜色 / 字号 / 尺寸 / 主题 token
android/demo-source/ 内置演示书源静态页
docs/                设计文档 19–33
prototype/           交互原型
```

## 本地构建

```bash
./gradlew :app:assembleDebug
```

需要 JDK 17、Android SDK platform 34。本机如无法访问 Maven / Google 仓库，请直接依赖 CI 构建。

## 技术选型

- AGP 8.5.2 / Gradle 8.9 / Kotlin 2.0.20，minSdk 26 / compileSdk 34
- View + ViewBinding（不用 Compose：上游 97 个弹窗与阅读器翻页迁到 View 成本更低）
- Room（`fallbackToDestructiveMigration`，开发期升版清库）
- OkHttp + Jsoup 抓取，Gson 解析书源 JSON，Coil 载图

## 许可

上游 Legado 为 GPL-3.0。本项目作为衍生重构，遵守同样许可义务，保留适用版权与许可声明。
