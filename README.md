# 校园跑跑 · Campus Runner

一个面向校园的跑腿平台。学生可以在微信小程序发布代取、配送需求，跑腿员接单后上传取件和送达凭证，运营人员在 Vue 管理端处理认证、派单、投诉和结算。

- **交易并发** · 同一单的竞争请求快速返回，不同订单在开启事务前限时等待。百人独立接单的本地 HTTP 实验中，三轮共 300 单均首次成交。
- **AI 应用** · 支持自然语言下单、规则检索、投诉辅助和运营问数。模型负责理解需求，Java 服务负责权限校验、定价和交易。

**[订单流程](#订单流程) · [并发与一致性](#并发与一致性) · [AI 应用](#ai-应用) · [本地实验](#本地实验) · [本地运行](#本地运行) · [源码导航](#源码导航)**

> 项目使用模拟支付和退款。钱包、冻结资金及平台收入用于业务记账，提现由管理员确认线下打款。

## 订单流程

以“帮我从驿站取一件快递，送到三号宿舍楼”为例，用户可以填写表单，也可以用自然语言生成草稿。两种入口共用同一套报价和建单服务。

```mermaid
flowchart LR
    A[确认报价] --> B[待支付]
    B -->|支付超时| X[已关闭]
    B -->|模拟支付| C[待接单]
    C -->|抢单或指派| D[取件与配送]
    D -->|提交送达凭证| E[待确认]
    E -->|确认收货| F[完成并结算]
    E -->|发起投诉| G[投诉处理中]
```

| 阶段 | 用户看到的操作 | 后端处理 |
| --- | --- | --- |
| 报价与建单 | 查看费用明细，确认下单 | 按校区、品类、距离、重量等匹配定价规则。建单时校验报价归属、有效期和输入参数，并核销报价。 |
| 支付与接单 | 用户模拟支付，跑腿员从大厅或推荐列表接单 | 支付后冻结订单资金。接单时绑定跑腿员，更新推荐状态、接单统计和订单日志。 |
| 配送 | 上传取件凭证、开始配送、上传送达凭证 | 按订单状态校验操作，记录轨迹，按需重算预计送达时间。双方可通过 WebSocket 沟通。 |
| 确认与结算 | 用户确认完成，双方互评 | 结清冻结资金，增加跑腿员钱包余额，写入钱包流水和平台收入，按评价规则更新信用记录。 |
| 取消与投诉 | 未接单前可直接取消，履约中跑腿员可申请取消，待确认时用户可投诉 | 根据订单所处阶段处理退款、恢复履约、结算或退回待确认，保留处理记录。 |

**标记送达和确认完成是两个不同的操作。** 假设订单为 8 元，按 25% 佣金举例，跑腿员标记送达后 8 元仍处于冻结状态。用户确认完成后，跑腿员钱包增加 6 元，平台记录 2 元收入。

## 并发与一致性

### 100 人抢一单，和 100 人各接一单

同一张订单只需要一名跑腿员。不同订单都可能成交，数据库繁忙时直接拒绝会让许多有效请求失败。抢单试点配置对这两种情况分别处理。

1. **入口限流**。Sentinel 限制接口请求速率、在途请求数和单用户频率。
2. **按订单竞争**。Redisson 按订单 ID 非阻塞获取锁。同单未获锁的请求快速返回竞争提示，减少不必要的数据库事务。
3. **不同订单限时等待**。单实例通过 Semaphore 允许 8 笔接单交易并行执行，另有最多 92 个请求可等待 8 秒。等待期间占用 Servlet 工作线程，尚未开启接单事务。
4. **MySQL 确认归属**。更新时同时检查版本、待接单状态、已支付、资金冻结和跑腿员为空等条件。仅当更新影响一行时，才继续绑定资金并写入相关记录。事务结束后释放许可和订单锁。

以上为有界等待试点方案，默认关闭。运行前请核对当前分支是否包含抢单准入模块及对应配置。即便 Redis 锁过期，数据库仍会校验接单条件。

### 请求超时后，怎样避免重复下单

客户端重试同一次操作时复用原 `requestId`。后端使用唯一幂等键识别请求，并保存参数摘要和成功响应。相同请求可取回首次结果，复用请求号却更换报价会被拒绝。若建单事务回滚，幂等占位随之一同回滚。

### 支付和超时关单同时发生时，谁生效

创建订单时，系统在同一 MySQL 事务内保存订单、超时任务与 Outbox 事件。发布器扫描待发送事件并向 RocketMQ 发送定时消息。消费者收到消息后回查任务和订单，支付与关单都按旧版本及合法状态执行条件更新。

- 支付先提交，关单任务跳过。关单先提交，后到的支付请求被拒绝。
- 消息过早到达时，修复后的消费者保存后续投递安排，避免把仍需处理的任务提前记为成功。
- 发布器校验发送状态与消息 ID。回执不确定时保留重试资格，消费端通过业务消息键和订单状态防止重复关单。

## AI 应用

| 场景 | 处理流程 | 业务边界 |
| --- | --- | --- |
| 自然语言下单 | DeepSeek 提取需求，后端匹配校区地点和本人地址，缺项时多轮追问 | 模型生成草稿。定价服务计算金额，用户确认后校验草稿版本和报价，再建单。 |
| 知识库与客服 | 规则文档分块，经 Ollama 调用 BGE-M3 生成向量，写入 Qdrant。客服检索原文并保存回答引用 | 查询关联订单前校验归属，用户可申请转人工。 |
| 运营问数 | 模型生成结构化查询计划，Java 执行器返回聚合结果，模型据此生成分析 | 后端校验指标白名单、管理员权限、校区和时间范围，记录工具调用。模型不直接执行 SQL。 |
| 投诉辅助 | 汇总订单时间线、凭证、脱敏对话和相关规则，生成处理建议 | 后端校验建议动作，退款与结算由管理员裁决。 |

例如，运营人员选择校区和日期后询问“本周创建了多少订单，取消率是多少？”，系统会在已注册的指标中选择建单量和取消率，分别查询后再生成解释。后台还支持完成量、平均接单时长、平台收入和投诉量。

## 本地实验

### 抢单 HTTP 压测

使用 JMeter 调用实际 HTTP 接口，后端连接独立 MySQL 和 Redis。每个场景执行三轮，每轮 100 名跑腿员同时发起请求。下表为启用有界等待后的试点结果，未使用客户端补发或服务端事务自动重试。

| 每轮场景 | 三轮请求数 | 成交订单数 / 目标订单数 | 全部请求 P95 | 成交请求 P95 |
| --- | ---: | ---: | ---: | ---: |
| 100 人抢 1 单 | 300 | 3 / 3 | 197 ms | 1,156 ms |
| 100 人抢 10 单 | 300 | 30 / 30 | 762 ms | 1,683 ms |
| 100 人各接 1 单 | 300 | 300 / 300 | 6,115 ms | 6,115 ms |

同单场景有 297 个请求快速返回竞争提示，三笔成交分别耗时 967、1,024、1,156 ms。独立百单场景中，限时等待让三轮订单都能首次成交，代价是部分请求需要等待数秒。

### MySQL 死锁排查

结合 InnoDB 死锁图、锁等待关系及实际 SQL 的执行计划，分别定位了两条路径。以下为本地 Service 层独立对照，每组均未启用事务重试。

| 问题 | 修复 | 每个版本的请求数 | 死锁次数，修复前 → 修复后 |
| --- | --- | ---: | ---: |
| 重复下单时，多个事务先持有共享锁，回读响应时又竞争排他锁 | 只读回放分支改用 `FOR SHARE` | 1,762 | 433 → 0 |
| 接单成功方持有订单锁，回写幂等快照时又等待竞争方的状态索引记录 | 对该更新使用 `FORCE INDEX (uk_idempotent_key)`，按唯一键定位 | 6,100 | 35 → 0 |

**实验范围**

HTTP 结果来自本地短时并发实验，隔离了真实 MQ 发布和外部 AI 调用。死锁对照使用 MySQL 8.0、可重复读隔离级别及最多 4 条数据库连接。数据仅反映所测场景，不能推算生产持续吞吐或万人并发容量。消息故障测试使用受控发送替身，未覆盖真实 Broker 的刷盘、复制和重投。

## 本地运行

以下命令以三个子项目位于同一仓库根目录为例。

```text
campus-runner/
├── campus-runner-backend/       Spring Boot 服务、数据库迁移和测试
├── campus-runner-admin/         Vue 运营管理端
└── campus-runner-miniapp-base/  微信小程序，包含发布和接单两种角色
```

### 1. 准备环境

| 组件 | 用途 |
| --- | --- |
| JDK 21、Maven 3.9 | Spring Boot 3.5、MyBatis-Plus、Sa-Token |
| MySQL 8、Redis 7 | 交易数据、登录会话与业务缓存 |
| RocketMQ 5.x | 超时关单、自动派单、知识索引等异步任务 |
| Node.js 18+、pnpm 8.1+ | Vue 3、TypeScript、Element Plus 管理端 |
| 微信开发者工具 | 导入和调试原生微信小程序 |
| DeepSeek、Ollama、BGE-M3、Qdrant | 按需启用模型调用和向量检索 |

> **数据库初始化前提**  
> 当前 `V1__foundation_baseline.sql` 只执行 `SELECT 1`。仅运行 Flyway 增量脚本无法从空库创建全部核心业务表。首次部署需先准备与代码版本匹配的基础库和迁移记录，核对已有表与待执行迁移，避免重复建表。演示下单还需准备学校、校区、地点、服务分类和定价规则等基础数据。

### 2. 启动后端

请使用独立开发库和测试用 Redis、RocketMQ。通过终端环境变量或 IDE 的运行配置提供以下参数，敏感值保存在本地。

| 配置项 | 说明 |
| --- | --- |
| `SPRING_PROFILES_ACTIVE`、`SERVER_PORT` | 开发环境使用 `dev`，默认端口 `8080` |
| `MYSQL_HOST`、`MYSQL_PORT`、`MYSQL_DATABASE`、`MYSQL_USERNAME`、`MYSQL_PASSWORD` | MySQL 连接信息 |
| `REDIS_HOST`、`REDIS_PORT`、`REDIS_DATABASE`、`REDIS_PASSWORD` | Redis 连接信息 |
| `ROCKETMQ_NAME_SERVER` | 设置为开发环境可访问的 NameServer 地址，确保应用可连接 Broker |
| `WITHDRAW_ACCOUNT_AES_KEY` | 启用提现账号加密时配置，使用 Base64 编码的密钥 |

在仓库根目录启动服务。

```bash
cd campus-runner-backend
mvn spring-boot:run
```

启动后访问 `http://localhost:8080/app-api/v1/health`，响应数据应包含 `app-api ok`。管理端健康检查位于 `/admin-api/v1/health`，开发环境接口文档位于 `/swagger-ui.html`。

### 3. 启动管理端和小程序

另开终端，在仓库根目录执行以下命令。

```bash
cd campus-runner-admin
pnpm install
pnpm dev
```

管理端默认访问 `http://localhost:4000`，Vite 将 `/admin-api` 转发到本机后端。若后端更换端口，请同步调整代理目标。

用微信开发者工具导入 `campus-runner-miniapp-base`，配置自己的 AppID。检查 [小程序接口地址](./campus-runner-miniapp-base/constants/api.js)，开发工具默认连接 `http://localhost:8080/app-api/v1`，真机调试需换成设备可访问的服务地址。

`dev` 环境的微信登录模拟实现固定返回同一个 openid。演示“甲发布、乙接单”时需准备两个独立身份，并为接单账号完成跑腿员认证。仅更换登录 code 无法模拟两个用户。

### 4. 验证 AI 业务规则

在后端目录执行下列单元测试，可检查下单确认时的字段限制，以及投诉建议动作和置信度校验。

```bash
mvn "-Dtest=AiOrderSlotResolverTest,AiComplaintResultValidatorTest" test
```

如需运行实际 AI 功能，请配置模型访问凭据及 Ollama、Qdrant 的服务地址，准备 BGE-M3 模型，发布知识文档并等待索引完成。

## 源码导航

| 想了解什么 | 从这里开始 |
| --- | --- |
| 小程序如何先报价再下单 | [订单创建页](./campus-runner-miniapp-base/pages/order-create/order-create.js) · [定价引擎](./campus-runner-backend/src/main/java/com/campus/runner/modules/pricing/engine/PricingEngine.java) |
| 如何处理重复请求与并发接单 | [幂等服务](./campus-runner-backend/src/main/java/com/campus/runner/modules/idempotent/service/IdempotentService.java) · [跑腿员订单服务](./campus-runner-backend/src/main/java/com/campus/runner/modules/order/service/impl/AppRunnerOrderServiceImpl.java) |
| 支付、资金冻结与确认结算 | [订单服务](./campus-runner-backend/src/main/java/com/campus/runner/modules/order/service/impl/AppOrderServiceImpl.java) · [订单状态枚举](./campus-runner-backend/src/main/java/com/campus/runner/modules/order/enums/OrderStatusEnum.java) |
| 如何投递消息和处理超时 | [Outbox 发布器](./campus-runner-backend/src/main/java/com/campus/runner/modules/timeout/service/impl/OutboxEventPublishServiceImpl.java) · [超时消费者](./campus-runner-backend/src/main/java/com/campus/runner/modules/timeout/service/impl/OrderTimeoutConsumeServiceImpl.java) |
| AI 如何复用交易接口 | [智能下单页面](./campus-runner-miniapp-base/pages/ai-order/create.js) · [草稿与建单服务](./campus-runner-backend/src/main/java/com/campus/runner/modules/ai/service/impl/AppAiOrderServiceImpl.java) |
| 如何做知识检索和运营问数 | [知识索引](./campus-runner-backend/src/main/java/com/campus/runner/modules/ai/service/impl/AiKnowledgeIndexConsumeServiceImpl.java) · [问数编排](./campus-runner-backend/src/main/java/com/campus/runner/modules/ai/operations/orchestration/OpsAiQueryOrchestrator.java) · [管理端问数页面](./campus-runner-admin/src/views/AdminAi/Operations.vue) |

管理端基于 vue-element-plus-admin 二次开发，原模板许可见 [管理端 LICENSE](./campus-runner-admin/LICENSE)。
