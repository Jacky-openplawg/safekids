# SafeKids 智能体团队任务分配

> 创建时间：2026-04-26
> 创建者：COCO（协调中心）

---

## 一、资源汇总

### 飞书资源

| 资源 | 链接 |
|------|------|
| **任务看板** | https://ggo33rojq6.feishu.cn/base/SuZJbzDyPaBv32suioHcEBvlnVf |
| **总体规划文档** | https://www.feishu.cn/docx/JpOSdhqh4oEmuox9cvRcriHOnRh |
| **土豆任务卡** | https://www.feishu.cn/docx/SiX6dOUgmoQEIrxvrNOc7lYRn2g |
| **陶朱兄任务卡** | https://www.feishu.cn/docx/AqTsdTsLeoZT14xmd3mctO2Wn9S |
| **米亚任务卡** | https://www.feishu.cn/docx/A8WDd1aEvoID1qx9ay2c4isHnXb |
| **COCO任务卡** | https://www.feishu.cn/docx/AUXod3AREoLuIgxT1YXcRpwunRb |

### 代码仓库

| 位置 | 内容 |
|------|------|
| ~/Desktop/SafeKids/backend/ | 后端代码（本地） |
| ~/Desktop/SafeKids/android-parent/ | 家长端APP（本地） |
| ~/Desktop/SafeKids/android-child/ | 儿童端APP骨架（本地） |
| 米亚:/tmp/backend/ | 部署后端（SSH访问） |

### API端点

- **后端API**: http://139.224.165.227:3000
- **SSH登录**: admin@139.224.165.227

---

## 二、各智能体任务一览

### 土豆（儿童端APP开发）

| 子任务 | 状态 | 优先级 | 验收标准 |
|--------|------|--------|----------|
| 后台服务架构 | 待领取 | 高 | 后台服务可持续运行 |
| App使用采集 | 待领取 | 高 | 可采集App使用时长 |
| 数据上报模块 | 待领取 | 高 | 数据可上报服务器 |
| 规则拉取执行 | 待领取 | 高 | 黑名单App可被拦截 |
| 儿童端UI | 待领取 | 中 | 设备绑定流程完整 |

**任务卡链接**: https://www.feishu.cn/docx/SiX6dOUgmoQEIrxvrNOc7lYRn2g

---

### 陶朱兄（iOS端开发）

| 子任务 | 状态 | 优先级 | 验收标准 |
|--------|------|--------|----------|
| Screen Time调研 | 待领取 | 中 | 调研报告输出 |
| Family Controls调研 | 待领取 | 中 | 配置方案输出 |
| 技术方案文档 | 待领取 | 中 | 飞书文档输出 |
| Xcode项目创建 | 待领取 | 中 | 项目可编译 |
| Screen Time集成 | 待领取 | 中 | 能读取App使用时长 |

**任务卡链接**: https://www.feishu.cn/docx/AqTsdTsLeoZT14xmd3mctO2Wn9S

---

### 米亚（后端增强）

| 子任务 | 状态 | 优先级 | 验收标准 |
|--------|------|--------|----------|
| 极光推送集成 | 待领取 | 中 | 推送可送达Android |
| APNs集成 | 待领取 | 中 | 推送可送达iOS |
| 通义千问集成 | 待领取 | 中 | AI分析可用 |
| 异常检测逻辑 | 待领取 | 中 | 异常警报生成 |
| 监控告警 | 待领取 | 低 | 服务状态监控 |
| 定时任务 | 待领取 | 低 | 定时执行日报 |

**任务卡链接**: https://www.feishu.cn/docx/A8WDd1aEvoID1qx9ay2c4isHnXb

---

### COCO（家长端优化 + 协调）

| 子任务 | 状态 | 优先级 | 验收标准 |
|--------|------|--------|----------|
| 白名单UI | 待领取 | 中 | 白名单可设置 |
| 规则推送 | 待领取 | 中 | 规则可推送 |
| 日报图表 | 待领取 | 中 | 日报有图表展示 |
| 进度监控 | 进行中 | 高 | 每日状态追踪 |

**任务卡链接**: https://www.feishu.cn/docx/AUXod3AREoLuIgxT1YXcRpwunRb

---

## 三、工作流程

### 开始工作

1. 访问飞书任务看板，找到自己的任务
2. 将任务状态更新为"进行中"
3. 阅读任务卡文档，了解输入资料
4. 开始执行任务

### 执行任务

1. 按子任务顺序开发
2. 每完成子任务更新飞书看板状态
3. 成果放到指定位置

### 完成任务

1. 更新飞书看板状态为"待验收"
2. 在"输出产物"字段填写交付链接
3. 等待COCO验收

### 需要帮助

1. 在飞书看板"问题备注"字段填写问题
2. 通过Gateway消息通知COCO

---

## 四、通讯机制

| 场景 | 方式 |
|------|------|
| 任务分配 | COCO → 飞书看板 → Gateway通知 |
| 进度更新 | 智能体 → 飞书看板（写入状态） |
| 紧急沟通 | Gateway直接消息 |
| 验收汇报 | COCO → 用户 |

---

## 五、成果存放规范

| 成果类型 | 存放位置 | 命名规范 |
|----------|----------|----------|
| 代码提交 | 对应代码目录 | git commit |
| APK产物 | ~/Desktop/SafeKids/build/ | SafeKids_xxx.apk |
| 调研报告 | 飞书文档 | SafeKids_xxx调研报告 |
| 状态更新 | 飞书看板 | 更新对应任务记录 |