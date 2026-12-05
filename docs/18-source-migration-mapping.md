# 上游 UI 到 Neo 迁移映射（第一批）

| 上游实现 | Neo 页面/模块 | 迁移策略 |
|---|---|---|
| MainActivity / activity_main.xml | AppShell / BottomNavigation | 保留启动副作用、ViewPager 状态与返回语义，替换视觉结构 |
| BookshelfFragment1 | SHELF-001 分组书架 | 迁移分组、选中位置、组级设置语义 |
| BookshelfFragment2 | SHELF-001 现代书架 | 迁移网格/列表、滚动恢复、横滑、刷新、快速滚动 |
| MainViewModel | ShelfCoordinator | 原样复用任务调度边界，UI 仅订阅状态/发命令 |
| ExploreFragment | DISC-001 | 保留搜索、group: 查询、分组菜单、滚动状态与 DB Flow |
| RssFragment | RSS-001 | 保留订阅源 Flow、搜索/分组、登录/编辑/置顶/阅读记录等动作 |
| MyFragment / MyPreferenceFragment | ME-001 | 保留全部 Preference key、默认值、自定义显示规则与服务状态 |

## 实施约束
- 禁止先删旧 Fragment 或旧 XML 再补功能。
- 以业务行为测试作为迁移护栏。
- UI 状态转换不得在主线程执行 IO。
- 数据流遵守 lifecycle-aware collect。
- 旧设置键必须可读取；必要时提供兼容层，不做未经确认的 key 改名。
- 分阶段保留旧实现可回退。