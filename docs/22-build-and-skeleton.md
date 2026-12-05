# 22 · 工程骨架与构建方案

## 1. 已落地的文件

| 路径 | 说明 |
|---|---|
| `settings.gradle.kts` | 单模块 `:app`，仓库只开 google + mavenCentral |
| `build.gradle.kts` | 根构建，插件版本由 version catalog 统一下发 |
| `gradle/libs.versions.toml` | AGP 8.5.2 / Kotlin 2.0.20 / Room 2.6.1 / OkHttp 4.12 |
| `gradle.properties` | JVM 4G、并行、缓存 |
| `app/build.gradle.kts` | minSdk 26 / target 34 / viewBinding，**直接引用 `android/design-system/res`** |
| `android/design-system/res/` | 颜色、尺寸、字体、主题、弹层形状 |

关键点：`sourceSets.main.res.srcDirs` 把 `../android/design-system/res` 挂进资源集，因此设计系统不需要复制两份，改 token 即全局生效。

## 2. 为什么是 minSdk 26

- 26 起支持 `adaptive icon` 与 `notification channel`，读器通知栏控制无需兼容分支。
- 与上游 Legado 的 `minSdk 26` 对齐，后续搬运书源、规则、数据库迁移代码时不用改兼容层。
- Android 8.0 以下设备在阅读类用户中占比已低于 1.5%。

## 3. 依赖取舍

保留：Room（书架、章节、阅读进度）、OkHttp（书源请求）、Jsoup（HTML 解析）、Coil（封面）。
暂不引入：Hilt（构造器手写注入足够）、Paging 3（书架一次性加载，无需分页）、Compose（见下）。

### Compose 还是 View

现在两条路都保留：设计 token 是资源层面的，两种技术栈都能用。

| 维度 | View 体系 | Compose |
|---|---|---|
| 阅读器翻页 | 自绘 View + 手势，成熟 | 需自写布局与动画，风险高 |
| 97 个上游弹窗迁移 | 直接改造成 BottomSheet | 需全部重写 |
| 增量迁移成本 | 低（页面级替换） | 高（需双栈共存） |

**结论：先 View + ViewBinding 走完四个 Tab 与阅读器，后续新页面再评估 Compose。**

## 4. 包结构

```
io.legado.neo/
├─ ui/
│  ├─ shell/        MainActivity、底部导航
│  ├─ shelf/        书架（网格/列表/筛选/长按）
│  ├─ discover/     发现与搜索
│  ├─ subs/         订阅
│  ├─ me/           我的
│  ├─ detail/       书籍详情
│  └─ reader/       ReaderShell、目录、阅读设置
├─ widget/          BookCoverView、NeoSeekBar、OptionSheet
├─ data/            Room 实体、DAO、仓储
├─ source/          书源引擎、规则解析
└─ util/            文本处理、日志
```

## 5. 构建现状与阻塞

当前机器：无 `ANDROID_HOME`、无 Android SDK、仅 JDK 11。**本机无法产出 APK。**

可行路径：

1. 在具备 Android SDK 34 + JDK 17 的环境执行 `./gradlew :app:assembleDebug`（推荐）。
2. 用 GitHub Actions 跑构建，产物走 Artifacts（需补 `.github/workflows/build.yml`）。
3. 本地装 `cmdline-tools` + `sdkmanager` 后重试（需下载约 1.2GB，且需 JDK 17）。

下一步待确认：是否在本仓库补 CI 构建工作流。

## 6. 验收清单

- [x] 资源 XML 合法（colors / dimens / type / themes / drawable 均已通过解析）
- [x] Token 与原型 CSS 一一对应（见 docs/21 第 2、3、4 节）
- [x] 深色模式只覆盖颜色
- [ ] `./gradlew assembleDebug` 跑通（需 Android SDK 环境）
- [ ] 首个页面（书架）接入设计系统并出图
