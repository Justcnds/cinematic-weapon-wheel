# 更新日志 / Changelog

## 1.0.1

### 中文

- 修复 Minecraft 1.20.1–1.20.6 的摄像机横向偏移方向错误，恢复预期的越肩轮盘构图。
- 修复 Minecraft 1.20.1–1.20.4 的世界坐标渲染姿态，避免物品模型消失或被错误投影到屏幕外。
- Minecraft 1.20.1–1.21.11 直接使用实际渲染阶段的视图与投影矩阵，使轮盘辉光、动态模糊和自定义 FOV 与世界渲染保持一致；1.20.6/1.21.1 不重复应用视图变换。
- Minecraft 26.x 继续使用原有摄像机渲染状态矩阵与精确 NeoForge 协议兼容保护。
- 修复 Minecraft 26.1、26.1.1、26.1.2 的后处理深度方向：保留景深背景虚化、选中武器清晰、深度遮挡光晕和运动模糊；26.2 及之后仍使用反向深度。
- Minecraft 1.20.2 NeoForge 最低要求调整至 20.2.93；其他构建保留 1.0.0 的依赖声明。没有将测试驱动或临时诊断注入纳入正式产物。

### English

- Correct the over-the-shoulder camera lateral offset on Minecraft 1.20.1–1.20.6.
- Use the incoming world-render pose on Minecraft 1.20.1–1.20.4 so 3D wheel items render in the correct position.
- Use the actual rendered view and projection matrices through Minecraft 1.21.11 instead of reconstructing FOV from the raw option; avoid applying the view transform twice on 1.20.6/1.21.1.
- Preserve the existing 26.x camera-render-state path and the precise NeoForge protocol compatibility fence.
- Correct the forward-depth post-effect shaders specifically for Minecraft 26.1, 26.1.1 and 26.1.2; keep Reverse-Z shaders for 26.2 and later, with the same post-chain layouts and effect settings.
- Require NeoForge 20.2.93 for Minecraft 1.20.2; keep the other 1.0.0 dependency declarations. Diagnostic test drivers and temporary injection code are not distributed.
