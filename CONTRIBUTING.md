# 贡献指南（Contributing to LeapFlow）

感谢关注 **LeapFlow（捷跃）**！在提交代码或文档前，请遵守以下规范。

## 分支与提交规范

- 默认主分支为 `main`，请基于 `main` 拉取功能分支（如 `feat/accessibility-engine`、`fix/quicksheet-inset`）。
- 提交信息遵循 **Conventional Commits**：
  - `feat(scope): ...` 新增功能
  - `fix(scope): ...` 修复缺陷
  - `refactor(scope): ...` 代码重构
  - `docs: ...` 文档更新
  - `chore: ...` 工程构建与杂项
  - `test: ...` 单元测试或 UI 测试

## 隐私与安全红线

- **禁止提交**任何包含本机路径、个人账号、私人地址/经纬度、API Key、签名证书或个人隐私配置的文件。
- 本地个人测试资料与备忘请统一放置于 `.private/` 目录（已在 `.gitignore` 中忽略）。

## 视觉与代码风格

- 遵循 Kotlin Official Code Style 与 Jetpack Compose 最佳实践。
- 当前版本坚持 **纯白浅色设计系统**（`core/designsystem`），新增页面请复用统一色板、圆角与组件规范，并提供 `@Preview` 函数便于实时检查 UI。
- 提交前请确保 `./gradlew assembleDebug` 零错误通过。

## 协议声明

向本仓库提交的贡献内容默认遵循项目所采用的 **GNU GPL-3.0** 协议发布。
