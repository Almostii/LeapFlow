<div align="center">
  <img src="docs/assets/logo.png" width="112" height="112" alt="LeapFlow Logo" />

  <h1>LeapFlow（捷跃）</h1>

  <p>
    <strong>为小米 18 侧边 AI 键打造的纯本地快捷指令应用</strong><br />
    按下左侧物理 AI 键，在当前画面直接浮出液态玻璃快捷面板，或静默直达指定指令（扫码、乘车码、导航与本地动作流）<br />
    <sub>主要适配小米 18（HyperOS 4）· 免 Root · 平时零后台不耗电 · 100% 纯本地开源</sub>
  </p>

  <p>
    <img src="https://img.shields.io/badge/Target-Xiaomi%2018%20%C2%B7%20HyperOS%204-FF6900?style=flat-square" alt="Target Xiaomi 18 HyperOS 4" />
    <a href="https://github.com/Almostii/LeapFlow/releases">
      <img src="https://img.shields.io/badge/Release-v1.2.1-007AFF?style=flat-square" alt="Release v1.2.1" />
    </a>
    <img src="https://img.shields.io/badge/minSdk-Android%2010%2B%20(API%2029%2B)-0A84FF?style=flat-square" alt="Android 10+" />
    <img src="https://img.shields.io/badge/Privacy-100%25%20Local%20%C2%B7%20No%20Root-2CC865?style=flat-square" alt="100% Local No Root" />
    <a href="LICENSE">
      <img src="https://img.shields.io/badge/License-GPL--3.0-5856D6?style=flat-square" alt="GPL-3.0 License" />
    </a>
  </p>

  <p>
    <a href="#界面预览">界面预览</a>
    &nbsp;·&nbsp;
    <a href="#为小米-18-解决了什么问题">设计初衷</a>
    &nbsp;·&nbsp;
    <a href="#小米-18-侧边-ai-键配置">侧键配置</a>
    &nbsp;·&nbsp;
    <a href="#当前已实现的能力与边界">能力与边界</a>
    &nbsp;·&nbsp;
    <a href="#开发与构建">开发构建</a>
    &nbsp;·&nbsp;
    <a href="docs/ARCHITECTURE.md">架构文档</a>
  </p>
</div>

---

## 界面预览

<div align="center">
  <table>
    <tr>
      <td align="center" width="50%">
        <img src="docs/screenshots/shortcuts_home.png" width="340" alt="LeapFlow 小米 18 快捷指令首页" /><br />
        <sub><strong>快捷指令主屏</strong> · 浅色液态玻璃卡片与本机常用快捷方式，支持长按拖拽排序</sub>
      </td>
      <td align="center" width="50%">
        <img src="docs/screenshots/automation.png" width="340" alt="LeapFlow 小米 18 个人自动化" /><br />
        <sub><strong>个人自动化</strong> · 默认零后台省电，需要蓝牙 / Wi-Fi / 定时自动触发时按需开启</sub>
      </td>
    </tr>
  </table>
</div>

---

## 为小米 18 解决了什么问题？

小米 18 机身左侧新增了一颗独立物理 **AI 键**，但系统默认仅支持唤醒语音或打开单个固定 App；如果靠装一堆快捷方式图标绕过，不仅会把桌面弄得很乱，按下后还会切走当前正在使用的界面。

**LeapFlow 围绕小米 18（HyperOS 4）的真实使用场景做了针对性设计：**

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>按一下侧键，当前界面直接浮出面板</h3>
      <p>
        无论正在看微信、地图还是浏览器，按下小米 18 左侧 AI 键，<strong>不切走当前应用</strong>，屏幕上方直接浮出半透明液态玻璃面板，点选常用指令立即执行：
      </p>
      <ul>
        <li>支付宝乘车码 / 付款码 / 扫一扫、微信扫一扫</li>
        <li>百度地图 / 高德地图一键路线规划与驾车导航</li>
        <li>小米笔记（新建笔记/涂鸦）、相机、时钟、扫一扫等高频快捷入口</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>桌面只留 1 个图标，侧键三种行为随时切</h3>
      <p>
        针对澎湃 OS 侧键「按应用包名绑定」的机制，通过透明路由层做智能分流：
      </p>
      <ul>
        <li><strong>桌面保持干净</strong>：全机仅保留 <strong>1 个</strong> <code>LeapFlow</code> 图标，点击桌面图标永远进入主管理页</li>
        <li><strong>侧键三态随切</strong>：只需在系统里绑定一次，即可在 App「中枢」页随时切换 <strong>呼出面板 / 静默直达 / 打开主页</strong></li>
        <li><strong>澎湃 OS 4 专属体检</strong>：内置后台弹出界面、锁屏显示与自启动等澎湃 OS 权限检测与直达跳转</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>自然语言卡片编排，纯本地多步串联</h3>
      <p>
        采用更直观的卡片流与内联参数胶囊，按 App 或分类点选即可组合多步本地流程：
      </p>
      <ul>
        <li>支持直接打开应用、调用 App 提供的官方快捷方式，以及扫描目标 App 对外导出的公开页面入口</li>
        <li>内置 <code>如果 / 否则</code> 条件分支、循环、运行时弹窗输入/菜单单选、高精度数学计算与 14 种离线文本处理</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>默认零后台省电，100% 纯本地隐私</h3>
      <p>
        坚持免 Root、免开发者模式、免 Shizuku 与纯本地运行原则：
      </p>
      <ul>
        <li><strong>默认零后台不常驻</strong>：仅在按下侧键、磁贴或快捷方式时唤醒；需要蓝牙、Wi-Fi 或定时自动触发时再开启后台守护</li>
        <li><strong>零账号、零广告、零遥测</strong>：所有指令、剪贴板与本地键值仅存在本机私有目录，支持离线 JSON 一键备份与恢复</li>
      </ul>
    </td>
  </tr>
</table>

> **适配说明**：本项目基于 **小米 18（HyperOS 4）** 开发并实测，澎湃 OS 专属权限检测及小米系统应用快捷入口（笔记、相机、时钟、扫一扫等）主要面向小米 / HyperOS 4 设备。代码层面 `minSdk = 29`（Android 10+），其他安卓机型亦可安装并通过控制中心磁贴或桌面快捷方式使用基础功能，但暂未在非小米机型上做完整适配测试。

---

## 小米 18 侧边 AI 键配置

1. 前往 [Releases](https://github.com/Almostii/LeapFlow/releases) 下载并安装最新版 APK。
2. 打开 LeapFlow 底部 **「中枢」** 页，点击右上角 **「AI 键设置」**（或进入系统 `设置 → AI 键 / 快捷手势`）。
3. 将双击或长按动作设为 **打开应用 → 选择 `LeapFlow`**。
4. 回到 LeapFlow **「中枢」** 页，按习惯选择 **「呼出面板」**（默认）或 **「静默直达」** 即可生效。

> **澎湃 OS 4 权限提示**：在「中枢」页的权限体检中，建议开启 **「后台弹出界面」**（如希望锁屏时也能响应侧键，可一并开启 **「锁屏显示」**），以确保在任意界面按下侧键都能即时呼出悬浮面板。

### 其他触发方式

- **控制中心快捷磁贴**：编辑下拉控制中心开关，添加 **「捷跃面板」** 磁贴，随时下拉点选呼出。
- **单条指令放桌面**：点首页任意指令卡片右上角 `…` → **「添加到桌面快捷方式」**。
- **文本划词 / 系统分享**：在任意应用选中文字 → 点击 **「用 LeapFlow 处理」**，自动将选中文本传入指定指令。

---

## 当前已实现的能力与边界

| 分类 | 已实现能力 | 说明与客观边界 |
| :--- | :--- | :--- |
| **应用与协议直达** | 打开已装 App、百度/高德地图路线与导航、支付宝/微信高频码、小米笔记/相机/时钟/扫一扫、原生 `ACTION_CREATE_SHORTCUT`、公开导出入口深层扫描 | 免 Root 环境下无法调用未对外开放接口的第三方 App 内部私有功能；深层扫描结果是否可用取决于目标 App 自身是否导出入口 |
| **系统与设备控制** | 屏幕亮度 / 自动亮度 / 自动旋转、多通道音量、静音与勿扰、手电筒、媒体播放控制、本地通知、离线语音朗读（TTS） | 均基于标准 Android 公开 API 实现，部分设置修改需按需授予修改系统设置或勿扰权限 |
| **交互与本地数据** | 运行时输入弹窗（`PromptInput`）、单选菜单（`ChooseOption`）、变量管道（`{{var}}` / `{{clipboard}}` / `{{shared_text}}`）、本地 KV 存储（`LocalVault`） | 数据全部留存本地，不经任何云端 |
| **纯本地逻辑计算** | `如果 / 否则 / 结束如果`（13 种比较）、`重复循环`、停止指令、子指令嵌套复用、高精度 `BigDecimal` 数学求值、14 种离线文本变换（正则/编解码/SHA-256/切片） | 纯本地确定性执行，不含云端 AI 依赖 |
| **自动触发与无障碍** | 蓝牙 / Wi-Fi / 定时 / 充电 / 通知关键词触发（支持时间段与亮屏/解锁限制）、可选无障碍控件点击与百分比手势滑动 | 仅在切换至「全自动守护」并启用对应规则时开启后台监听；无障碍为完全可选项 |
| **局域网与 Webhook** | 自定义 HTTP / 局域网 Webhook 请求与 JSONPath 提取 | 仅在用户主动触发含网络步骤的指令时发起请求，可用于对接本地 Home Assistant 等服务 |

<details>
<summary><strong>权限与隐私边界详情（基础快捷指令 0 强制权限，按需申请）</strong></summary>

<br />

| 权限 / 系统能力 | 是否必需 | 用途说明 |
| :--- | :---: | :--- |
| 后台弹出界面 / 悬浮窗 | 推荐开启 | 仅用于在任意界面按侧键或磁贴时浮出快捷面板或启动目标应用 |
| 通知展示权限（Android 13+） | 按需 | 仅用于「发送通知」动作及开启自动守护时的前台状态通知 |
| 无障碍服务 | 可选 | 仅在指令包含界面控件点击、手势滑动或分屏动作时需要；普通直达指令无需开启 |
| 通知使用权 | 可选 | 仅用于「通知关键词自动触发」，纯本地内存匹配，不上传、不落盘 |
| 蓝牙 / Wi-Fi / 忽略电池优化 | 可选 | 仅在开启蓝牙、Wi-Fi 或定时自动触发规则时按需使用 |
| 网络访问 | 按需 | 仅在运行 HTTP / Webhook 指令或手动点击「检查更新」时触发 |

</details>

---

## 开发与构建

### 环境要求

- **JDK**：17
- **Android SDK**：`compileSdk = 36` · `targetSdk = 36` · `minSdk = 29`

### 常用命令

```bash
# 运行核心引擎单元测试（数学求值、逻辑分支、文本变换、模板渲染与旧链迁移）
./gradlew testDebugUnitTest

# 编译 Debug 调试安装包
./gradlew assembleDebug

# 编译开启 R8 代码压缩与资源裁剪的 Release 包（体积约 3.6 MB）
./gradlew assembleRelease
```

构建产物位于 `app/build/outputs/apk/` 对应目录下。

<details>
<summary><strong>查看工程目录结构</strong></summary>

```text
com.leapflow.app/
├── core/
│   ├── designsystem/   # 浅色液态玻璃设计系统（Color / Type / Theme / LiquidGlassBox / AppIconImage）
│   ├── model/          # @Serializable 领域模型（Workflow / ActionStep / Trigger / Constraint / SideKeyMode）
│   ├── data/           # LeapFlowStore 状态总控、DataStore 原子持久化、LocalVault、旧配置自动迁移
│   └── engine/         # WorkflowExecutor 执行引擎、LocalLogicEngine、LocalMathEvaluator、深链校验与深层扫描
├── service/            # LeapAccessibilityService、AutomationGuardService、LeapNotificationListener、LeapQuickTileService
└── feature/
    ├── shortcuts/      # 快捷指令首页（双列液态玻璃网格、长按拖拽排序、本机常用快捷方式分组）
    ├── automation/     # 自动触发总控与个人自动化规则管理
    ├── hub/            # 侧键三态响应配置、预设模板库、澎湃 OS / Android 权限体检、运行日志
    ├── editor/         # 自然语言内联胶囊画布、两级动作选择器、可视化参数与触发器编辑
    ├── quicksheet/     # 侧键与磁贴共用的半透明毛玻璃悬浮面板
    └── settings/       # 版本信息、手动更新检查、JSON 备份恢复、隐私声明与开源致谢
```

完整分层架构与单包名侧键分流实现原理请参阅 **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)**。

</details>

---

## 参与贡献与开源致谢

- 欢迎提交 [Issue](https://github.com/Almostii/LeapFlow/issues) 与 [Pull Request](https://github.com/Almostii/LeapFlow/pulls)，参与开发前请阅读 **[贡献指南（CONTRIBUTING.md）](CONTRIBUTING.md)**。
- 本项目部分架构模式与纯本地算法实现参考并致谢了以下优秀开源项目（遵循各自协议），详情见 **[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)**：
  - [KeyMapper](https://github.com/keymapperorg/KeyMapper)（GPL-3.0）· [HTTP-Shortcuts](https://github.com/Waboodoo/HTTP-Shortcuts)（MIT）· [Shortcuts](https://github.com/AVMLOVER/Shortcuts)（GPL-3.0）· [vFlow](https://github.com/ChaoMixian/vFlow)（GPL-2.0+）· [aikey-plus-lsp](https://github.com/jumaoli/aikey-plus-lsp)（MIT）

## 开源协议

本项目基于 **[GNU General Public License v3.0 (GPL-3.0)](LICENSE)** 协议开源。

<div align="center">
  <sub>Built for Xiaomi 18 (HyperOS 4) · Jetpack Compose · 100% Local</sub>
</div>
