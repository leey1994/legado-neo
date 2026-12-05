# android/ · 设计系统与工程骨架

本目录存放可直接拖入 Android Studio 的**设计系统资源**与**工程配置草案**，不是完整 App 源码。

## 目录

```
android/
└─ design-system/
   └─ res/
      ├─ values/{colors,dimens,type,themes}.xml
      ├─ values-night/{colors,themes}.xml
      └─ drawable/{bg_sheet,bg_chip,bg_pill}.xml
```

## 落地方式

1. 新建 app 模块，将 `design-system/res/` 下内容合并到 `app/src/main/res/`（保持同名覆盖）。
2. `AndroidManifest.xml` 的 `application` 上设置 `android:theme="@style/Theme.Neo"`。
3. 任何页面布局只引用 `@dimen/space_*`、`@color/neo_*`、`@style/Neo.Text.*`，不写裸值。
4. 弹层统一继承 `Theme.Neo.BottomSheet`，不再新建 Dialog 布局。

## 约束

- 颜色、尺寸、字号只有本目录一份来源；发现散落字面量请直接改掉。
- 深色模式只改颜色，不改布局层级。
- 阅读器主题（纸白/米黄/护眼/夜间）由运行时下发，不使用 `values-night`。

完整设计说明见 [`docs/21-design-system.md`](../docs/21-design-system.md)。

## 构建现状

当前机器无 Android SDK、JDK 为 11，无法本地产出 APK。资源文件均已通过 XML 合法性校验，可直接在具备 Android SDK 34+ / JDK 17 的环境中编译。
