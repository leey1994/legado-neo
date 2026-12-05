# 设计系统 Draft 0.1

## 设计语言
参考酷安手机版的信息密度、清晰层级、轻量卡片和直接反馈，形成 Legado 自己的视觉资产。

## 画布
基准 393 × 852 dp；验证 360dp、412/432dp、横屏、字体放大与 WindowInsets。

## 初始 Token
| Token | 值 | 用途 |
|---|---:|---|
| spacing-1 | 4dp | 微间距 |
| spacing-2 | 8dp | 紧凑间距 |
| spacing-3 | 12dp | 卡片内部 |
| spacing-4 | 16dp | 页面边距 |
| spacing-5 | 20dp | 分组间距 |
| radius-sm | 8dp | 小控件 |
| radius-md | 12dp | 输入框/按钮 |
| radius-lg | 16dp | 卡片 |
| radius-xl | 22dp | 大面板 |
| control-min | 48dp | 触控目标 |
| motion-fast | 150ms | 微交互 |
| motion-standard | 220ms | 页面/面板过渡 |

## 色彩方向
浅色采用中性浅灰画布、白色表面、深灰正文和绿色强调；深色采用深灰层级而非纯黑。状态不能只靠颜色传达。具体色值需对比度与品牌审查后定稿。

## 组件
AppBar、BottomNavigation、SearchBar、BookCard、BookRow、SectionHeader、FilterChip、PrimaryButton、TextField、Switch、Checkbox、RadioRow、Slider、Progress、EmptyState、ErrorState、LoadingState、Snackbar、Dialog、ModalBottomSheet、FullScreenEditor、ContextMenu。

所有组件支持浅/深色、无障碍焦点与减少动态效果；颜色、字号、间距统一使用 Token。阅读器正文主题与应用 UI 主题解耦。