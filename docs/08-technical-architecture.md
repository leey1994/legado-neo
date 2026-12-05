# 技术架构建议

先审计耦合，再选择最小风险的 UI 替换路径；不预设必须迁移 Jetpack Compose。

## 建议分层
- Domain/Data：复用原有实体、仓库、解析器和服务。
- Presentation：新页面与状态模型。
- Design System：颜色、排版、间距、形状、图标和组件。
- Navigation：统一路由与返回行为。
- Dialog Host：统一 Dialog、BottomSheet、全屏 Modal。
- Reader Shell：独立管理沉浸式窗口、主题、手势和控制层。

## 迁移策略
1. 新旧 UI 并存，引入 Token 与基础组件。
2. 低风险页面试点，验证主题、导航和状态管理。
3. 重做主导航和书架，保持业务回退。
4. 重做发现、订阅、详情和管理工具。
5. 阅读器/漫画/音频作为专项，进行手势和设备回归。
6. 清理旧资源前完成引用检查。

ADR 待定：UI 技术选型、导航与深链、弹窗宿主、ViewModel/Flow 状态管理。