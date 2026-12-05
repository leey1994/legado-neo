# 第二轮源码核验记录

本轮定向读取上游 UI README、MainActivity、MainViewModel、主导航子目录清单、书籍 UI 目录、AndroidManifest、settings.gradle 与 app/build.gradle 相关片段。

核验结论：主导航为书架、发现、RSS、我的/配置；书架有 style1/style2；主界面承担启动隐私/更新/密码/崩溃日志/备份同步与后台更新调度；Manifest 注册媒体、编辑、管理等独立 Activity；MainViewModel 管理目录更新队列、并发任务、事件与缓存。

这属于定向核验，不代表已逐文件审阅 485 个 Kotlin 文件。后续需继续分类所有页面类、资源、弹窗调用点和业务依赖。