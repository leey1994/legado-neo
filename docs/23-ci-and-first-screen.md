# 23 · CI 构建与首屏落地

## 1. CI 流水线

`.github/workflows/android-debug.yml`，push 到 `main` 自动跑，产出 `legado-neo-debug-<sha>.apk`。

| 步骤 | 做法 |
|---|---|
| JDK | `actions/setup-java@v4`，temurin 17 |
| Gradle | 直接 curl 下载 8.9 包并解到 `/opt`，不依第三方 action |
| Android SDK | 用 runner 预装的 `/usr/local/lib/android/sdk`（已含 platform 34） |
| 构建 | `gradle :app:assembleDebug --no-daemon --stacktrace`，输出 tee 到 `build.log` |
| 产物 | `actions/upload-artifact@v4`，保留 14 天 |
| 失败处理 | 自动把日志尾部 600 行提交到 `ci/last-build.log`，无登录环境也能定位 |

### 为何弃用 setup-android / setup-gradle

首轮两次构建在**准备阶段**就挂了，日志完全看不到。换成纯 shell 后所有错误统一进 `build.log`，一次定位到真因：`android:windowDimAmount` 不是合法 attr（应为 `android:backgroundDimAmount`）。

## 2. 首屏实现

| 文件 | 作用 |
|---|---|
| `ui/shell/MainActivity.kt` | 四 Tab 壳，add + show/hide，保留各 Tab 状态 |
| `ui/shelf/ShelfFragment.kt` | 书架：分组 chips、网格、空态、长按菜单 |
| `ui/shelf/BookAdapter.kt` | 3 列网格适配器 |
| `ui/shelf/Book.kt` | 示例数据（接 Room 后删除） |
| `widget/BookCoverView.kt` | 自绘封面：渐变 + 书脊 + 内描边 + 三行书名 |
| `widget/OptionSheet.kt` | 代码构建的底部选项弹层，替代上游 97 个 Dialog |
| `ui/PlaceholderFragment.kt` | 未迁移 Tab 占位，保证导航不断 |

### 已完成行为

- 四个 Tab 切换，重选书架回到顶部
- 分组 chip 筛选（全部 / 悬疑 / 科幻 / 玄幻 / 志怪 / 已完成）
- 封面按 3:4.15 等比自适应，书名最多三行，超出加省略
- 点击书籍 → Toast；长按 → OptionSheet（含危险项）
- 书架无数据时切换为空态

## 3. 验证结果

- GitHub Actions run #7：**success**，`assembleDebug` 通过，APK 已上传
- 资源链接错误 1 个，已修复（见上）
- 本地环境仍无法构建（Java 出网被拦，无法拉取 Maven 依赖），已确认只能以 CI 为唯一构建通道

## 4. 已知缺口

- 封面尚无真实图片通道，只有渐变 + 文字
- 长按菜单动作全部为 Toast 占位
- 详情页 / 阅读器尚未接入，点击书籍不进阅读
- 没有应用图标，安装后为默认机器人图标
- 未接 Room、未接书源引擎

## 5. 下一步

1. 详情页：hero + 简介 + 目录前 4 章 + 继续阅读
2. ReaderShell：三段点击区、控制层、目录抽屉、阅读设置 Sheet
3. 应用图标与启动页
4. Room 接入，把 SampleBooks 换成真实数据
