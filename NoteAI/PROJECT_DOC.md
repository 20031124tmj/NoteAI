# NoteAI 智能笔记应用 — 项目技术文档

---

## 一、项目概述

**项目名称**：NoteAI（智能笔记）
**包名**：`com.noteai.app`
**最低 SDK**：26（Android 8.0）
**目标 SDK**：34（Android 14）
**开发语言**：Kotlin
**构建工具**：Gradle 8.9 + AGP 8.7.3 + KSP
**架构模式**：MVVM（Model-View-ViewModel）

### 功能清单

| 功能 | 说明 |
|------|------|
| 笔记 CRUD | 新增、编辑、删除笔记（标题+内容） |
| 软删除 | 笔记标记为已删除而非物理删除 |
| 批量管理 | 长按进入多选模式，支持批量删除 |
| 标签系统 | 多标签支持，标签可创建/编辑/删除 |
| 标签筛选 | 按标签过滤笔记列表 |
| 全文搜索 | 按标题/内容搜索笔记，按名称搜索标签 |
| 数据持久化 | Room + SQLite 本地存储 |

---

## 二、架构设计

### 2.1 整体架构图

```
┌─────────────────────────────────────────────────────┐
│                    UI Layer                          │
│  ┌──────────┐  ┌──────────┐  ┌──────────┐          │
│  │ Fragment  │  │ Fragment  │  │ Fragment  │          │
│  │ (View)    │  │ (View)    │  │ (View)    │          │
│  └─────┬─────┘  └─────┬─────┘  └─────┬─────┘          │
│        │              │              │               │
│  ┌─────▼─────┐  ┌─────▼─────┐  ┌─────▼─────┐          │
│  │ ViewModel  │  │ ViewModel  │  │ ViewModel  │          │
│  │            │  │            │  │            │          │
│  └─────┬─────┘  └─────┬─────┘  └─────┬─────┘          │
├────────┼───────────────┼───────────────┼───────────────┤
│        │          Repository Layer     │               │
│  ┌─────▼───────────────▼───────────────▼─────┐        │
│  │           NoteRepository / TagRepository   │        │
│  └─────┬───────────────┬───────────────┬─────┘        │
├────────┼───────────────┼───────────────┼───────────────┤
│        │           Data Layer          │               │
│  ┌─────▼─────┐  ┌─────▼─────┐  ┌─────▼─────┐          │
│  │  NoteDao   │  │  TagDao    │  │ CrossRef  │          │
│  └─────┬─────┘  └─────┬─────┘  └─────┬─────┘          │
│  ┌─────▼───────────────▼───────────────▼─────┐        │
│  │              Room Database (SQLite)         │        │
│  └───────────────────────────────────────────┘        │
└─────────────────────────────────────────────────────┘
```

### 2.2 MVVM 分层说明

| 层级 | 职责 | 本项目实现 |
|------|------|-----------|
| **View** | UI 展示、用户交互 | Fragment + XML 布局 + Adapter |
| **ViewModel** | 持有 UI 状态、处理业务逻辑 | `NoteViewModel` / `NoteEditViewModel` / `TagViewModel` / `SearchViewModel` |
| **Model** | 数据模型与数据访问 | Repository + Room DAO + Entity |

**数据流向**：`View → ViewModel → Repository → DAO → SQLite`，数据回调通过 `StateFlow` 从下往上推送。

### 2.3 为什么选择 MVVM

1. **生命周期安全**：ViewModel 不受 Activity/Fragment 重建影响，配置变更（如旋转屏幕）时数据不丢失
2. **解耦**：View 只观察 ViewModel 的状态，不直接访问数据层
3. **可测试**：ViewModel 和 Repository 可独立进行单元测试
4. **单一职责**：每层只做自己的事情，代码清晰易维护

---

## 三、技术栈详解

### 3.1 Kotlin 协程 (Coroutines)

**用途**：替代回调地狱，简化异步操作（数据库读写、网络请求等）

**核心概念**：

| 概念 | 说明 | 本项目使用场景 |
|------|------|---------------|
| `suspend` | 挂起函数，可在协程中暂停和恢复 | DAO 中的所有写操作（insert/update/delete） |
| `viewModelScope` | ViewModel 专属协程作用域，ViewModel 销毁时自动取消 | ViewModel 中所有异步操作 |
| `Flow` | 冷流，数据生产者，只有收集时才发射 | DAO 返回的查询结果流 |
| `StateFlow` | 热流，始终有值，适合做 UI 状态持有 | ViewModel 暴露给 Fragment 的状态 |
| `collect` | 终端操作符，收集 Flow 发射的值 | Fragment 中观察 ViewModel 状态 |

**代码示例**（ViewModel 中使用协程）：

```kotlin
fun loadAllNotes() {
    viewModelScope.launch {                          // 在 ViewModel 作用域启动协程
        noteRepository.getAllNotes().collect {       // 收集 Flow
            _notes.value = it                        // 更新 StateFlow
        }
    }
}
```

**代码示例**（DAO 中使用挂起函数和 Flow）：

```kotlin
@Query("SELECT * FROM notes WHERE is_deleted = 0 ORDER BY updated_at DESC")
fun getAllNotes(): Flow<List<NoteEntity>>             // 返回 Flow，数据变化时自动推送

@Insert
suspend fun insertNote(note: NoteEntity): Long       // 挂起函数，在 IO 线程执行
```

### 3.2 Room 数据库

**用途**：SQLite 的 ORM 封装，提供编译时 SQL 检查、类型安全的数据库访问

**核心组件**：

| 组件 | 说明 | 本项目实现 |
|------|------|-----------|
| `@Database` | 数据库入口，注册所有 Entity | `NoteDatabase` |
| `@Entity` | 表结构定义 | `NoteEntity` / `TagEntity` / `NoteTagCrossRef` |
| `@Dao` | 数据访问对象，定义 SQL 操作 | `NoteDao` / `TagDao` |
| `@PrimaryKey` | 主键 | `id` 字段，自增 |
| `@ColumnInfo` | 列别名 | `created_at` / `updated_at` / `is_deleted` |
| `@ForeignKey` | 外键约束 | `NoteTagCrossRef` 引用 Note 和 Tag |
| `@Index` | 索引 | `note_id` / `tag_id` 上的索引 |

**数据库表结构**：

```
┌──────────────────────────────┐
│           notes              │
├──────────────────────────────┤
│ id (PK, AUTO)    INTEGER     │
│ title            TEXT        │
│ content          TEXT        │
│ created_at       INTEGER     │
│ updated_at       INTEGER     │
│ is_deleted       INTEGER     │
└──────────────────────────────┘

┌──────────────────────────────┐
│            tags              │
├──────────────────────────────┤
│ id (PK, AUTO)    INTEGER     │
│ name             TEXT        │
│ color            TEXT        │
│ created_at       INTEGER     │
└──────────────────────────────┘

┌──────────────────────────────┐
│      note_tag_cross_ref      │
├──────────────────────────────┤
│ note_id (PK, FK)  INTEGER   │
│ tag_id  (PK, FK)  INTEGER   │
│                              │
│ INDEX: note_id, tag_id       │
│ ON DELETE: CASCADE           │
└──────────────────────────────┘
```

**多对多关系设计**：

笔记和标签是多对多关系——一条笔记可以有多个标签，一个标签可以属于多条笔记。通过中间表 `note_tag_cross_ref` 实现：

```kotlin
@Entity(
    tableName = "note_tag_cross_ref",
    primaryKeys = ["note_id", "tag_id"],       // 联合主键
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["note_id"],
            onDelete = ForeignKey.CASCADE       // 级联删除：笔记删除时自动清理关联
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.CASCADE       // 级联删除：标签删除时自动清理关联
        )
    ],
    indices = [Index("tag_id"), Index("note_id")]  // 外键列必须建索引
)
```

**软删除设计**：

```kotlin
@Query("UPDATE notes SET is_deleted = 1, updated_at = :updatedAt WHERE id = :id")
suspend fun softDeleteNote(id: Long, updatedAt: Long = System.currentTimeMillis())
```

笔记不是物理删除，而是将 `is_deleted` 标记为 1。所有查询都带 `WHERE is_deleted = 0` 过滤条件。好处：
- 误删可恢复
- 数据可做统计分析
- 批量删除时用物理删除 `deleteNotesByIds`，跳过回收站

**Room 单例模式**：

```kotlin
companion object {
    @Volatile                                    // 保证多线程可见性
    private var INSTANCE: NoteDatabase? = null

    fun getInstance(context: Context): NoteDatabase {
        return INSTANCE ?: synchronized(this) {  // 双重检查锁
            val instance = Room.databaseBuilder(...)
                .fallbackToDestructiveMigration()  // 版本升级时重建（开发阶段）
                .build()
            INSTANCE = instance
            instance
        }
    }
}
```

**`fallbackToDestructiveMigration()` 说明**：当数据库版本号变化但未提供 Migration 时，Room 会销毁旧数据库并重建。开发阶段方便迭代，生产环境应改用 `Migration` 策略保留用户数据。

### 3.3 Navigation Component

**用途**：管理 Fragment 导航、回退栈、Fragment 间参数传递

**核心概念**：

| 概念 | 说明 |
|------|------|
| `NavHostFragment` | Fragment 容器，承载所有 Fragment 切换 |
| `NavController` | 导航控制器，执行 navigate/navigateUp 操作 |
| `nav_graph.xml` | 导航图，定义所有 Fragment 和跳转关系 |
| `BottomNavigationView` | 底部导航栏，与 NavController 绑定 |

**导航图结构**：

```
nav_graph (startDestination: navigation_notes)
├── navigation_notes     → NoteListFragment    （笔记列表）
├── navigation_note_edit → NoteEditFragment     （笔记编辑）
├── navigation_tags      → TagManageFragment    （标签管理）
└── navigation_search    → SearchFragment       （搜索）
```

**Fragment 间传参**：

本项目使用 `Bundle` 手动传参，而非 Safe Args 插件（避免引入额外插件复杂度）：

```kotlin
// 发送方
val bundle = Bundle().apply { putLong("noteId", note.id) }
findNavController().navigate(R.id.navigation_note_edit, bundle)

// 接收方
val noteId = arguments?.getLong("noteId", 0L) ?: 0L
```

**ActionBar 与 Navigation 集成**：

```kotlin
val appBarConfiguration = AppBarConfiguration(
    setOf(R.id.navigation_notes, R.id.navigation_tags, R.id.navigation_search)
    // 这三个 Fragment 是顶层目标，不显示返回箭头
)
setupActionBarWithNavController(navController, appBarConfiguration)
```

### 3.4 ViewBinding

**用途**：类型安全地访问 XML 布局中的 View，替代 `findViewById`

**启用方式**：

```kotlin
// build.gradle.kts
buildFeatures {
    viewBinding = true
}
```

**使用模式**（Fragment 中防止内存泄漏）：

```kotlin
private var _binding: FragmentNoteListBinding? = null
private val binding get() = _binding!!       // 非空断言，仅在 onCreateView 到 onDestroyView 之间安全

override fun onCreateView(...): View {
    _binding = FragmentNoteListBinding.inflate(inflater, container, false)
    return binding.root
}

override fun onDestroyView() {
    super.onDestroyView()
    _binding = null                          // 清除引用，防止内存泄漏
}
```

**为什么 `_binding` 可空？** Fragment 的 View 生命周期与 Fragment 本身不同。Fragment 可能存活但 View 已被销毁（如回退栈中的 Fragment），所以必须在 `onDestroyView` 中置空。

### 3.5 StateFlow 与响应式编程

**用途**：在 ViewModel 中持有 UI 状态，Fragment 自动观察变化并更新 UI

**StateFlow vs LiveData**：

| 特性 | StateFlow | LiveData |
|------|-----------|----------|
| 初始值 | 必须提供 | 可选 |
| 线程安全 | 是 | 否（主线程更新） |
| 协程支持 | 原生 | 需要 liveData {} 构建器 |
| 重复值过滤 | 默认过滤相同值 | 不过滤 |
| 背压支持 | 有 | 无 |

**本项目选择 StateFlow 的原因**：与 Room 返回的 `Flow` 天然兼容，无需转换；配合 `repeatOnLifecycle` 使用更安全。

**ViewModel 暴露状态的模式**：

```kotlin
// 内部可变（private）
private val _notes = MutableStateFlow<List<Note>>(emptyList())
// 外部只读（public）
val notes: StateFlow<List<Note>> = _notes.asStateFlow()
```

**Fragment 中安全收集 Flow**：

```kotlin
viewLifecycleOwner.lifecycleScope.launch {
    viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
        // 仅在 Fragment 可见时收集，避免后台浪费资源
        launch {
            viewModel.notes.collect { notes ->
                noteAdapter.submitList(notes)
            }
        }
        launch {
            viewModel.isMultiSelectMode.collect { ... }
        }
    }
}
```

**`repeatOnLifecycle(STARTED)` 的意义**：Fragment 在 `STARTED` 状态时收集 Flow，在 `STOPPED` 时自动停止。这避免了：
- 后台收集浪费 CPU
- Activity 在后台时更新 UI 导致崩溃
- 重复收集导致数据重复处理

### 3.6 RecyclerView + ListAdapter + DiffUtil

**用途**：高效展示列表数据，只刷新变化的项

**ListAdapter vs RecyclerView.Adapter**：

| 特性 | ListAdapter | 普通 Adapter |
|------|------------|-------------|
| 数据更新 | `submitList()` 自动 Diff | 手动调用 `notifyDataSetChanged()` |
| 动画 | 自动计算插入/删除/移动动画 | 需手动实现 |
| 性能 | O(N) Diff 算法 | 全量刷新 O(N²) |

**DiffUtil 实现**：

```kotlin
class NoteDiffCallback : DiffUtil.ItemCallback<Note>() {
    override fun areItemsTheSame(oldItem: Note, newItem: Note): Boolean {
        return oldItem.id == newItem.id           // 判断是否是同一条数据
    }
    override fun areContentsTheSame(oldItem: Note, newItem: Note): Boolean {
        return oldItem == newItem                 // 判断内容是否相同（依赖 data class 的 equals）
    }
}
```

**多选状态管理**：

```kotlin
private var selectedIds: Set<Long> = emptySet()

fun setSelectedIds(ids: Set<Long>) {
    selectedIds = ids
    notifyDataSetChanged()     // 多选状态变化需要全量刷新（CheckBox 状态）
}
```

> 注意：多选状态不适合用 DiffUtil 增量更新，因为选中状态不在 Note 数据模型中，而是 UI 状态。这里用 `notifyDataSetChanged()` 是合理的权衡。

### 3.7 Material Design 组件

本项目使用的 Material 组件：

| 组件 | 用途 | 所在位置 |
|------|------|---------|
| `MaterialToolbar` | 顶部工具栏 | MainActivity / NoteEditFragment |
| `BottomNavigationView` | 底部导航 | MainActivity |
| `FloatingActionButton` | 新建按钮 | NoteListFragment / TagManageFragment |
| `MaterialCardView` | 列表项卡片 | item_note.xml / item_tag.xml |
| `MaterialButton` | 操作按钮 | 多选底栏 / Dialog |
| `TextInputLayout` | 输入框容器 | NoteEditFragment / SearchFragment |
| `MaterialAlertDialogBuilder` | 确认对话框 | 删除确认 / 标签编辑 |

**Theme 设计**：

```xml
<style name="Theme.NoteAI" parent="Theme.MaterialComponents.Light.NoActionBar">
```

选择 `NoActionBar` 的原因：使用自定义 `MaterialToolbar` 作为 ActionBar，避免系统默认 ActionBar 与自定义 Toolbar 冲突。

### 3.8 KSP (Kotlin Symbol Processing)

**用途**：替代 KAPT，用于 Room 注解处理

**KSP vs KAPT**：

| 特性 | KSP | KAPT |
|------|-----|------|
| 编译速度 | 快 2x+ | 慢 |
| Kotlin 原生支持 | 是 | 否（基于 Java 注解处理器） |
| 生成 Kotlin 代码 | 直接 | 需通过 stub |

**配置方式**：

```kotlin
// 根 build.gradle.kts
id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false

// app/build.gradle.kts
plugins {
    id("com.google.devtools.ksp")
}
dependencies {
    ksp("androidx.room:room-compiler:2.6.1")   // 替代 kapt
}
```

---

## 四、模块详细设计

### 4.1 笔记列表模块

**涉及文件**：
- `NoteListFragment.kt` — View 层
- `NoteViewModel.kt` — ViewModel 层
- `NoteAdapter.kt` — 列表适配器
- `fragment_note_list.xml` — 布局

**功能流程**：

```
用户打开 App
    ↓
NoteListFragment.onViewCreated()
    ↓
setupRecyclerView() → 创建 NoteAdapter，绑定 RecyclerView
    ↓
observeViewModel() → 收集 notes / isMultiSelectMode / selectedNoteIds
    ↓
ViewModel.init → loadAllNotes() → Repository → DAO → Flow<List<NoteEntity>>
    ↓
Flow 发射数据 → _notes.value 更新 → Fragment collect → adapter.submitList()
```

**多选模式状态机**：

```
正常模式 ──长按──→ 多选模式
  ↑                    │
  │                点击选中/取消
  │                    │
  └──取消选择/删除完成──┘
```

**FAB 位置设计**：FAB 使用 `layout_gravity="end|top"` 放在右上角，避免被底部导航栏遮挡。

### 4.2 笔记编辑模块

**涉及文件**：
- `NoteEditFragment.kt` — View 层
- `NoteEditViewModel.kt` — ViewModel 层
- `TagChipAdapter.kt` — 标签选择适配器
- `fragment_note_edit.xml` — 布局
- `menu_edit.xml` — Toolbar 保存菜单

**新建 vs 编辑的区分**：

```kotlin
val noteId = arguments?.getLong("noteId", 0L) ?: 0L
if (noteId != 0L) {
    // 编辑模式：加载已有数据
    viewModel.setEditingNote(noteId)
    loadNoteData(noteId)
} else {
    // 新建模式：空白表单
}
```

**保存流程**：

```
点击 Toolbar 保存按钮
    ↓
saveNote() → 校验标题非空
    ↓
viewModel.saveNote(title, content) { noteId → navigateUp() }
    ↓
if (editingNoteId != null) {
    updateNote() → 先更新笔记内容，再删除旧标签关联，再插入新标签关联
} else {
    createNote() → 插入笔记，再插入标签关联
}
```

**标签关联更新策略**："先删后插"——更新笔记时先 `deleteNoteTagCrossRefs(noteId)` 清除所有旧关联，再逐个 `insertNoteTagCrossRef` 插入新关联。这比"差量更新"更简单，且标签数量通常很少，性能影响可忽略。

### 4.3 标签管理模块

**涉及文件**：
- `TagManageFragment.kt` — View 层
- `TagViewModel.kt` — ViewModel 层
- `TagAdapter.kt` — 列表适配器
- `fragment_tag_manage.xml` — 布局

**标签 CRUD 交互**：

| 操作 | 触发方式 | UI 表现 |
|------|---------|---------|
| 创建 | 点击 FAB | 弹出 Dialog 输入名称 |
| 编辑 | 单击标签 | 弹出 Dialog 修改名称 |
| 删除 | Dialog 中的"删除"按钮 | 直接删除 |
| 批量删除 | 长按进入多选 → 底栏删除 | 确认 Dialog |

**编辑 Dialog 设计**：同时提供"保存"和"删除"按钮，用户无需进入单独的删除流程：

```kotlin
MaterialAlertDialogBuilder(requireContext())
    .setTitle(R.string.edit_tag)
    .setView(input)
    .setPositiveButton(R.string.save) { _, _ -> viewModel.updateTag(...) }
    .setNegativeButton(R.string.cancel, null)
    .setNeutralButton(R.string.delete) { _, _ -> viewModel.deleteTag(...) }
    .show()
```

### 4.4 搜索模块

**涉及文件**：
- `SearchFragment.kt` — View 层
- `SearchViewModel.kt` — ViewModel 层
- `NoteAdapter.kt` — 笔记搜索结果适配器
- `TagSearchAdapter.kt` — 标签搜索结果适配器
- `fragment_search.xml` — 布局

**搜索策略**：

```sql
-- 笔记搜索：标题或内容包含关键词
SELECT * FROM notes
WHERE is_deleted = 0 AND (title LIKE '%query%' OR content LIKE '%query%')

-- 标签搜索：名称包含关键词
SELECT * FROM tags WHERE name LIKE '%query%'
```

**实时搜索**：通过 `doOnTextChanged` 监听输入变化，实时触发搜索：

```kotlin
binding.searchView.doOnTextChanged { text, _, _, _ ->
    viewModel.updateQuery(text.toString())
}
```

---

## 五、关键设计决策

### 5.1 为什么使用 AndroidViewModel 而不是 ViewModel + Dependency Injection

本项目使用 `AndroidViewModel` 直接从 `Application` 获取 Database 实例：

```kotlin
class NoteViewModel(application: Application) : AndroidViewModel(application) {
    private val noteRepository: NoteRepository
    init {
        val database = (application as NoteAIApplication).database
        noteRepository = NoteRepository(database.noteDao(), database.tagDao())
    }
}
```

**优点**：简单直接，无需引入 Hilt/Koin 等 DI 框架，适合小型项目
**缺点**：ViewModel 与 Application 耦合，不利于单元测试
**改进方向**：引入 Hilt 依赖注入框架

### 5.2 为什么 Repository 层做 Entity → Model 转换

```kotlin
// Repository 中
fun getAllNotes(): Flow<List<Note>> {
    return noteDao.getAllNotes().map { entities ->
        entities.map { it.toModel() }     // Entity → Model
    }
}
```

**原因**：
- `Entity` 是数据库表结构的映射，包含 `@ColumnInfo` 等注解，属于数据层细节
- `Model` 是纯 Kotlin data class，不依赖 Room，UI 层只需关心 Model
- 分层隔离：如果将来换数据库（如 Realm），只需修改 Repository，UI 层不受影响

### 5.3 为什么选择 `fallbackToDestructiveMigration()`

开发阶段数据库 schema 频繁变化，如果每次都写 `Migration` 会极大降低开发效率。`fallbackToDestructiveMigration()` 在版本号变化时自动重建数据库，牺牲数据保留换取开发速度。

**生产环境建议**：改用 `Migration` 策略：

```kotlin
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS index_note_tag_cross_ref_tag_id ON note_tag_cross_ref(tag_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_note_tag_cross_ref_note_id ON note_tag_cross_ref(note_id)")
    }
}
```

### 5.4 FAB 位置从 bottom 改为 top 的原因

最初 FAB 使用 `layout_gravity="bottom|end"`，被 `BottomNavigationView` 遮挡。解决方案：

| 方案 | 优点 | 缺点 |
|------|------|------|
| FAB 放 bottom + marginBottom | 位置直觉 | 需要精确计算 BottomNav 高度 |
| FAB 放 top-right | 不被遮挡 | 不符合 Material Design 惯例 |
| CoordinatorLayout + anchor | 最规范 | 布局复杂度高 |

本项目选择 `top-right` 方案，简单可靠。

---

## 六、踩坑记录与解决方案

### 6.1 Room Schema 不匹配崩溃

**现象**：`IllegalStateException: Room cannot verify the data integrity`

**原因**：修改了 Entity（添加了 indices），但数据库版本号未更新。Room 在打开数据库时校验 identity hash，发现不一致就崩溃。

**解决**：版本号从 1 升到 2，并添加 `fallbackToDestructiveMigration()`。

**教训**：Room 的 identity hash 是根据所有 Entity 的完整定义（包括 indices）计算的，任何 Entity 变更都必须同步更新版本号。

### 6.2 Theme 与 Toolbar 冲突

**现象**：App 启动后立即崩溃

**原因**：Theme 使用 `DarkActionBar`（系统自动创建 ActionBar），布局中又有自定义 `MaterialToolbar`，Navigation 调用 `setupActionBarWithNavController` 时两个 ActionBar 冲突。

**解决**：Theme 改为 `NoActionBar`，手动 `setSupportActionBar(toolbar)`。

### 6.3 Fragment 菜单与 Activity ActionBar 冲突

**现象**：编辑页保存按钮无法响应点击

**原因**：`setHasOptionsMenu(true)` + `onCreateOptionsMenu` 会将菜单注入 Activity 的 ActionBar，但编辑页有自己的独立 Toolbar，菜单项被注入到了错误的 Toolbar。

**解决**：移除 `setHasOptionsMenu`，改用 `toolbar.setOnMenuItemClickListener` 直接处理独立 Toolbar 的菜单。

### 6.4 外键列缺少索引

**现象**：Room 编译警告

**原因**：`NoteTagCrossRef` 的 `tag_id` 和 `note_id` 列有外键约束但没建索引。Room 在修改父表时需要扫描子表，没有索引会导致全表扫描。

**解决**：添加 `indices = [Index("tag_id"), Index("note_id")]`。

---

## 七、项目目录结构

```
NoteAI/
├── build.gradle.kts                    # 根构建文件（插件版本声明）
├── settings.gradle.kts                 # 项目设置（模块声明、仓库配置）
├── gradle.properties                   # Gradle 属性（JVM 参数、AndroidX 开关）
├── local.properties                    # 本地配置（SDK 路径，不入库）
├── gradle/wrapper/
│   └── gradle-wrapper.properties       # Gradle Wrapper 版本配置
├── gradlew.bat                         # Windows Gradle Wrapper 脚本
│
└── app/
    ├── build.gradle.kts                # 模块构建文件（依赖、SDK 版本）
    ├── proguard-rules.pro              # 混淆规则
    └── src/main/
        ├── AndroidManifest.xml         # 应用清单
        └── java/com/noteai/app/
            ├── NoteAIApplication.kt     # Application 入口
            ├── data/                    # 数据层
            │   ├── db/
            │   │   ├── NoteDatabase.kt  # Room 数据库
            │   │   ├── dao/
            │   │   │   ├── NoteDao.kt   # 笔记 DAO
            │   │   │   └── TagDao.kt    # 标签 DAO
            │   │   └── entity/
            │   │       ├── NoteEntity.kt       # 笔记实体
            │   │       ├── TagEntity.kt        # 标签实体
            │   │       └── NoteTagCrossRef.kt  # 多对多关联实体
            │   ├── model/
            │   │   ├── Note.kt          # 笔记模型
            │   │   ├── Tag.kt           # 标签模型
            │   │   └── NoteWithTags.kt  # 笔记+标签组合模型
            │   └── repository/
            │       ├── NoteRepository.kt # 笔记仓库
            │       └── TagRepository.kt  # 标签仓库
            └── ui/                      # UI 层
                ├── MainActivity.kt       # 主 Activity
                ├── note/
                │   ├── NoteListFragment.kt   # 笔记列表
                │   ├── NoteEditFragment.kt   # 笔记编辑
                │   ├── NoteViewModel.kt      # 列表 ViewModel
                │   └── NoteEditViewModel.kt  # 编辑 ViewModel
                ├── tag/
                │   ├── TagManageFragment.kt  # 标签管理
                │   └── TagViewModel.kt       # 标签 ViewModel
                ├── search/
                │   ├── SearchFragment.kt     # 搜索页
                │   └── SearchViewModel.kt    # 搜索 ViewModel
                └── adapter/
                    ├── NoteAdapter.kt        # 笔记列表适配器
                    ├── TagAdapter.kt         # 标签列表适配器
                    ├── TagChipAdapter.kt     # 标签选择适配器
                    └── TagSearchAdapter.kt   # 搜索标签适配器
```

---

## 八、依赖清单

| 依赖 | 版本 | 用途 |
|------|------|------|
| `androidx.core:core-ktx` | 1.12.0 | Kotlin 扩展库 |
| `androidx.appcompat:appcompat` | 1.6.1 | 兼容性支持库 |
| `com.google.android.material:material` | 1.11.0 | Material Design 组件 |
| `androidx.constraintlayout:constraintlayout` | 2.1.4 | 约束布局 |
| `androidx.recyclerview:recyclerview` | 1.3.2 | 列表控件 |
| `androidx.lifecycle:lifecycle-viewmodel-ktx` | 2.7.0 | ViewModel 协程支持 |
| `androidx.lifecycle:lifecycle-livedata-ktx` | 2.7.0 | LiveData 协程支持 |
| `androidx.lifecycle:lifecycle-runtime-ktx` | 2.7.0 | lifecycleScope 支持 |
| `androidx.navigation:navigation-fragment-ktx` | 2.7.7 | Navigation Fragment 支持 |
| `androidx.navigation:navigation-ui-ktx` | 2.7.7 | Navigation UI 支持 |
| `androidx.room:room-runtime` | 2.6.1 | Room 运行时 |
| `androidx.room:room-ktx` | 2.6.1 | Room 协程支持 |
| `androidx.room:room-compiler` (KSP) | 2.6.1 | Room 注解处理器 |
| `kotlinx-coroutines-android` | 1.7.3 | Android 协程支持 |

---

## 九、知识点速查表

| 知识点 | 所属层 | 核心类/注解 |
|--------|--------|------------|
| Kotlin data class | Model | `Note`, `Tag` |
| Room @Entity | Data | `NoteEntity`, `TagEntity`, `NoteTagCrossRef` |
| Room @Dao + @Query | Data | `NoteDao`, `TagDao` |
| Room @Database | Data | `NoteDatabase` |
| Room 多对多关系 | Data | `@Entity(primaryKeys, foreignKeys, indices)` |
| Room 软删除 | Data | `is_deleted` 字段 + WHERE 过滤 |
| Repository 模式 | Data | `NoteRepository`, `TagRepository` |
| Entity → Model 转换 | Data | `toModel()` 扩展函数 |
| Kotlin 协程 | All | `viewModelScope.launch`, `suspend` |
| Flow / StateFlow | ViewModel-View | `MutableStateFlow`, `asStateFlow()`, `collect` |
| repeatOnLifecycle | View | `Lifecycle.State.STARTED` |
| ViewBinding | View | `FragmentXxxBinding.inflate()` |
| MVVM 架构 | All | Fragment → ViewModel → Repository → DAO |
| Navigation Component | View | `NavHostFragment`, `NavController`, `nav_graph.xml` |
| BottomNavigationView | View | `setupWithNavController()` |
| RecyclerView + ListAdapter | View | `submitList()`, `DiffUtil.ItemCallback` |
| Material Design | View | `MaterialToolbar`, `FAB`, `MaterialCardView`, `TextInputLayout` |
| KSP | Build | `com.google.devtools.ksp` |
| 单例模式 | Data | `@Volatile` + `synchronized` 双重检查锁 |
| 内存泄漏防护 | View | `_binding = null` in `onDestroyView` |
| SQL LIKE 搜索 | Data | `LIKE '%' || :query || '%'` |
| 级联删除 | Data | `ForeignKey(onDelete = CASCADE)` |
