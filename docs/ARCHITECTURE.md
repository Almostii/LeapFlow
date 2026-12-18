# LeapFlow 技术架构设计书

> 本文档为 LeapFlow 开源项目的公开技术架构规范，不含任何本机路径或个人敏感配置。

## 1. 产品定位与核心原则

- **定位**：纯净浅色液态玻璃美学、免 Root、100% 纯本地运行的 Android 快捷指令与侧键自动化中枢。
- **双形态统一架构**：
  - `MANUAL_ONLY`（轻量手动形态）：彻底停止后台守护服务与动态广播监听器，零后台常驻、极省电，仅在物理侧键、控制中心磁贴、桌面快捷方式或系统分享触发时按需执行。
  - `AUTO_GUARD`（全自动守护形态）：启动轻量前台守护服务（`AutomationGuardService`），按用户启用的自动化规则动态监听蓝牙、Wi-Fi、定时、充电与通知事件。
  - 两种形态底层共享同一套协程驱动的 `WorkflowExecutor` 执行引擎与序列化数据模型，并通过 `CompletableDeferred` 冷启动屏障确保任何无界面入口都在持久化快照就绪后安全执行。

## 2. 单一包名物理侧键免 Root 集成机制

针对澎湃 OS 等系统「AI 键 → 打开应用」在系统层按 `packageName` 去重（每个应用仅展示单一入口）的机制，LeapFlow 采用透明路由入口 + 多系统渠道协同架构：

| 组件 | 触发渠道 | 行为说明 |
| :--- | :--- | :--- |
| `MainActivity`（透明路由壳） | 桌面图标 / 物理侧键 | 识别拉起方（桌面 Launcher `sourceBounds` vs `SystemUI` 系统快捷键）：点桌面图标直达 `MainAppActivity`；按物理侧键按 `SideKeyMode` 原地挂载毛玻璃面板或零界面静默执行指定指令 |
| `MainAppActivity` | 应用主界面 | 标准 `singleTop` 管理宿主，正常驻留最近任务栈 |
| `QuickSheetActivity` + `LeapQuickTileService` | 控制中心快捷磁贴 | 任意应用内下拉控制中心轻触「捷跃面板」磁贴，在当前画面上方呼出半透明毛玻璃指令面板 |
| `QuickLaunchActivity` | 桌面固定单条快捷方式 | 通过 `ShortcutManagerCompat` 将任意单条指令固定到桌面，支持静默直达与运行时交互弹窗 |
| `ShareIntakeActivity` | 系统分享 / 划词菜单 | 响应 `ACTION_SEND` 与 `ACTION_PROCESS_TEXT`，零权限接收选中文本并注入 `{{shared_text}}` 触发指令 |

## 3. 工程模块分层（`com.leapflow.app`）

```text
com.leapflow.app/
├── core/
│   ├── designsystem/
│   │   ├── theme/          # 纯白浅色液态玻璃主题（Color / Type / Theme）与克制单色图标色板
│   │   └── components/     # LiquidGlassBox、ShortcutGridCard、AppIconCache、RuntimeDialogHost 等原子组件
│   ├── model/              # @Serializable 领域模型（Workflow / TriggerConfig / ConstraintConfig / ActionStep / AppMode / SideKeyMode）
│   ├── data/               # LeapFlowStore、LeapFlowStorage（DataStore + Mutex 原子 JSON）、LocalVaultStore、WorkflowLegacyMigration
│   └── engine/             # WorkflowExecutor、LocalLogicEngine、LocalMathEvaluator、TemplateRenderer、ExternalIntentLauncher、AppDeepScanner
├── service/                # LeapAccessibilityService、AutomationGuardService、LeapNotificationListener、LeapQuickTileService
└── feature/
    ├── shortcuts/          # Tab 1：我的快捷指令（支持长按拖拽排序）+ 跨机型常用快捷方式分组卡片
    ├── automation/         # Tab 2：双形态热切换总控卡 + 个人自动化规则列表
    ├── hub/                # Tab 3：物理侧键三态配置、场景模板库、Android/澎湃 OS 权限体检、执行日志
    ├── editor/             # 自然语言内联蓝色参数胶囊画布、两级动作选择器、深层入口扫描器、触发器/参数微编辑
    ├── quicksheet/         # 半透明液态玻璃悬浮指令面板
    └── settings/           # 软件版本信息、纯手动版本检查、JSON 备份恢复、隐私免责声明与第三方开源致谢
```

## 4. 动作能力与权限边界

| 能力层级 | 典型动作 | 所需权限 |
| :--- | :--- | :--- |
| 应用与深链直达 | 打开应用、URI Scheme（地图导航、扫码/乘车码等）、官方 `CREATE_SHORTCUT` | 基础包可见性 `<queries>` / `QUERY_ALL_PACKAGES` |
| 纯本地逻辑与存储 | 条件分支、循环、子指令、高精度数学求值、14 种文本/正则/编解码、本地键值存储、系统分享/闹钟/离线朗读 | 零敏感权限（闹钟使用 `SET_ALARM`） |
| 系统控制与交互 | 屏幕亮度/旋转、多流音量、静音/勿扰模式、手电筒、媒体播控、本地通知、挂起式输入/菜单弹窗 | 按需授权 `WRITE_SETTINGS` / `ACCESS_NOTIFICATION_POLICY` / `POST_NOTIFICATIONS` |
| UI 自动化（无障碍） | 等待控件文本并点击（支持坐标降级点击）、百分比手势滑动、全局返回/锁屏/截屏/分屏、焦点输入 | 可选开启 `AccessibilityService`（免 Root，仅订阅窗口状态切换，零内容滚动事件开销） |
| 网络与局域网集成 | HTTP / Webhook 请求（支持模板变量插值与 JSONPath 字段提取） | `INTERNET` / `ACCESS_LOCAL_NETWORK` |
| 全自动守护监听 | 蓝牙连接/断开、Wi-Fi 连接/离开、定时、充电状态、通知关键词 | 仅 `AUTO_GUARD` 形态运行 `specialUse` 前台服务 + 对应可选权限 |

## 5. 隐私与安全工程约束

1. **纯本地零遥测**：不引入任何第三方统计、崩溃上报或广告 SDK；版本检查接口仅在用户在「设置与关于」中手动点击时发起请求。
2. **云备份敏感数据隔离**：通过 `data_extraction_rules.xml` 与 `backup_rules.xml` 将可能含有用户自定义 Webhook 密钥或本地笔记的 JSON 文件排除出系统未加密云备份。
3. **广播与组件最小导出**：动态系统广播接收器统一采用 `RECEIVER_NOT_EXPORTED`，内部页面均设为 `exported="false"`，外部 Intent 与 URI 参数统一经过编码与组件合法性校验。
