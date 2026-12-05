# 源码审计基线

## 审计范围
上游仓库：https://github.com/LegadoTeam/legado 。本轮为定向审计，不代表已逐文件审阅 UI 目录全部 Kotlin 文件。

## 已核验事实
- Android 原生工程，主要使用 Kotlin。
- settings.gradle 包含 :app、:modules:book、:modules:rhino。
- MainActivity 使用 VMBaseActivity、ViewBinding、ViewModel、Fragment、ViewPager 与 Material BottomNavigationView。
- 主导航为书架、发现、RSS 订阅、我的/配置；书架存在 style1/style2 两套 Fragment。
- 主界面启动流程涉及隐私协议、版本更新、本地密码、崩溃日志、备份同步、书源订阅更新和书籍目录自动更新。
- MainViewModel 管理书架目录更新队列、并发任务、进度事件与缓存章节等业务协调。
- Manifest 注册阅读器、漫画、音频、视频、书源管理/编辑、订阅管理/编辑、自动任务、目录、导入等 Activity。

## 设计影响
1. 新导航必须覆盖 tab 重选、返回栈、书架内部返回和启动任务。
2. 书架需兼容两种布局、分组、批量管理和刷新队列。
3. RSS 是完整内容域，不只是一个导航图标。
4. 阅读、漫画、音频、视频需专项设计。
5. 书源/JS/规则编辑器需处理键盘、旋转和状态恢复。
6. 新 UI 消费业务状态并发起命令，不复制后台任务调度逻辑。

## 尚待审计
完整页面类分类、布局/菜单/主题资源、所有弹窗调用点、数据库/解析/网络/下载依赖方向、阅读器与媒体专项行为、深链与导入入口。