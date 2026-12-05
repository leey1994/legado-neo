# 35 · 动态分组与虚拟目录

两个都是“数据一多就露馅”的地方。

## 分组 chips

之前分组固定写死「悬疑 / 科幻 / 玄幻 / 志怪 / 完结」，与真实 `books.groupName` 无关；导入一本“未分组”的书就点不出来。

现在：

- chips 由 `books.groupName` 去重 + 排序生成，首个恒为「全部」；
- 书目变化时比对 `renderedGroups`，只有分组集合变了才重建，避免每次 Flow 发射都重绘；
- 选中态由 `syncChips()` 手动对齐（`ChipGroup.singleSelection` 负责互斥，点击回调只管筛选）；
- 删除某本书导致分组消失时，`currentGroup` 落到空列表，计数区显示 `0 本`，不崩。

## 目录弹层

旧实现用 `OptionSheet`——把全部章节一次性 `addView` 进 `LinearLayout`。100 章勉强能开，500 章主线程直接卡住，上千章 ANR。

`TocSheet` 换成 `RecyclerView` + `LinearLayoutManager`：

- 只创建可见 item，上千章也只渲染十几行；
- 打开后 `scrollToPosition(current)` 直接定位在读章；
- 顶部加章节搜索框，输入即过滤（只保留 `index → title` 的映射，过滤后仍能正确跳章）；
- 当前章显示「在读」标签并使用主色，其余 82% 不透明度；
- 高度固定 66% 屏高，`STATE_EXPANDED` 直接展开，不出现半屏收起再弹跳。

## 入口

阅读器顶栏与底栏的「目录」都走 `TocSheet`；详情页目录区只展示前四章，点章节标题右侧的「共 N 章」可打开完整目录（后续接入）。

## 边界

目录仍随 `chapters` 一次性从 Room 读全表（只取 title 与 index 两列更省，但不是本轮瓶颈）；搜索为 `contains` 匹配，不支持拼音/部首。
