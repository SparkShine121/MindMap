# FKMindMap 设计规格文档

**版本：** v1.0
**日期：** 2026-04-29
**状态：** 已批准

---

## 1. 项目概述

**项目名称：** FKMindMap
**产品类型：** 移动端思维导图应用
**核心平台：** Android（手机 + 平板）
**存储格式：** JSON 文件（外部存储）

**目标用户：** 个人用户（本人自用）

**核心目标：**
- 解决 Xmind 在节点多时卡顿的问题
- 轻量、流畅的思维导图体验
- 支持导出 PNG/JPG/PDF

---

## 2. 技术方案

### 2.1 技术栈

| 类别 | 选择 |
|------|------|
| 语言 | Kotlin |
| UI 框架 | Jetpack Compose |
| 架构模式 | MVVM |
| 存储方案 | 外部存储（用户可直接访问） |
| 画布渲染 | Compose Canvas |
| 响应式布局 | WindowSizeClass |

### 2.2 项目结构

```
app/
├── data/
│   ├── model/
│   │   ├── MindMap.kt          # 导图数据模型
│   │   ├── Node.kt             # 节点数据模型
│   │   ├── Connection.kt       # 连线数据模型
│   │   └── Folder.kt           # 文件夹数据模型
│   ├── repository/
│   │   └── MindMapRepositoryImpl.kt
│   └── local/
│       └── JsonFileManager.kt  # JSON 文件读写
├── domain/
│   └── repository/
│       └── MindMapRepository.kt  # Repository 接口
├── ui/
│   ├── directory/
│   │   ├── DirectoryScreen.kt  # 目录页
│   │   └── DirectoryViewModel.kt
│   ├── detail/
│   │   ├── DetailScreen.kt     # 详情页
│   │   ├── DetailViewModel.kt
│   │   └── CanvasViewModel.kt  # 画布状态管理
│   ├── components/
│   │   ├── NodeCard.kt         # 节点卡片组件
│   │   ├── BubbleMenu.kt       # 气泡菜单
│   │   └── FABMenu.kt          # 悬浮按钮
│   └── theme/
│       ├── Theme.kt
│       └── Color.kt
├── MainActivity.kt
└── FKMindMapApp.kt
```

### 2.3 数据模型

```kotlin
data class MindMap(
    val id: String,
    val name: String,
    val nodes: List<Node>,
    val connections: List<Connection>,
    val createdAt: Long,
    val updatedAt: Long
)

data class Node(
    val id: Int,
    val text: String,
    val x: Float,
    val y: Float,
    val parentId: Int?,
    val children: List<Int>,
    val depth: Int,
    val remark: String? = null,
    val imagePath: String? = null,
    val isSummarized: Boolean = false,
    val isCenter: Boolean = false
)

data class Connection(
    val id: Int,
    val from: Int,
    val to: Int
)

data class Folder(
    val id: String,
    val name: String,
    val parentId: String? = null
)
```

---

## 3. 功能规格

### 3.1 导图目录页

| 功能 | 描述 | 优先级 |
|------|------|--------|
| 导图列表显示 | 列表展示当前目录下所有导图和文件夹 | P0 |
| 显示 APP 名称 | 左上角显示 "FKMindMap" | P0 |
| 新建思维导图 | 右上方按钮，点击创建并跳转详情页 | P0 |
| 新建文件夹 | 右上方按钮，创建新文件夹 | P0 |
| 长按操作菜单 | 长按弹出：移动/删除/重命名 | P0 |
| 文件夹嵌套 | 支持文件夹内再放文件夹 | P1 |

**目录页交互：**
- 点击导图 → 跳转到详情页
- 点击文件夹 → 进入文件夹（显示下一层内容）
- 长按 → 弹出操作菜单
- 新建按钮 → 弹出输入框

### 3.2 详情页

#### 3.2.1 导航栏

| 功能 | 描述 | 优先级 |
|------|------|--------|
| 返回目录页 | 左上角返回按钮 | P0 |
| 保存导图 | 保存按钮，写入本地 JSON 文件 | P0 |
| 导出导图 | 导出为 PNG/JPG 图片或 PDF | P0 |
| 连接节点 | 将选中节点与其他节点建立连线 | P0 |
| 概括节点 | 用花括号概括选中节点，尖端生成新节点 | P0 |

#### 3.2.2 画布

| 功能 | 描述 | 优先级 |
|------|------|--------|
| 中心节点 | 导图首次打开时自动创建 | P0 |
| 节点文字 | 内容上限 300 字，超出截断显示省略号 | P0 |
| 添加子节点 | 右下角悬浮按钮 | P0 |
| 添加同级节点 | 右下角悬浮按钮 | P0 |
| 树状自动布局 | 节点按树状算法自动排版 | P0 |
| 画布缩放 | 两指缩放画布 | P0 |
| 画布平移 | 单指拖拽平移画布 | P0 |
| 撤销/重做 | 最多支持 20 步 | P0 |

#### 3.2.3 节点操作

| 功能 | 描述 | 优先级 |
|------|------|--------|
| 单击选中节点 | 显示气泡框（复制/删除/剪切） | P0 |
| 节点连线 | 节点可与其他节点建立连线 | P0 |
| 概括节点 | 黑色边框花括号，尖端生成新节点 | P0 |
| 节点备注 | 双击查看完整备注内容 | P0 |
| 节点图片 | 支持相机/相册，缩略图显示在节点下方 | P0 |
| 拖拽移动 | 节点及所有下属节点整体移动 | P0 |
| 跨分支连线 | 支持跨分支节点之间的连线 | P0 |
| 单父节点限制 | 每个节点只能有一个父节点 | P0 |
| 层级深度限制 | 最多支持 50 层，超出提示 | P0 |
| 批量框选 | 双击画布空白处框选多个节点 | P2 |
| 空白处添加节点 | 单击画布空白处添加自由节点 | P2 |

### 3.3 导出功能

| 格式 | 描述 |
|------|------|
| PNG | 无损图片格式 |
| JPG | 压缩图片格式 |
| PDF | 适合打印和分享 |

---

## 4. UI/UX 规格

### 4.1 响应式布局

使用 Jetpack WindowSizeClass 检测屏幕宽度：

| 窗口宽度 | 分类 | 布局策略 |
|----------|------|----------|
| < 600dp | 手机 (Compact) | 单列布局 |
| 600-840dp | 平板竖屏 (Medium) | 分栏布局 |
| > 840dp | 平板横屏 (Expanded) | 双栏宽布局 |

**目录页响应式：**
- 手机：单列列表
- 平板：左侧文件夹树 + 右侧导图列表

**详情页响应式：**
- 手机：全屏画布
- 平板：分栏（目录在左，画布在右）

### 4.2 颜色规格

**分支颜色方案：**

| 分支序号 | 背景色 | 边框色 | 文字色 |
|----------|--------|--------|--------|
| 1 | #10b981 | #059669 | #ffffff |
| 2 | #8b5cf6 | #7c3aed | #ffffff |
| 3 | #f59e0b | #d97706 | #ffffff |
| 4 | #ef4444 | #dc2626 | #ffffff |
| 5 | #06b6d4 | #0891b2 | #ffffff |
| 6 | #ec4899 | #db2777 | #ffffff |
| 7 | #84cc16 | #65a30d | #ffffff |
| 8 | #3b82f6 | #2563eb | #ffffff |

**中心节点：** #3b82f6（蓝色）

### 4.3 节点尺寸

| 属性 | 值 |
|------|-----|
| 节点宽度 | 160dp |
| 节点高度 | 60dp |
| 水平间距 | 40dp |
| 垂直间距 | 55dp |

---

## 5. 异常处理

| 场景 | 处理方式 |
|------|----------|
| 节点深度超出 50 层 | 弹出提示"已达到最大层级限制（50层）" |
| 节点文字超过 300 字 | 截断显示省略号，双击查看完整内容 |
| 导出失败 | 显示错误提示，引导用户检查权限 |
| 撤销超出 20 步 | 撤销按钮置灰，提示"已无可撤销步骤" |
| 图片格式不正确 | 仅显示 jpg/jpeg/png 文件，提示"不支持的格式" |
| 数据文件损坏/丢失 | 提示"文件已损坏或不存在"，不闪退 |

---

## 6. 性能目标

| 指标 | 目标值 |
|------|--------|
| 帧率 | 100+ 节点时保持 60fps |
| 操作步骤 | 从想法到完成导图 ≤ 5 步 |
| 导出格式 | PNG/JPG + PDF |
| 层级深度 | ≥ 50 层 |

---

## 7. 文件结构

```
/
├── directory.html          # 目录页原型
├── detail.html            # 详情页原型
└── prd.html               # 产品需求文档
```

---

## 8. 验收标准

1. 目录页支持创建/删除/重命名导图和文件夹
2. 详情页画布支持节点增删改、连线、概括
3. 画布支持缩放、平移、拖拽操作
4. 支持导出 PNG/JPG/PDF
5. 手机平板自适应布局正常
6. 100+节点时帧率保持流畅
7. 撤销/重做功能正常
8. 数据持久化到外部存储
