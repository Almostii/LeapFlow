# LeapFlow 技术架构设计书

> 本文档为 LeapFlow 开源项目的公开架构规范，不含任何本机路径或个人敏感配置。

## 1. 产品定位与核心原则

- **定位**：高颜值纯白浅色风格、免 Root 的 Android 快捷指令与自动化中枢。
- **双形态统一架构**：
  - `MANUAL_ONLY`（轻量手动形态）：彻底停止后台守护服务与动态监听器，零后台常驻、极省电，仅响应物理侧键、直达槽位、桌面快捷方式与快捷磁贴。
  - `AUTO_GUARD`（全自动守护形态）：启动轻量前台守护服务，按用户启用的自动化规则动态监听蓝牙、Wi-Fi、定时、电量与通知事件。
  - 两种形态底层共享同一套积木式 `WorkflowExecutor` 执行引擎与数据模型。

## 2. 物理侧键免 Root 集成机制

通过系统原生侧键「打开应用」能力结合透明悬浮 Activity 与多别名入口，无需依赖底层按键劫持工具：

| 组件 | 展示名称 | 行为 |
| :--- | :--- | :--- |
| `QuickSheetActivity` | 捷跃面板 | 透明白色毛玻璃底部弹窗，不切走前台 App，点选卡片即刻执行并静默关闭 |
| `QuickSlot1Alias` → `QuickLaunchActivity` | 捷跃·直达1 | 无界面静默执行槽位 1 绑定指令 |
| `QuickSlot2Alias` → `QuickLaunchActivity` | 捷跃·直达2 | 无界面静默执行槽位 2 绑定指令 |

## 3. 工程模块分层（`com.leapflow.app`）

```text
com.leapflow.app/
├── core/
│   ├── designsystem/
│   │   ├── theme/          # 纯白浅色主题（Color / Type / Theme）与 8 组渐变卡片色板
│   │   └── components/     # 统一卡片、分类胶囊、状态徽标、区段标题等 UI 原子组件
│   ├── model/              # @Serializable 领域模型（Workflow / Trigger / Constraint / ActionStep / AppMode）
│   ├── data/               # 状态仓库、预置脱敏模板；M2 起接入 Room + DataStore + JSON 导入导出
│   └── engine/             # M3 起落地 WorkflowExecutor、变量模板插值及分类 ActionHandler
├── service/                # M3/M4 落地 LeapAccessibilityService、AutomationGuardService、NotificationListener
└── feature/
    ├── shortcuts/          # Tab 1：快捷指令双列网格、搜索、分类筛选、模板库
    ├── automation/         # Tab 2：双形态切换总控卡 + 自动化规则列表
    ├── hub/                # Tab 3：侧键槽位绑定、系统权限体检、执行日志
    ├── editor/             # 积木式竖向流程编排器 + 积木选择器 + 单步试运行高亮
    └── quicksheet/         # 白色毛玻璃侧键悬浮指令面板
```

## 4. 动作积木与权限边界

| 能力层级 | 典型动作 | 所需权限 |
| :--- | :--- | :--- |
| 应用与深链直达 | 打开应用、URI Scheme（地图导航、扫码/乘车码等） | 基础权限 + Manifest `<queries>` |
| 系统控制与交互 | 屏幕亮度、媒体/铃声/闹钟音量、勿扰模式、手电筒、弹窗提示 | `WRITE_SETTINGS` / `ACCESS_NOTIFICATION_POLICY` |
| UI 自动化（无障碍） | 等待控件、文本/ID 点击、百分比手势滑动、全局按键、悬浮拾取器 | `AccessibilityService`（免 Root） |
| 网络与流程控制 | HTTP/Webhook 请求（JSON 字段提取）、变量插值、延迟、条件分支 | `INTERNET` |
| 全自动守护监听 | 蓝牙、Wi-Fi、定时、充电/电量、前台应用、通知关键词 | 前台服务 `specialUse` + 对应系统权限 |

## 5. Android & 澎湃 OS 工程关键约束

1. **Android 11+ 包可见性**：必须在 `AndroidManifest.xml` 声明 `<queries>` 才能可靠解析常用地图与支付 App 的深链 Intent。
2. **Android 14+ 前台服务类型**：`AutomationGuardService` 需声明 `foregroundServiceType="specialUse"` 及对应属性说明。
3. **后台拉起限制（BAL）**：后台自动触发拉起外部页面需结合悬浮窗或无障碍豁免，未授权时降级为高优先级通知。
4. **纯白浅色状态栏**：使用 `enableEdgeToEdge` 配合 `SystemBarStyle.light(...)` 保证深色状态栏图标与纯白页面协调一致。

## 6. 里程碑规划

- **M0**：GPL-3.0 开源仓库初始化、隐私 `.gitignore`、Gradle 与文档规范
- **M1**：纯白浅色设计系统、核心领域模型、全套 UI 页面与 `@Preview` 实时预览
- **M2**：Room (KSP) + DataStore 本地持久化、JSON 备份与恢复
- **M3**：`WorkflowExecutor` 真实执行引擎 + 系统控制 + HTTP + `LeapAccessibilityService`
- **M4**：`ModeController` 热切换 + `AutomationGuardService` + 悬浮控件拾取器
