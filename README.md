# LeapFlow（捷跃）

<p>
  <strong>开源、纯净浅色美学、支持双形态切换的 Android 快捷指令与自动化中枢</strong><br/>
  为侧边 AI 物理按键而生，免 Root 复刻并拓展类似 iOS Shortcuts 的极速直达体验。
</p>

## 核心特性

- **双形态无缝切换**：
  - **轻量手动形态**：零后台常驻、极低耗电，仅响应物理侧键、直达槽位与桌面快捷方式。
  - **全自动守护形态**：按需启动前台守护服务，响应蓝牙、Wi-Fi、定时、充电与通知事件自动触发动作流。
- **物理侧键零层级直达（免 Root）**：
  - 透明白色毛玻璃指令面板（`QuickSheetActivity`），不切走当前前台应用即可在当前画面上方平滑呼出。
  - 多入口别名槽位（`QuickSlot1Alias` / `QuickSlot2Alias`），可配合支持多手势绑定的侧边 AI 键实现单击弹面板、双击/长按静默直达。
- **积木式动作流引擎（统一底层）**：
  - 应用与深链直达（百度地图/高德地图导航 URI、支付宝高频直达等）
  - 无障碍 UI 自动化（自动等待、节点点击、手势滑动，覆盖不支持深链的小程序与页面）
  - 系统控制（亮度、音量、勿扰、手电筒）与 HTTP/Webhook 网络积木
- **纯白浅色设计系统**：基于 Jetpack Compose + Material 3 打造的极简雪白卡片与柔和投影风格。

## 侧边 AI 键配置方式（以澎湃 OS 为例）

1. 打开系统 **设置 → 特色功能 / 更多设置 → AI 键（或按键快捷方式）**。
2. 选择 **打开应用**，按需绑定：
   - **捷跃面板**：呼出白色毛玻璃多宫格指令菜单
   - **捷跃·直达1 / 捷跃·直达2**：无界面静默触发你在 App 中枢页绑定的专属指令

## 开发与构建

### 环境要求
- JDK 17
- Android SDK（`compileSdk = 36` / `minSdk = 29`）

### 本地编译
```bash
# 克隆仓库后确保已配置 ANDROID_HOME 或 local.properties
./gradlew assembleDebug
```

编译产物位于 `app/build/outputs/apk/debug/app-debug.apk`。

## 架构文档与路线图

完整的模块分层、数据模型、引擎设计与里程碑规划请参阅 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)。

- [x] **M0**：GPL-3.0 开源仓库初始化、严格隐私隔离与工程脚手架
- [x] **M1**：纯白浅色液态玻璃设计系统与全套核心 UI（支持 Compose Preview 实时预览）
- [x] **M2**：DataStore + 原子 JSON 持久化层与备份恢复
- [x] **M3**：核心动作流执行引擎 + 无障碍服务（深链导航、系统控制、HTTP、小程序直达、步骤参数编辑）
- [x] **M4**：全自动守护服务（蓝牙/Wi-Fi/定时/充电/通知触发、双形态真热切换）与中文语义化应用深层入口扫描器

## 参与贡献

欢迎提交 Issue 与 Pull Request，请先阅读 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 开源协议

本项目基于 [GNU General Public License v3.0 (GPL-3.0)](LICENSE) 开源。
