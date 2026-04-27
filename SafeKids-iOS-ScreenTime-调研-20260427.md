# SafeKids iOS Screen Time API 调研补充（2026-04-27）

> 日期：2026-04-27
> 来源：陶朱兄调研汇报
> 补充内容：iOS Screen Time API vs Android 厂商 SDK 对比

---

## 一、iOS Screen Time API vs Android 厂商 SDK 对比

### iOS（Apple Screen Time API）

Apple 在 WWDC 2022 开放了三个核心框架：

| 框架 | 作用 |
|------|------|
| FamilyControls | 认证儿童账号、请求授权 |
| ManagedSettings | 设置应用屏蔽、网站过滤、时限 |
| DeviceActivity | 监听用量、触发定时限制 |

**关键特点：**
- 需申请 Apple Developer Program + 单独 entitlements 审核
- 用户在系统设置 → Screen Time 中手动授权
- 应用市场有严格政策（禁止绕过 Screen Time 的 App 下架）
- 官方 API 能力完整，但**仅限 MDM 场景之外的家庭控制**

**局限性：**
- 无法后台静默安装，需用户主动授权
- 每个孩子的设备需要单独配对授权
- API 不提供完整的"使用报告拉取"能力，只做限制

---

### Android（厂商方案混乱）

| 方案 | 能力 | 限制 |
|------|------|------|
| Device Policy Manager (DPC) | 完整 admin 权限 | 需设为设备所有者，个人手机极难实现 |
| Google Family Link | 基础管理 | 儿童账号必须 <13岁，机制封闭 |
| 厂商家长控制 SDK（三星等） | 各家自研 | 碎片化，无统一 API |
| App Usage Stats + NotificationPolicy | 基础统计 | 无法真正锁定 App |

**关键问题：**
- Android 10+ 后第三方 App 无法获取精确使用统计
- 无统一家长控制 API，碎片化严重
- 国内厂商（华为/小米/OPPO）各自有儿童空间，但均不开放给第三方

---

### 总结对比

| 维度 | iOS Screen Time API | Android |
|------|------|------|
| API 完整度 | ✅ 官方支持 | ⚠️ 碎片化/封闭 |
| 开发者友好度 | ✅ 文档完整 | ❌ 无标准方案 |
| 监管规避难度 | 高（Apple 闭环管控） | 中（厂商方案可规避） |
| 适合做产品化 | ✅ 可行 | ⚠️ 困难 |
| 个人设备（非MDM） | ✅ 支持 | ❌ 受限 |

---

## 二、Xcode 项目进展

**状态：待建（无仓库地址，需先本地开发）**

技术方案草稿已就绪：
- 基于 Swift + ManagedSettings/DeviceActivity
- 家长端 + 儿童端分离架构
- Shield Extension 自定义屏蔽界面

**待确认：**
1. Xcode 项目 Git 仓库地址（尚未提供）
2. 是否有现有 iOS 项目需要接入 Screen Time？
3. 技术栈偏好（纯 Swift 还是混编？）

---

## 三、结论

**iOS Screen Time API 方案可行**，可完全实现 SafeKids 核心功能（应用屏蔽、时间限制、一键暂停、用量统计）。

**Android 侧由于厂商碎片化，建议单独讨论策略。**

---

*本补充报告由陶朱兄调研汇报，2026-04-27*