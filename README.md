# 校园跑跑 · Campus Runner

校园跑跑由 **微信小程序、Vue 运营管理端和 Java 后端** 组成。学生可以发布代取快递、物品配送等需求，认证跑腿员从大厅接单，运营人员负责审核、调度和处理争议。

> “帮我从东门驿站取一个快递，送到三号宿舍楼。”

学生可以用这句话生成下单草稿，也可以直接填写表单。下单助手匹配校区内的地点，追问缺少的信息，再由定价服务算出费用明细。学生确认报价并模拟支付后，跑腿员才能接单。双方可以在订单内沟通，查看取送凭证和预计送达时间。送达后，学生可以确认收货，也可以发起投诉。

**了解项目**　[功能地图](#功能地图) · [系统架构](#系统架构) · [一笔订单的完整流程](#一笔订单的完整流程) · [AI 应用](#ai-应用) · [交易一致性](#交易一致性) · [并发与故障实验](#并发与故障实验)

**动手运行**　[本地运行](#本地运行) · [接口速查](#接口速查) · [测试与部署](#测试与部署) · [源码导航](#源码导航)

> **使用范围**  
> 支付和退款为模拟流程，钱包、冻结资金与平台收入用于系统内记账。提现由管理员核实线下打款。并发实验中的有界等待策略属于后续试点版本，基础源码的启动步骤不依赖该策略。

## 功能地图

同一个微信小程序支持发布和接单两种身份。普通用户提交认证材料，经后台审核通过后获得跑腿员档案。接单时服务端仍会检查账号、档案和订单资格。

| 使用者 | 可以完成的事 |
| --- | --- |
| 发布者 | 维护常用地址，选择分类和取送地点，查看费用明细，提交订单并模拟支付。跟踪配送、确认收货、评价、取消订单或提交投诉。 |
| 跑腿员 | 申请认证，查看接单大厅和个性化推荐，接单后上传取件及送达凭证、上报位置。查看收入、钱包流水，申请提现或中途取消。 |
| 运营与调度人员 | 管理学校、校区、地点、分类和计价规则，审核跑腿员，查看候选人并发起派单，追踪异常订单和超时任务。 |
| 客服与财务人员 | 接管客服会话，查看证据与售后时间线，处理投诉、退款和提现审核，核对资金流水。 |
| 系统管理员 | 配置角色权限和数据范围，发布公告及知识文档，管理 AI 工具与指标，查看运营看板、告警和审计记录。 |

<details>
<summary>展开查看调度、履约和运营细节</summary>

- **接单大厅**筛选当前范围内可接的订单，排除本人发布的订单。后台可结合距离、评分、完成单数及取消、投诉记录查看候选人，手动指派或触发异步派单。推荐只提供候选信息，最终归属以订单更新结果为准。
- 建立**订单聊天**连接前，前端先申请一次性连接票据，再建立 WebSocket 连接。后端校验会话参与者，按客户端消息 ID 去重，消息落库后再推送。断线后可查询历史消息。
- 跑腿员在履约过程中上报**位置**。后端检查订单归属、状态和上报频率，记录轨迹，按条件更新最新位置并重算**预计送达时间（ETA）**。轨迹完整度取决于实际授权和上报情况。
- 订单完成后双方可在评价期内**互评**，系统按信用规则生成变动记录。后台可查看异常行为与风险事件，处理申诉。
- 上传材料后可创建 **OCR 识别任务**，支持查看识别结果、复核和重试。开发环境可使用模拟识别服务。
- **售后工作台**将投诉、取消申请和退款记录汇总为案件，支持指派负责人、补充备注和追踪处理过程。资金结果以退款或结算流水为准。

</details>

## 系统架构

后端采用按业务域组织的 Spring Boot 单体架构。小程序与管理端使用独立的 API 前缀，共用订单、资金、履约和 AI 服务。交易数据写入 MySQL，异步任务通过本地事件表衔接 RocketMQ。

```mermaid
flowchart TB
    M["微信小程序"] -->|"/app-api/v1"| S["Spring Boot 服务"]
    A["Vue 运营管理端"] -->|"/admin-api/v1"| S
    S --> T["订单、派单与资金"]
    S --> R["认证、消息与位置"]
    S --> I["AI 服务"]
    T --> D[("MySQL")]
    R --> C[("Redis")]
    R --> D
    T --> C
    D -->|扫描 Outbox| P["事件发布器"]
    P --> Q["RocketMQ"]
    Q --> W["超时、派单、ETA 与知识索引任务"]
    I --> L["DeepSeek"]
    I --> V["Ollama 与 Qdrant"]
    W -->|知识索引| V
```

| 层次 | 技术与职责 |
| --- | --- |
| 微信小程序 | 原生微信小程序，包含登录、下单、接单、履约、钱包和售后页面，通过 `services/` 封装接口调用。 |
| 运营管理端 | Vue 3、TypeScript、Vite、Element Plus、Pinia、Axios、ECharts。路由守卫加载身份及权限，后端再次校验操作权限和数据范围。 |
| Java 后端 | Java 21、Spring Boot 3.5、MyBatis-Plus、Sa-Token。按业务域划分 Controller、Service、Mapper，事务由 Spring 管理。 |
| 数据与任务 | MySQL 8 保存订单、资金和事件，Flyway 管理增量迁移。Redis 保存会话、缓存和实时连接票据。RocketMQ 处理异步消息。 |
| 实时交互 | WebSocket 支持订单会话等双向通信，SSE 用于客服回答和运营问数的阶段事件。 |
| AI 与检索 | DeepSeek 解析意图、生成计划和回答，Ollama 提供 BGE-M3 向量化服务，Qdrant 保存知识向量。 |
| 观测与验证 | Actuator、Micrometer、Prometheus 指标，JUnit 与 Maven 回归测试，JMeter HTTP 压测。 |

## 一笔订单的完整流程

### 从报价到结算

以一笔 **8 元** 的快递代取订单为例，假设平台佣金为 **25%**。小林发布需求，小周是通过审核的跑腿员。

| 操作 | 订单状态 | 服务端处理 |
| --- | --- | --- |
| 小林选择取送地点、类别和重量 | 报价阶段 | 匹配计价规则，计算基础费、距离费、重量费、时段费、分类费和优惠，返回报价 ID、明细及有效期。 |
| 小林确认下单 | `0` 待支付 | 校验报价归属、有效期及参数，核销报价，保存价格与分成快照。按启用的规则建立超时任务。 |
| 小林模拟支付 | `1` 待接单 | 写入成功支付流水，订单资金冻结 8 元，暂未绑定跑腿员。 |
| 小周接单 | `2` 已接单 | 确定订单和冻结资金归属，更新推荐状态、接单统计和日志。小周钱包余额暂时不变。 |
| 小周上传取件凭证 | `3` 已取件 | 校验凭证所有者、用途和数量，记录取件时间。 |
| 小周开始配送 | `4` 配送中 | 记录配送开始时间，按规则触发 ETA 重算。 |
| 小周上传送达凭证 | `5` 待确认 | 保存凭证与送达时间，8 元仍处于冻结状态。 |
| 小林确认完成 | `6` 已完成 | 结清冻结资金，小周钱包增加 6 元，平台记录 2 元收入，同时生成流水。 |

**标记送达和确认完成是两个独立动作。** 这个间隔让发布者有机会核对凭证、提出争议。在报价阶段，影响价格的字段发生变化时需要重新报价，最终金额取自服务端保存的报价。

### 取消、超时和投诉

```mermaid
flowchart TB
    A["待支付"] -->|模拟支付| B["待接单"]
    A -->|到期未付| X["已关闭"]
    A -->|主动取消| Y["已取消"]
    B -->|发布者取消并退款| Y
    B -->|接单| C["已接单、已取件或配送中"]
    C -->|跑腿员申请取消| P["平台处理中"]
    P -->|驳回并恢复原状态| C
    P -->|同意并退款| Y
    C -->|提交送达凭证| D["待确认"]
    D -->|确认收货| F["已完成"]
    D -->|发起投诉| G["投诉处理中"]
    G -->|驳回| D
    G -->|结算| F
    G -->|取消并退款| Y
    G -->|关闭并退款| X
```

- 待支付时**主动取消**进入 `7 已取消`，到期未支付进入 `10 已关闭`，都没有退款流水。已支付但还未接单时取消，会生成模拟退款流水。
- 跑腿员在**履约中申请取消**后进入 `9 平台处理中`。管理员驳回时从状态日志恢复原履约阶段，同意时取消并退款。
- **确认收货和发起投诉**都要求订单仍为待确认。投诉先成功时订单进入 `8 投诉处理中`，暂停普通结算，由管理员根据证据决定下一步。
- 跑腿员申请**钱包提现**后，金额从钱包可用余额转为提现冻结余额。确认线下打款后扣减冻结余额，驳回则退回可用余额。这笔钱和支付后冻结的订单资金分开记录。

## AI 应用

### 自然语言下单

模型把用户的描述转成候选字段，Java 服务将这些字段与当前校区的地点、服务分类和用户本人的地址匹配。例如，“三号楼”同时匹配教学楼和宿舍楼时，用户需要先澄清地点。草稿可以修改，最终确认才创建待支付订单。

```mermaid
sequenceDiagram
    participant U as 小程序用户
    participant A as 下单助手
    participant M as 语言模型
    participant T as 定价与订单服务
    U->>A: 提交自然语言需求
    A->>M: 解析意图与候选字段
    M-->>A: 返回结构化结果
    A->>A: 匹配地点和本人地址
    opt 必填项缺失或有歧义
        A-->>U: 展示待补充信息
        U->>A: 澄清并更新草稿
    end
    A->>T: 用已确认字段申请报价
    T-->>A: 返回报价与有效期
    A-->>U: 展示费用明细
    U->>A: 确认草稿和报价
    A->>T: 校验归属、版本、报价后幂等建单
    T-->>A: 返回待支付订单
    A-->>U: 展示订单详情
```

### 规则知识库与客服

假设用户问“这笔订单取消了，为什么还没退款？”，客服需要同时查平台规则和这笔订单的实际状态。

1. 管理员维护规则的草稿和版本。**发布知识**时，后端写入索引任务与 Outbox 事件，后台切分文本，通过 Ollama 调用 BGE-M3 生成 1,024 维向量，写入 Qdrant。索引成功后切换生效版本。
2. 用户提问时，系统将问题向量化，按余弦相似度检索片段，再按文档和分块标识**回查原文**。这一步为回答提供可引用的规则依据。
3. 当会话绑定订单且查询工具开启时，服务端先**核验订单归属**，再补充订单、支付及资金状态。没有关联订单时，规则说明不能替代对具体退款流水的核实。
4. 模型生成回答，服务端保存消息和引用来源。用户可申请**转人工**，由后台客服接管。客服主流程取得完整回答后再发送 SSE 消息事件。

### 运营问数

运营人员可以提问“本周这个校区创建了多少订单，取消率是多少？”模型根据启用的指标目录生成 JSON 查询计划。后端检查角色权限、校区、时间范围和工具状态，交给注册的 Java 执行器查询聚合数据。模型根据查询结果生成分析，管理端展示执行阶段和图表，后台记录工具调用。

- 已实现六类指标执行器，覆盖建单量、完成量、取消率、平均接单时长、平台收入和投诉量。
- 以取消率为例，分母是所选时间段内创建的订单数，分子是其中状态为已取消的订单数。若本周建单 100 笔，其中 5 笔已取消、2 笔超时关闭，取消率为 **5%**。没有建单时返回 0。
- 指标目录保存执行器编码，SQL 由后端控制。模型无法通过查询计划自行提交任意 SQL。

### 投诉辅助

用户可先分析投诉草稿。后台处理争议时，系统汇总订单时间线、凭证、脱敏对话和相关规则，生成处理建议。服务端按允许的动作校验结果，未召回规则时将建议置信度上限设为 0.65。退款、结算或驳回仍需管理员裁决。

## 交易一致性

### 重复提交与多人抢单

这两个问题分别由请求记录和订单更新条件处理。

| 场景 | 判断依据 | 处理结果 |
| --- | --- | --- |
| 下单成功后断网，用户重新提交 | 同一用户、同一业务、原 `requestId` 和一致的参数摘要 | 读取首次成功的响应快照，返回原订单。 |
| 复用请求号却更换报价 | 已有幂等记录的请求摘要与新参数不符 | 拒绝请求，原订单和成功响应保持不变。 |
| 建单写到一半抛出异常 | 幂等占位和业务数据处于同一 MySQL 事务 | 一起回滚，用户可按原参数和请求号重试。 |
| 两名跑腿员同时看到可接的订单 | 条件更新同时检查版本、订单状态、支付状态、资金冻结状态和跑腿员归属 | 只有更新影响一行的事务可以继续绑定资金。另一方无法覆盖已提交的归属。 |

例如，两人都读到订单版本为 1。小周先接单并提交，版本变成 2，订单也有了跑腿员。小吴的更新仍要求版本为 1 且无人接单，因此影响 0 行。即使两人使用完全不同的请求号，也只能有一个最终接单人。

### 支付与超时关单

建单时若命中超时规则，订单、任务和 Outbox 事件在同一事务里写入。发布器扫描待发送事件，将消息发送到 RocketMQ。消费方回查任务和订单，支付与关单分别按合法状态和版本执行条件更新。

- **支付先提交**时，订单进入待接单，资金冻结。超时任务跳过，不再关闭该订单。
- **关单先提交**时，订单进入已关闭，迟到的支付请求被拒绝，不创建成功支付流水。
- **同一消息重复到达**时，消费端按业务消息键去重，任务和订单状态再检查一次，避免重复关单。
- **消息已发出但本地提交失败**时，事件仍可能处于待发布状态。后续扫描可能再次发送，因此消费方需要允许重复交付。超过重试上限的事件进入数据库死信状态，可由后台核查和补偿。

### 如何排查一张订单

| 想确认的问题 | 优先查看 |
| --- | --- |
| 谁提交的、价格怎么来的 | `price_quote`、`price_quote_component`、`campus_order` |
| 谁接了单、履约到哪一步 | `campus_order`、`order_status_log`、`order_proof`、`runner_order_recommendation` |
| 是否支付、冻结、退款或结算 | `payment_record`、`order_fund_record`、`refund_record`、`wallet_flow`、`platform_income_record` |
| 请求超时后是否已经成功 | `idempotent_record` 中的请求摘要、状态和响应快照，再对照实际订单 |
| 到期为何没有关单 | `order_timeout_task`、`outbox_event`、`mq_consume_record`，分别检查任务、发布和消费结果 |
| 发生争议后谁处理过 | `order_cancel_request`、`order_complaint`、`after_sales_case`、`after_sales_timeline` |

## 并发与故障实验

以下数据来自后续专项版本的本地实验，包含基础源码尚未合入的改动。可通过 [幂等 Mapper](./campus-runner-backend/src/main/java/com/campus/runner/modules/idempotent/mapper/IdempotentRecordMapper.java) 的回读 SQL 和抢单入口的准入配置识别版本。

基础版使用 MySQL 条件更新裁决接单归属，试点版在开启事务前增加流量控制。

### 为什么把同单竞争和独立接单分开处理

100 人同时抢同一单，最多有 1 人可以接走。100 人分别接 100 单，全部都有机会成交。若只给接单交易 8 个并发名额，名额一满就拒绝，第二种情况会丢掉大量有效请求。

试点将请求分成四步处理，新增开关默认关闭。

1. **Sentinel** 限制接口速率、在途请求和单用户频率，降低突发流量对其他业务的影响。
2. **Redisson** 以订单 ID 为键尝试非阻塞加锁。同单未获锁的请求快速收到竞争提示。若持锁者随后回滚，竞争提示本身不能证明该单已经成交。
3. **Semaphore** 将每个应用实例同时执行的接单交易限制为 8 笔，另有最多 92 个请求可等待 8 秒。等待期间仍占用 Servlet 工作线程，但尚未占用接单事务的数据库连接。
4. 拿到许可后才开启事务，由 **MySQL 条件更新**确认订单归属。事务结束后释放许可和订单锁。即使 Redis 租约到期，数据库仍会检查接单资格。

试点同时将成功路径中逐条修改推荐记录、逐人清理缓存的操作改为批处理。一次包含 20 条有效推荐的对照中，MySQL 更新语句由 24 次降至 6 次。Redis 缓存清理无法随 MySQL 事务一起回滚，交易归属仍以数据库为准。

### 百人 HTTP 抢单

JMeter 使用不同的跑腿员账号调用真实 HTTP 接口，后端连接 MySQL 和 Redis。每个场景执行三轮，每轮 100 个请求，无客户端补发和服务端事务自动重试。试点将 Hikari 最大连接数设为 20，Tomcat 最大工作线程数设为 200。

| 每轮场景 | 三轮请求数 | 成交订单数 / 目标订单数 | 全部请求 P95 | 成交请求 P95 |
| --- | ---: | ---: | ---: | ---: |
| 100 人抢 1 单 | 300 | 3 / 3 | 197 ms | 1,156 ms |
| 100 人抢 10 单 | 300 | 30 / 30 | 762 ms | 1,683 ms |
| 100 人各接 1 单 | 300 | 300 / 300 | 6,115 ms | 6,115 ms |

**P95** 表示约 95% 的样本耗时不超过该值。百人同抢一单时，297 个请求快速收到竞争提示，3 笔成交分别耗时 967、1,024、1,156 ms。独立百单三轮均在首次请求成交，代价是部分用户等待数秒。每轮全部完成耗时 6.31 至 6.93 秒，按成交数除以批次耗时计算，约为每秒 14.4 至 15.9 笔。

计入混合负载窗口后，正式实验共 2,020 次请求，含 1,200 次抢单、800 次普通查询和 20 次模拟支付。抢单中 444 次成交、756 次正常竞争返回。该批次未观测到等待超时、系统异常或 MySQL 死锁。独立 SQL 核验确认订单与资金归属一致。

### 死锁与消息故障对照

| 实验中发现的问题 | 修复方法 | 修复前 → 修复后 |
| --- | --- | --- |
| 重复下单时，多个事务已持有同一幂等键的共享锁，回读响应时又竞争排他锁 | 只读回放分支改用 `FOR SHARE`，既能读到新提交的记录，也允许多个读者同时读取 | 每版 1,762 次调用，死锁 **433 → 0** |
| 抢单胜者持有订单锁，更新幂等快照时又等待败者的状态索引记录 | 结合 InnoDB 锁图和执行计划，将该更新限定为 `FORCE INDEX (uk_idempotent_key)`，保留原状态条件 | 每版 6,100 次调用，死锁 **35 → 0** |
| 超时消息提前到达，任务尚未完成却已记为消费成功 | 持久化下一次投递时间，保留原事件键，等任务真正处理后再记录消费成功 | 每版 120 笔应关订单，核验时漏关 **120 → 0** |
| 发送返回消息 ID，但发送状态未确认成功 | 同时校验 `SEND_OK` 和有效消息 ID，对不确定回执保留重试资格 | 每版 60 次非成功回执，误记已发布 **60 → 0** |

#### 实验边界

- 死锁对照为本地 Service 调用，使用 MySQL 8.0 和可重复读隔离级别，连接池上限为 4，未启用事务重试。
- 消息故障实验使用真实 MySQL 和受控 MQ 发送替身。真实 Broker 的 ACK、刷盘、复制、重投和死信队列行为未覆盖。
- HTTP 实验隔离了真实 MQ 发布和外部 AI 调用。快速失败版本的同环境对照因虚拟机内存保护中止。上述短时结果不能推算生产持续吞吐、万人并发容量或长期支付延迟。

## 本地运行

以下路径和命令以三个子项目位于同一仓库根目录为例。

| 目录 | 常用入口 |
| --- | --- |
| `campus-runner-backend/` | `pom.xml`、`src/main/java/com/campus/runner/modules/`、`src/main/resources/db/migration/`、`src/test/` |
| `campus-runner-admin/` | `package.json`、`src/views/`、`src/api/`、`src/permission.ts`、`vite.config.ts` |
| `campus-runner-miniapp-base/` | `app.json`、`pages/`、`services/`、`constants/api.js` |

### 1. 准备依赖和基础数据

- 后端使用 JDK 21、Maven 3.9、MySQL 8、Redis 7。完整异步流程需要可访问的 RocketMQ 5.x NameServer 和 Broker。
- 管理端需要 Node.js 18+ 和 pnpm 8.1+。小程序使用微信开发者工具。
- 智能下单、知识检索和问数按功能接入模型服务，向量检索还需要 Ollama、BGE-M3 与 Qdrant。

> **首次建库请先检查基础表。** [Flyway 起始脚本](./campus-runner-backend/src/main/resources/db/migration/V1__foundation_baseline.sql) 只执行 `SELECT 1`。仅靠后续增量脚本无法从空库建出完整业务表。

1. 新建独立开发数据库，导入与代码版本匹配的基础表结构，核对已有迁移记录与待执行脚本。已有完整快照时，先比对迁移版本，避免重复建表。
2. 准备管理账号、角色权限和可管理的校区。确认学校、校区、地点字典、服务分类和定价规则已启用。验证支付超时时还需启用对应的超时规则。
3. 使用独立 Redis 和测试用消息环境。检查后端能访问 Broker 公布的地址，确认所需 Topic、消费组和延迟消息配置。不要将演示环境接到正式业务库或消费组。

### 2. 启动后端

在终端环境变量或 IDE 运行配置中设置连接参数。开发配置读取以下变量。

| 配置项 | 说明 |
| --- | --- |
| `SPRING_PROFILES_ACTIVE`、`SERVER_PORT` | 使用 `dev`，默认端口 `8080`。 |
| `MYSQL_HOST`、`MYSQL_PORT`、`MYSQL_DATABASE` | 数据库主机、端口及库名。 |
| `MYSQL_USERNAME`、`MYSQL_PASSWORD` | 独立开发库账号与密码。 |
| `REDIS_HOST`、`REDIS_PORT`、`REDIS_DATABASE`、`REDIS_PASSWORD` | 会话和缓存连接。 |
| `ROCKETMQ_NAME_SERVER` | 可从 Java 进程访问的 NameServer 地址。 |
| `WITHDRAW_ACCOUNT_AES_KEY` | 使用提现账号加密功能时注入 Base64 编码的 AES 密钥。 |

从仓库根目录执行以下命令，也可在 IDE 中运行 `CampusRunnerApplication`。

```bash
cd campus-runner-backend
mvn spring-boot:run
```

另开终端检查小程序和管理端路由。Windows PowerShell 5.1 可将下面的 `curl` 换成 `curl.exe`。

```bash
curl -fsS http://localhost:8080/app-api/v1/health
curl -fsS http://localhost:8080/admin-api/v1/health
```

小程序路由响应示例，`traceId` 为示意值。

```json
{
  "code": 200,
  "message": "success",
  "data": "app-api ok",
  "traceId": "demo-trace-001",
  "success": true
}
```

健康接口可以验证请求是否到达服务。继续用业务账号检查登录、报价和建单，才能确认业务数据与依赖配置可用。

### 3. 启动管理端

在仓库根目录另开终端执行以下命令。

```bash
cd campus-runner-admin
pnpm install
pnpm dev
```

默认访问 `http://localhost:4000`。[Vite 配置](./campus-runner-admin/vite.config.ts) 将 `/admin-api` 代理到本机后端。后端更换端口时，请同步修改代理目标。

### 4. 导入小程序并验证双账号流程

用微信开发者工具导入 `campus-runner-miniapp-base`，填写自己的 AppID。[接口地址](./campus-runner-miniapp-base/constants/api.js) 默认指向 `http://localhost:8080/app-api/v1`。真机调试时要换成手机可访问的服务地址，检查小程序请求域名和 WebSocket 域名配置。

**登录模式会影响演示结果。** `dev` 的 [模拟微信登录](./campus-runner-backend/src/main/java/com/campus/runner/infrastructure/wechat/MockWxLoginClient.java) 固定返回同一个 openid。更换登录 code 仍会得到同一身份。双账号演示可在隔离环境中使用 `local` 的[微信登录实现](./campus-runner-backend/src/main/java/com/campus/runner/infrastructure/wechat/WechatWxLoginClient.java)，配置 `campus-runner.wechat.miniapp.app-id`、`campus-runner.wechat.miniapp.app-secret` 及该环境的数据库、Redis 和 MQ 连接。

| 步骤 | 操作 | 预期结果 |
| --- | --- | --- |
| 1 | 甲、乙分别登录，核对各自的 `GET /users/me`。乙提交跑腿员申请，运营人员审核通过。 | 两个用户 ID 不同，乙具备接单资格。 |
| 2 | 甲选择地点并报价，确认订单，完成模拟支付。 | 订单进入待接单，可查到支付流水及冻结记录。 |
| 3 | 乙从大厅接单，依次上传取件凭证、开始配送、上传送达凭证。 | 订单归乙，进入待确认，此时尚未分账。 |
| 4 | 甲确认收货，乙查看钱包，管理员核对订单日志。 | 订单已完成，钱包流水和平台收入与订单分成一致。 |
| 5 | 新建另一单，在模拟支付后、接单前由甲取消。 | 订单已取消，可查到模拟退款记录，未产生跑腿员收入。 |

### 5. 按需启用 AI

- 启用**模型调用**时，在服务端注入 `DEEPSEEK_API_KEY`。如模型配置指定了 `secretRef`，按引用名称设置对应环境变量。检查使用场景的模型、提示词、工具开关和访问权限。
- 接入**知识库**时，设置 `campus-runner.ai.knowledge.ollama.base-url` 与 `campus-runner.ai.knowledge.qdrant.endpoint`，准备 BGE-M3 模型，确认集合维度与向量维度一致。发布一份测试规则，等待索引成功，再用后台检索测试核对返回片段。
- 启用**运营问数**前，确保指标目录中存在已启用的指标和对应的 Java 执行器。以固定校区和时间段查询建单量，与同范围的订单数据交叉核对。

## 接口速查

开发环境可在 `http://localhost:8080/swagger-ui.html` 浏览接口，在 `/v3/api-docs` 查看 OpenAPI 描述。受保护接口使用 `Authorization: Bearer <token>`，小程序与管理端分别登录。客户端需要同时检查 HTTP 状态码和响应中的 `code`、`success`。

| 标识 | 使用方式 |
| --- | --- |
| `traceId` / `X-Trace-Id` | 关联请求和日志，排查一次调用。 |
| `requestId` | 标识一次业务意图。同一操作结果不明时保留原值，发起新操作时生成新值。 |
| `version` | 识别数据库记录是否已经被其他事务修改，防止旧状态覆盖新状态。 |

### 小程序接口

下表省略统一前缀 `/app-api/v1`。

| 操作 | 方法与相对路径 |
| --- | --- |
| 登录、身份与认证 | `POST /auth/wx-login` · `GET /users/me` · `POST /runner/applications` |
| 选择校区内的地点和服务 | `GET /campus/current` · `GET /locations` · `GET /categories` · `GET /addresses` |
| 获取报价和创建订单 | `POST /pricing/quotes` · `POST /orders` · `GET /orders/{orderId}` |
| 模拟支付与取消 | `POST /orders/{orderId}/mock-pay` · `POST /orders/{orderId}/cancel` |
| 找单与接单 | `GET /runner/order-hall` · `GET /runner/order-recommendations` · `POST /runner/orders/{orderId}/accept` |
| 取件和配送 | `POST /files` · `POST /runner/orders/{orderId}/pickup` · `POST /runner/orders/{orderId}/start-delivery` · `POST /runner/orders/{orderId}/delivered` |
| 订单沟通与轨迹 | `POST /orders/{orderId}/conversation` · `POST /realtime/ws-tickets` · `PUT /runner/location` · `GET /orders/{orderId}/eta` |
| 确认、投诉与评价 | `POST /orders/{orderId}/confirm` · `POST /orders/{orderId}/complaints` · `POST /orders/{orderId}/reviews` |
| 售后、钱包与提现 | `GET /after-sales-cases` · `GET /refunds` · `GET /wallet/flows` · `POST /withdraws` |
| 智能下单 | `POST /ai/order-drafts/parse` · `POST /ai/order-drafts/{draftId}/clarify` · `POST /ai/order-drafts/{draftId}/quote` · `POST /ai/order-drafts/{draftId}/confirm` |
| 客服与转人工 | `POST /ai/customer-service/sessions/{sessionId}/chat/stream` · `POST /ai/customer-service/sessions/{sessionId}/handoff` |

<details>
<summary>展开查看接单和自然语言下单的请求示例</summary>

请求**接单**时，请使用已认证跑腿员的令牌，将示例订单号替换为测试环境内其他用户发布、已支付且待接单的订单。接单请求号长度为 8 至 64 个字符。

```http
POST /app-api/v1/runner/orders/123/accept HTTP/1.1
Host: localhost:8080
Authorization: Bearer <runner-token>
Content-Type: application/json

{"requestId":"accept-demo-0001"}
```

**生成下单草稿**时使用发布者的令牌。返回草稿后，根据缺失字段进行澄清，再申请报价和确认建单。

```http
POST /app-api/v1/ai/order-drafts/parse HTTP/1.1
Host: localhost:8080
Authorization: Bearer <user-token>
Content-Type: application/json

{"requestId":"draft-demo-0001","text":"帮我从东门驿站拿一个快递，送到三号宿舍楼"}
```

</details>

### 管理端接口

下表省略统一前缀 `/admin-api/v1`。审核、派单、补偿等写操作应在授权的数据范围内执行。

| 操作 | 方法与相对路径 |
| --- | --- |
| 管理员身份和看板 | `POST /auth/login` · `GET /auth/me` · `GET /dashboard/overview` |
| 跑腿员审核 | `POST /runner/applications/{applicationId}/approve` |
| 候选人和派单 | `GET /dispatch/orders/{orderId}/candidates` · `POST /dispatch/orders/{orderId}/auto-dispatch` · `POST /dispatch/orders/{orderId}/manual-assign` |
| 争议和提现 | `POST /complaints/{complaintId}/handle` · `POST /withdraws/{withdrawId}/approve` |
| 任务排查和补偿 | `GET /order-timeout-tasks` · `POST /order-timeout-tasks/compensation-scan` · `POST /order-timeout-tasks/{taskId}/retry` |
| 知识发布与验证 | `POST /ai/knowledge-documents/{documentId}/publish` · `POST /ai/knowledge/retrieval-test` |
| 运营问数 | `GET /ai/operations/metric-catalog` · `POST /ai/operations/sessions/{sessionId}/query/stream` |
| 监控与审计 | `GET /monitor/alerts` · `GET /audit-logs` |

## 测试与部署

### 本地验证

在后端目录运行两个无需调用模型的规则测试，分别检查下单字段解析和投诉分析结果校验。

```bash
mvn "-Dtest=AiOrderSlotResolverTest,AiComplaintResultValidatorTest" test
```

准备好隔离的测试依赖后，可在后端目录执行 `mvn test`，查看 `target/surefire-reports/`。完整测试数量随版本变化。包含有界等待的试点版本记录了 166 项 Maven 回归通过，另行运行的真实 Redis 专项为 7 项通过。

联调时可在受控网络中查看 `/actuator/health` 和 `/actuator/prometheus`，结合请求日志观察连接池等待、HTTP 耗时和 JVM 资源变化。以下场景需要同时检查接口返回值和数据库结果。

| 场景 | 验证方式 |
| --- | --- |
| 重复下单 | 同一用户用同一请求号和相同参数重复提交，核对订单 ID、报价核销和建单日志。更换报价再用原请求号，应触发参数冲突。 |
| 两人抢单 | 两名已认证跑腿员同时接同一笔订单，核对订单和资金归属一致、接单日志只有一条，失败方统计未增加。 |
| 支付与超时竞争 | 检查最终结果属于已支付且资金冻结，或超时关闭且无成功支付流水。 |
| 投诉与确认竞争 | 两个动作从待确认状态同时发起，核对只推进一次状态，不发生重复退款或分账。 |

### 部署说明

[Docker Compose 模板](./campus-runner-backend/docker-compose.prod.yml) 包含后端、MySQL、Redis 和 Nginx。管理端静态资源、RocketMQ、模型服务与向量库需要另行准备。

1. 在后端目录核对 [Dockerfile](./campus-runner-backend/Dockerfile) 和 Compose 模板，准备数据库基线及 `prod` 环境配置。生产数据源使用 `MYSQL_URL`，请核对容器网络内的服务名和端口。将额外依赖的变量明确传入应用容器。
2. 在管理端目录执行 `pnpm build:pro`，将构建产物部署到静态站点。检查前端 API 地址、路由回退和后端代理。
3. [Nginx 模板](./campus-runner-backend/deploy/nginx/campus-runner.conf) 已配置小程序和管理端的 HTTP 代理。启用实时通信时还需为 `/ws/app` 和 `/ws/admin` 配置 WebSocket 升级转发，核对 SSE 路由的缓冲与超时设置。
4. 小程序发布前配置 HTTPS/WSS 域名、微信凭据及文件访问地址。限制接口文档和监控端点的公网访问。

**构建和公开仓库前**，请改用环境变量或外部配置注入密码与密钥。检查资源目录和 Docker 构建上下文，避免把私有的 `application-local.yml` 打入 JAR 或镜像。公开仓库应排除真实 `.env`、用户上传文件、原始数据库备份，以及含 Token、手机号、地址或聊天内容的日志和压测样本。

<details>
<summary>常见联调问题</summary>

| 现象 | 建议检查 |
| --- | --- |
| 健康检查成功，业务接口提示表不存在 | 对照基础表结构和 Flyway 历史，确认应用实际连接的数据库。 |
| 微信 code 不同，登录后仍是同一人 | 检查激活的 Profile 和微信登录适配器，核对两个用户 ID。 |
| 已支付，跑腿员在大厅看不到订单 | 检查学校与校区、跑腿员资格、发布者身份、支付与冻结状态，以及是否已经被接走。 |
| 订单到期仍待支付 | 检查超时规则、任务截止时间、Outbox 状态、发送异常和消费记录，再确认 Broker 和消费者状态。 |
| 智能客服没有召回规则 | 检查文档是否已发布、索引任务是否成功、向量维度与集合配置，使用检索测试确认原文。 |
| 接口正常，聊天收不到消息 | 核对票据是否过期或已使用、连接路径、WebSocket 代理和会话成员权限。 |

</details>

## 源码导航

建议从一次业务操作开始，在前端查请求参数，在 Controller 看接口约束，最后到 Service 和 Mapper 看状态判断、事务边界与实际写入。

| 业务 | 前端入口 | 后端入口 |
| --- | --- | --- |
| 登录与跑腿员认证 | [小程序登录](./campus-runner-miniapp-base/pages/login/login.js) · [认证申请](./campus-runner-miniapp-base/pages/runner-apply/runner-apply.js) | [登录服务](./campus-runner-backend/src/main/java/com/campus/runner/modules/auth/service/impl/AppAuthServiceImpl.java) · [申请与审核](./campus-runner-backend/src/main/java/com/campus/runner/modules/runner/service/impl/RunnerApplicationServiceImpl.java) |
| 报价与下单 | [创建订单](./campus-runner-miniapp-base/pages/order-create/order-create.js) | [计价引擎](./campus-runner-backend/src/main/java/com/campus/runner/modules/pricing/engine/PricingEngine.java) · [订单服务](./campus-runner-backend/src/main/java/com/campus/runner/modules/order/service/impl/AppOrderServiceImpl.java) |
| 派单与推荐 | [后台调度](./campus-runner-admin/src/views/AdminDispatch/index.vue) | [调度服务](./campus-runner-backend/src/main/java/com/campus/runner/modules/dispatch/service/impl/AdminDispatchServiceImpl.java) · [推荐状态](./campus-runner-backend/src/main/java/com/campus/runner/modules/dispatch/service/impl/DispatchRecommendationLifecycleServiceImpl.java) |
| 抢单与履约 | [接单大厅](./campus-runner-miniapp-base/pages/runner-order-hall/runner-order-hall.js) · [接单接口](./campus-runner-miniapp-base/services/runner-order.js) | [跑腿员订单服务](./campus-runner-backend/src/main/java/com/campus/runner/modules/order/service/impl/AppRunnerOrderServiceImpl.java) · [幂等处理](./campus-runner-backend/src/main/java/com/campus/runner/modules/idempotent/service/IdempotentService.java) |
| 聊天与送达时间 | [订单详情](./campus-runner-miniapp-base/pages/order-detail/order-detail.js) | [实时会话](./campus-runner-backend/src/main/java/com/campus/runner/modules/realtime/service/impl/AppRealtimeConversationServiceImpl.java) · [ETA 规则](./campus-runner-backend/src/main/java/com/campus/runner/modules/eta/engine/EtaRuleEngine.java) |
| 订单状态与关单 | [订单接口](./campus-runner-miniapp-base/services/order.js) | [状态枚举](./campus-runner-backend/src/main/java/com/campus/runner/modules/order/enums/OrderStatusEnum.java) · [Outbox 发布器](./campus-runner-backend/src/main/java/com/campus/runner/modules/timeout/service/impl/OutboxEventPublishServiceImpl.java) · [超时消费者](./campus-runner-backend/src/main/java/com/campus/runner/modules/timeout/service/impl/OrderTimeoutConsumeServiceImpl.java) |
| 投诉与提现 | [投诉处理](./campus-runner-admin/src/views/AdminComplaint/index.vue) · [提现审核](./campus-runner-admin/src/views/AdminWithdraw/index.vue) | [投诉裁决](./campus-runner-backend/src/main/java/com/campus/runner/modules/order/service/impl/AdminComplaintServiceImpl.java) · [提现服务](./campus-runner-backend/src/main/java/com/campus/runner/modules/withdraw/service/impl/AdminWithdrawServiceImpl.java) |
| 智能下单 | [下单助手](./campus-runner-miniapp-base/pages/ai-order/create.js) | [字段匹配](./campus-runner-backend/src/main/java/com/campus/runner/modules/ai/support/AiOrderSlotResolver.java) · [草稿与建单](./campus-runner-backend/src/main/java/com/campus/runner/modules/ai/service/impl/AppAiOrderServiceImpl.java) |
| 知识库与客服 | [客服页面](./campus-runner-miniapp-base/pages/ai-customer-service/chat.js) | [知识索引](./campus-runner-backend/src/main/java/com/campus/runner/modules/ai/service/impl/AiKnowledgeIndexConsumeServiceImpl.java) · [客服回答](./campus-runner-backend/src/main/java/com/campus/runner/modules/ai/service/impl/AppAiCustomerServiceImpl.java) |
| 运营问数 | [问数页面](./campus-runner-admin/src/views/AdminAi/Operations.vue) | [查询编排](./campus-runner-backend/src/main/java/com/campus/runner/modules/ai/operations/orchestration/OpsAiQueryOrchestrator.java) · [工具校验](./campus-runner-backend/src/main/java/com/campus/runner/modules/ai/operations/metric/OpsMetricToolGuard.java) · [取消率计算](./campus-runner-backend/src/main/java/com/campus/runner/modules/ai/operations/metric/executor/OrderCancelRateMetricExecutor.java) |

管理端基于 vue-element-plus-admin 二次开发，原模板许可见 [管理端 LICENSE](./campus-runner-admin/LICENSE)。

[返回功能地图](#功能地图)
