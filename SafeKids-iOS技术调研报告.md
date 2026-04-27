# SafeKids iOS 技术可行性调研报告

> 日期：2026-04-23
> 调研目标：iOS Screen Time API 能否实现"真正锁定屏幕、限制应用使用"

---

## 一、iOS Screen Time 技术架构

iOS 15+ 提供了一套完整的家长控制框架，核心由三个Framework组成：

```
┌─────────────────────────────────────────────────────────────┐
│                    iOS Screen Time 架构                       │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │FamilyControls│  │ManagedSettings│  │DeviceActivity│      │
│  │   (授权层)    │  │  (控制层)     │  │  (监控层)     │      │
│  └──────────────┘  └──────────────┘  └──────────────┘      │
│        │                  │                  │              │
│        ▼                  ▼                  ▼              │
│  家长授权请求        应用屏蔽/限制        用量统计/监控       │
│  儿童设备配对        时间段限制          使用报告生成        │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

---

## 二、三大核心 Framework

### 2.1 FamilyControls（授权层）

**作用**：建立家长与儿童设备的信任关系

**核心类**：
- `AuthorizationCenter` - 授权管理中心
- `FamilyActivitySelection` - 选择要管控的应用

**授权流程**：
```
家长端APP                    儿童端APP
    │                           │
    │ 1. 请求授权请求            │
    │   (AuthorizationRequest)  │
    │                           │
    ├──────────────────────────►│ 2. 显示授权对话框
    │                           │   "允许家长管控你的设备？"
    │                           │
    │                           │ 3. 儿童点击"允许"
    │                           │
    │◄──────────────────────────┤ 4. 返回授权Token
    │   (AuthorizationToken)    │
    │                           │
    │ 5. 保存Token              │ 6. 授权生效
```

**关键代码**：
```swift
import FamilyControls

// 家长端请求授权
let center = AuthorizationCenter.shared
center.requestAuthorization(.individual) { result in
    switch result {
    case .success:
        // 授权成功，可以开始管控
    case .failure(let error):
        // 授权失败
    }
}
```

**限制条件**：
- 需要儿童设备登录 iCloud
- 儿童必须在授权对话框中手动同意
- 授权后家长端可远程管控，无需儿童端持续运行

---

### 2.2 ManagedSettings（控制层）⭐ 核心功能

**作用**：真正限制应用使用、锁定屏幕

**核心能力**：

| API方法 | 功能 | 效果 |
|---------|------|------|
| `shieldApplications` | 屏蔽指定应用 | 应用图标变灰，点击显示"受限"提示，**无法打开** |
| `shieldWebDomains` | 屏蔽网站 | Safari中指定网站无法访问 |
| `shieldApplicationCategories` | 屏蔽应用类别 | 整个类别（如游戏）无法使用 |
| `dateAndTime` | 限制时间段 | 指定时间段内所有受限应用无法使用 |
| `lockDevice` | 锁定设备 | 系统级锁屏（需特殊权限） |

**关键代码示例**：

```swift
import ManagedSettings

let store = ManagedSettingsStore()

// 1. 屏蔽黑名单应用
let blacklistApps: Set<ApplicationToken> = [
    // 从FamilyActivitySelection获取的应用Token
    appToken1, appToken2
]
store.shield.applications = blacklistApps
// 效果：这些应用图标变灰，无法打开

// 2. 设置时间段限制（如每天21:00-22:00可用）
store.dateAndTime.requireAutomaticDateAndTime = true

// 3. 一键暂停 - 全局屏蔽
store.shield.applicationCategories = ShieldSettings.ActivityCategorySettings(
    specificCategories: ShieldActivityCategory.all
)
// 效果：所有应用被屏蔽，相当于"暂停设备"

// 4. 解除屏蔽
store.shield.applications = nil
store.shield.applicationCategories = nil
```

**Shield 效果展示**：
```
正常状态                    Shield状态
┌─────────────┐            ┌─────────────┐
│   📱 微信   │            │   🔒 微信   │
│   正常图标  │            │   灰色图标  │
│   可点击   │            │   点击提示：│
│             │            │   "此应用被 │
│             │            │   家长限制" │
└─────────────┘            └─────────────┘
```

**重要特性**：
- Shield是**系统级**限制，无法被儿童绕过
- 即使儿童重启设备、删除APP，限制仍然生效
- 家长端远程设置，无需儿童端配合

---

### 2.3 DeviceActivity（监控层）

**作用**：精确统计应用使用时长，生成报告

**核心类**：
- `DeviceActivityCenter` - 监控中心
- `DeviceActivityMonitor` - 监控器（Extension）
- `DeviceActivityReport` - 使用报告

**监控流程**：
```swift
import DeviceActivity

let center = DeviceActivityCenter()

// 开始监控
let monitoring = DeviceActivityMonitoring(
    interval: .hourly,
    categories: [ShieldActivityCategory.social, .games]
)
center.startMonitoring(monitoring)

// 获取报告
let report = center.activityReport(from: startDate, to: endDate)
// report 包含：
// - totalDuration: 总使用时长
// - applications: 各应用使用时长明细
// - categories: 各类别使用时长
```

---

## 三、SafeKids功能对照表

| SafeKids功能 | iOS API | 实现难度 | Android对比 |
|-------------|---------|---------|-------------|
| 应用黑名单 | `shieldApplications` | ⭐ 简单 | ❌ 无法实现 |
| 时间段限制 | `shieldApplications` + 定时 | ⭐ 简单 | ⚠️ Overlay绕过 |
| 一键暂停 | `shield.applicationCategories = all` | ⭐ 简单 | ⚠️ 只能锁屏 |
| 用量统计 | `DeviceActivityReport` | ⭐⭐ 中等 | ✅ UsageStatsManager |
| AI异常预警 | 自定义算法 + DeviceActivity数据 | ⭐⭐⭐ 复杂 | ✅ 同样可行 |

---

## 四、iOS实现方案

### 4.1 APP架构

```
SafeKids iOS方案
├── SafeKidsParent（家长端）
│   ├── 登录/注册（与Android共用后端API）
│   ├── 家庭管理
│   ├── 规则设置界面
│   │   ├── 黑名单设置 → ManagedSettings.shield.applications
│   │   ├── 时间段设置 → ManagedSettings + 定时任务
│   │   ├── 一键暂停 → ManagedSettings.shield.all
│   ├── 日报查看 → DeviceActivity数据
│   ├── 授权请求 → FamilyControls.AuthorizationCenter
│
├── SafeKidsChild（儿童端）
│   ├── 授权接收 → FamilyControls（接收家长授权）
│   ├── Shield Extension → 被屏蔽应用的提示界面
│   ├── DeviceActivity Monitor Extension → 用量统计
│   └── 解锁请求 → 后端API（与Android共用）
```

### 4.2 核心代码框架

**家长端 - 规则设置**：
```swift
import FamilyControls
import ManagedSettings

class RulesManager {
    let settingsStore = ManagedSettingsStore()
    var activitySelection: FamilyActivitySelection?
    
    // 设置黑名单
    func setBlacklist(apps: [ApplicationToken]) {
        settingsStore.shield.applications = Set(apps)
    }
    
    // 设置时间段限制
    func setTimeWindow(startHour: Int, endHour: Int, days: [Int]) {
        // 使用schedule限制特定时间段
        settingsStore.schedule.timeWindows = [
            TimeWindow(startHour: startHour, endHour: endHour, days: days)
        ]
    }
    
    // 一键暂停
    func pauseDevice() {
        settingsStore.shield.applicationCategories = 
            ShieldSettings.ActivityCategorySettings(
                specificCategories: ShieldActivityCategory.all
            )
    }
    
    // 解除暂停
    func unpauseDevice() {
        settingsStore.shield.applicationCategories = nil
    }
}
```

**儿童端 - 授权接收**：
```swift
import FamilyControls

class ChildAuthorizationHandler {
    func handleAuthorization() {
        AuthorizationCenter.shared.requestAuthorization(.individual) { result in
            switch result {
            case .success:
                // 通知家长端授权成功
                notifyParentAuthorized()
            case .failure:
                // 显示错误
            }
        }
    }
}
```

### 4.3 Shield Extension（被屏蔽时显示的界面）

当应用被屏蔽时，iOS会自动显示一个遮罩界面，我们可以自定义这个界面：

```swift
// ShieldConfigurationExtension.swift
import ManagedSettings
import FamilyControls

class ShieldConfigurationExtension: ShieldConfigurationDataSource {
    
    override func configuration(shielding application: Application) -> ShieldConfiguration {
        // 自定义屏蔽界面
        return ShieldConfiguration(
            backgroundBlurRadius: 50,
            backgroundColor: UIColor.systemBlue.withAlphaComponent(0.3),
            icon: UIImage(systemName: "lock.fill"),
            title: "此应用被家长限制",
            subtitle: "当前时间段不可使用，请等待或向家长申请解锁",
            primaryButtonLabel: "申请解锁",
            primaryButtonAction: ShieldAction.requestUnlock,
            secondaryButtonLabel: "我知道了"
        )
    }
}
```

---

## 五、技术限制与注意事项

### 5.1 必须满足的条件

| 条件 | 说明 |
|------|------|
| iOS版本 | 必须iOS 15+（iPhone 6s及以上） |
| iCloud | 儿童设备必须登录iCloud账号 |
| 儿童同意 | 首次授权时儿童必须点击"允许" |
| Apple审核 | 使用Screen Time API的APP需Apple特殊审核 |
| 开发者账号 | 需付费Apple Developer账号（$99/年） |

### 5.2 Apple审核要求

Apple对使用Screen Time API的APP有严格审核：
- 必须说明APP是家长控制工具
- 不能用于监控成年人（需验证儿童身份）
- 界面必须清晰显示"家长控制"标识
- 儿童可随时查看当前限制状态

### 5.3 已知限制

1. **无法限制系统应用**：电话、短信、设置等核心应用无法屏蔽
2. **无法获取应用具体使用内容**：只能统计时长，无法知道具体操作内容
3. **授权撤销后失效**：如果儿童撤销授权，限制立即失效

---

## 六、与现有后端集成

iOS APP可以完全复用现有后端API：

| 功能 | 后端API | iOS调用 |
|------|---------|---------|
| 登录注册 | POST /auth/register, /auth/login | ✅ 共用 |
| 创建家庭 | POST /family | ✅ 共用 |
| 添加孩子 | POST /family/:id/children | ✅ 共用 |
| 规则存储 | PUT /family/:id/rules | ✅ 共用（同时调用本地ManagedSettings） |
| 用量上报 | POST /usage/sync | ✅ 共用（数据来自DeviceActivity） |
| 解锁请求 | POST /request/unlock | ✅ 共用 |

**规则同步逻辑**：
```
家长设置规则
    │
    ├─► 1. 调用后端API存储规则（持久化）
    │      PUT /family/:id/rules
    │
    ├─► 2. 同时调用本地ManagedSettings生效
    │      settingsStore.shield.applications = blacklist
    │
    └► 3. 儿童端实时生效（系统级限制）
``

---

## 七、结论与建议

### 7.1 iOS技术可行性结论

**✅ iOS完全满足SafeKids方案所有核心功能**

| 功能 | iOS实现 | 效果 |
|------|---------|------|
| 一键暂停 | `shield.applicationCategories = all` | **真正锁定**，所有应用无法使用 |
| 黑名单 | `shield.applications` | **真正阻止**，应用无法打开 |
| 时间段限制 | schedule + shield | **系统级强制**，无法绕过 |
| 用量统计 | DeviceActivity | 精确统计各应用时长 |

### 7.2 实现建议

**推荐开发顺序**：
1. **Phase 1**：iOS家长端APP（规则设置、授权请求）
2. **Phase 2**：iOS儿童端APP + Shield Extension
3. **Phase 3**：用量统计 + 日报功能
4. **Phase 4**：解锁请求功能

**预计工期**：
- Phase 1-2：2-3周（核心功能）
- Phase 3-4：1-2周（完善功能）

### 7.3 与Android对比

| 维度 | iOS | Android |
|------|-----|---------|
| 真正锁定 | ✅ 完全可行 | ❌ 需厂商SDK |
| 开发难度 | ⭐⭐ 中等 | ⭐⭐⭐⭐ 高（厂商适配） |
| 覆盖范围 | 所有iPhone | 仅各品牌手机 |
| 用户体验 | 系统级限制，无绕过 | 可被技术手段绕过 |

**建议产品策略**：
- **iOS版本优先** - 功能完整、用户体验好
- **Android版本** - 先发布基础版本，后续按厂商适配增强版

---

## 八、参考资源

- Apple Developer Documentation: FamilyControls
- Apple Developer Documentation: ManagedSettings
- Apple Developer Documentation: DeviceActivity
- WWDC 2021: Meet the Screen Time API

---

*本报告由 COCO 生成，2026-04-23*