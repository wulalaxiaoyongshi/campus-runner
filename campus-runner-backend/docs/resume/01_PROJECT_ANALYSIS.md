# 01 · 校园跑跑项目技术分析

**定位**　面向校内发布者、认证跑腿员和运营人员的 Spring Boot 单体。最有辨识度的工作是把业务不变量落到数据库与可复算实验中，以及限制模型能够读取和改变的业务数据。角色按独立开发者表述。未核实上线用户、在校推广或商业收入，不作推断。

## 一、系统地图

本次以仓库当前工作区为准，扫描后端 src/main、src/test，管理端 src、小程序页面与 services、部署文件、脚本、DDL、迁移、两套项目文档和实验归档。精读下述业务路径，排除第三方缓存、编译产物、附件和凭据。未重新启动服务、跑压测或请求在线模型。本文是面向简历的代码审阅，未对所有接口做运行时验收。来源索引见 [证据表](02_TECHNICAL_EVIDENCE.md)。

|层次|实际实现与位置|可主张的范围|
|---|---|---|
|展示|[管理端清单](../../../campus-runner-admin/package.json) 声明 Vue 3.4.15、TypeScript 5.3.3、Vite 5.0.12、Element Plus 2.5.5；[Operations.vue L276](../../../campus-runner-admin/src/views/AdminAi/Operations.vue#L276)、[Knowledge.vue L401](../../../campus-runner-admin/src/views/AdminAi/Knowledge.vue#L401)。原生微信小程序，[request.js L26](../../../campus-runner-miniapp-base/utils/request.js#L26)、[order-create.js L488](../../../campus-runner-miniapp-base/pages/order-create/order-create.js#L488)|页面、服务封装、普通 HTTP、SSE、WebSocket 均有调用点。没有把依赖清单中的每个组件列为技术成果|
|服务|[pom.xml L18](../../pom.xml#L18) 父版本 Spring Boot 3.5.14，JDK 21，MyBatis-Plus 3.5.12，Sa-Token 1.45.0。MVC Controller → Service → Mapper；[SaTokenConfig L73](../../src/main/java/com/campus/runner/config/SaTokenConfig.java#L73)、[LoginUserContextInterceptor L58](../../src/main/java/com/campus/runner/common/auth/LoginUserContextInterceptor.java#L58)|App 与 Admin 分开登录和取身份，完成时清理上下文。主请求为同步 Servlet。WebClient 代码不能证明整个应用是响应式架构|
|交易存储|[campus_runner_schema.sql L1195](../../campus_runner_schema.sql#L1195) 等 101 张表，MySQL Connector/J 8.4.0；实验 MySQL 8.0.46、InnoDB、RR。[campus_runner_schema.sql L1729](../../campus_runner_schema.sql#L1729)、[campus_runner_schema.sql L1785](../../campus_runner_schema.sql#L1785)、[campus_runner_schema.sql L2257](../../campus_runner_schema.sql#L2257)、[campus_runner_schema.sql L2309](../../campus_runner_schema.sql#L2309)|数据库导出包含实际基础结构。[迁移目录](../../src/main/resources/db/migration) 包含分模块增量，不能把最新快照和全部增量重复导入，也不能假设新库仅靠基线即可提供所有唯一索引|
|流控与会话|[pom.xml L32](../../pom.xml#L32) Redisson 3.52.0、Sentinel 1.8.10。[AdmissionConfiguration L29](../../src/main/java/com/campus/runner/modules/order/admission/AdmissionConfiguration.java#L29) 独立锁客户端，[DispatchCacheService L42](../../src/main/java/com/campus/runner/modules/dispatch/cache/DispatchCacheService.java#L42) RedisTemplate，Sa-Token 会话使用现有 Redis 配置。实验 Redis 7.2.14|核心库按开关接入，不替换原缓存客户端。限流和许可均按 JVM 计算|
|事件与观测|RocketMQ Spring 2.3.6，[RocketMqDelayMessagePublisher L83](../../src/main/java/com/campus/runner/modules/timeout/mq/RocketMqDelayMessagePublisher.java#L83)、[OutboxPublishScheduler L34](../../src/main/java/com/campus/runner/modules/timeout/scheduler/OutboxPublishScheduler.java#L34)。Actuator、Micrometer、Prometheus 暴露指标，[PerformanceApplication L235](../../src/test/java/com/campus/performance/PerformanceApplication.java#L235) 额外观测事务|组件版本与 Broker 版本分开。性能组隔离监听、扫描和 AI，合成微信换码，保留登录、会话、认证、真实数据库事务|
|AI|[application.yml L429](../../src/main/resources/application.yml#L429)、[OllamaEmbeddingProvider L62](../../src/main/java/com/campus/runner/modules/ai/rag/embedding/OllamaEmbeddingProvider.java#L62)、[QdrantVectorStoreClient L178](../../src/main/java/com/campus/runner/modules/ai/rag/vector/QdrantVectorStoreClient.java#L178)、[DeepSeekChatClient L52](../../src/main/java/com/campus/runner/modules/ai/rag/deepseek/DeepSeekChatClient.java#L52)|Java HTTP 客户端和自行组织的结构化交互。默认配置和运行时模型档案可能不同，未核验本次真实推理服务|
|部署|[Dockerfile L1](../../Dockerfile#L1) 多阶段 Maven/JDK 21 构建、JRE 21 运行。[docker-compose.prod.yml L3](../../docker-compose.prod.yml#L3) 包含后端、MySQL 8.4、Redis 7.2、Nginx 1.27 镜像配置。[campus-runner.conf L21](../../deploy/nginx/campus-runner.conf#L21) 与 [campus-runner.conf L26](../../deploy/nginx/campus-runner.conf#L26) 分流两个 API 前缀|Compose 仅为部署定义。HTTP 实测为 Windows 本地后端、Linux Docker 与 SSH 回环转发，未按完整生产拓扑验证|

## 二、按订单走完主流程

1. **身份与报价。** [AppAuthServiceImpl L58](../../src/main/java/com/campus/runner/modules/auth/service/impl/AppAuthServiceImpl.java#L58) wxLogin 换取身份，数据库处理与 Sa-Token 登录分段。小程序调用 [AppPricingServiceImpl L106](../../src/main/java/com/campus/runner/modules/pricing/service/impl/AppPricingServiceImpl.java#L106)，结合距离和定价规则形成报价。[AppOrderServiceImpl L412](../../src/main/java/com/campus/runner/modules/order/service/impl/AppOrderServiceImpl.java#L412) 核对报价与订单字段，不能仅凭客户端的金额或订单号付款。
2. **建单。** [AppOrderServiceImpl L255](../../src/main/java/com/campus/runner/modules/order/service/impl/AppOrderServiceImpl.java#L255) 对用户和请求号建立幂等键，整理请求参数。首次执行插入待支付订单、状态日志、ETA 事件，按报价版本核销，启用规则时建立待支付超时任务并关联 Outbox。未成功写入时通过异常使外层事务回滚。
3. **模拟支付。** [AppOrderServiceImpl L723](../../src/main/java/com/campus/runner/modules/order/service/impl/AppOrderServiceImpl.java#L723) 检查归属和已付分支，使用旧 Version、订单、支付、资金状态执行 UPDATE，写支付流水与冻结资金。已付分支回查成功流水并校验。更换 requestId 会绕过旧请求键，业务状态仍能避免重复入账。没有真实支付渠道回调、对账验证。
4. **抢单。** 小程序大厅 [runner-order-hall.js L436](../../../campus-runner-miniapp-base/pages/runner-order-hall/runner-order-hall.js#L436)、[runner-order-hall.js L538](../../../campus-runner-miniapp-base/pages/runner-order-hall/runner-order-hall.js#L538) 在同一操作保存请求号。POST `/app-api/v1/runner/orders/{orderId}/accept`。真正的裁决位于 [AppRunnerOrderServiceImpl L422](../../src/main/java/com/campus/runner/modules/order/service/impl/AppRunnerOrderServiceImpl.java#L422)，按 ID、旧版本、待接单、已支付、资金冻结、未绑定、非发布者更新。绑定的是跑腿员用户 ID。资金更新复查冻结和未绑定，档案更新复查状态和开关。校验更新行数，联动记录日志、累计次数、ETA 和推荐。相同跑腿员且订单仍在已接单状态时可返回既有结果，不承诺后续任意状态均可重放不同键。
5. **履约与结算。** [AppRunnerOrderServiceImpl L624](../../src/main/java/com/campus/runner/modules/order/service/impl/AppRunnerOrderServiceImpl.java#L624) 取货、824 行开始配送、994 行送达；[AppOrderServiceImpl L1630](../../src/main/java/com/campus/runner/modules/order/service/impl/AppOrderServiceImpl.java#L1630) 用户确认，后续包含资金、钱包流水和平台收入处理。取消、退款、申诉、售后、风控、评价信用是相关分支。[AppAiOrderServiceImpl L1600](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiOrderServiceImpl.java#L1600) 将确认后的 AI 草稿交回同一建单服务。
6. **跨端沟通。** 小程序和管理端申请各自的短期票据，经 Redis getAndDelete 在握手时消费。[AppRealtimeConversationServiceImpl L424](../../src/main/java/com/campus/runner/modules/realtime/service/impl/AppRealtimeConversationServiceImpl.java#L424) 游标查历史、557 行按身份发送、938 行标记已读，1740–1804 行通过事务同步在提交后推送。[detail.js L337](../../../campus-runner-miniapp-base/pages/conversation/detail.js#L337) 也有 HTTP 发送入口。提交后推送仍有宕机窗口，历史查询可补读，不宣称网络绝不丢消息。

## 三、为什么需要分层准入

早期所有请求进入接单事务并竞争同一行。在数据库能保证唯一胜者的情况下，落败者仍可能占连接、维护幂等索引并等待行锁。50 人档曾出现等待借连接峰值 30。最终运行以下调用链。

```text
可选入口代理 → AcceptTraffic.preHandle → Sa-Token → 登录上下文 → Controller
→ AcceptAdmission.execute 用户流控 → 按订单 RLock 零等待
→ 8 个执行许可，必要时占用 92 个等待名额之一，最多等 8 秒
→ 等待后复核锁 owner 和剩余时间 → 独立 Spring Service 代理
→ 幂等占位 → 业务更新 → 快照 → 提交或回滚
→ 释放执行许可 → 按 owner 解锁 → 请求统计退出
```

- **保护对象不同。** Sentinel 先处理接口总量、在途请求和单用户频率，使用固定资源和参数，热点参数规则试点关闭。锁客户端命令失败或熔断时关闭交易入口。同单不等待 Redisson，锁忙返回 48001，不能宣布他人已成交。不同订单各自持锁，仍需限制进入 MySQL 的总交易数。
- **为何保留 8。** 20 个 Hikari 连接由全站共享。8 个交易许可下已观察到三轮百单全部完成，混合时活跃连接峰值 10，无理由扩大并发。8 不是数学最优值。旧快拒让大量不同订单在第一批占满许可时丧失机会。92 来自百人目标减去 8，3 轮峰值确达 92。276 次等待中 30 次超过 5 秒，8 秒允许这些请求在本次试验中继续执行。小程序请求超时 10 秒，仍需给鉴权、网络、事务和回包留时间，无法保证生产最坏耗时。
- **如何避免占库排队。** [AcceptAdmission L40](../../src/main/java/com/campus/runner/modules/order/admission/AcceptAdmission.java#L40) 拦截已有事务调用。Controller 传入另一个 Spring Bean 的回调，取得许可后才在第 117 行调用代理。B1 使用公平 Semaphore 的定时零等待探测，避免普通 tryAcquire 插队；拿不到时先非阻塞申请等待名额，再进行一次定时等待。名额满、超时、中断分别返回 48007、48008、48009。各层 finally 只归还实际取得的资源，中断状态恢复。B0 直接拒绝为 48003。
- **租约与不确定结果。** 零等待申请也有网络耗时。固定租约 30 秒，Redis 调用预算 600 ms。等待者复查本次专属 owner，耗时达到租约减命令预算也拒绝。停顿仍可能发生在复核之后，最终必须看 MySQL 条件更新。解锁失败记指标、依赖 TTL 回收，不改写已提交结果。断线或 48005 时核对归属和原键快照；未提交的原键再次 POST 可能执行业务。不会无条件降级到数据库。
- **共享线程。** 排队仍占 Servlet 线程和订单锁。150 QPS、128 在途、单用户 2 次/秒、Tomcat 200 都是单机试点值。混合时忙线程采样峰值 104，800 次查询和 20 次模拟支付成功，不能当作物理资源隔离。[accept-pilot.yml](../../scripts/performance/accept-pilot.yml) 需显式加载，[accept-fast.yml](../../scripts/performance/accept-fast.yml) 回到快拒；普通启动默认不开新保护。恢复步骤见 [ACCEPT_RUNBOOK.md L3](../performance/ACCEPT_RUNBOOK.md#L3)。
- **推荐处理。** 胜者保留单条路径，非胜者每批至多 100 个 ID，仅使本单有效或已点击且未删除的推荐过期。每人展开 1–50 的页大小键，至多 1000 键批量删除。避免逐人重复扫描；候选列表仍有单独处理。MySQL 回滚不能撤销 Redis 删除。20 人有限对照详见证据表。

## 四、可解释的数据库修复

**幂等契约。** 建单以用户和请求号定域；接单还包含订单和用户，摘要包含操作及业务标识。服务从规范化参数生成 SHA-256，[IdempotentService L32](../../src/main/java/com/campus/runner/modules/idempotent/service/IdempotentService.java#L32) 使用 MANDATORY，确保占位、回调和成功快照共享外层事务。INSERT IGNORE 命中旧键时检查业务类型、业务 ID、摘要和处理状态，成功才反序列化。与前端防抖相比，服务器可在响应丢失后利用已提交记录。忽略式插入存在其他警告语义，不能照搬到所有创建场景。

|实测现象|锁与 SQL|改动及适用条件|
|---|---|---|
|同键重复下单|[事务 7777 L31](../../logs/transaction-evidence/pre-phase3/phase2-fix/A0/deadlock.txt#L31) 和第 71 行的 7776 在唯一索引各持 S，后续 FOR UPDATE 都想取得记录 X，互相阻塞。RR 下普通 SELECT 可能使用此前 Read View|只读重复分支改用 FOR SHARE 当前读，不升级 X，保留校验。若未来新增抢占或改状态分支需重新审查。1762 次中 433→0|
|不同键跨表死锁|[43366 L6](../../logs/transaction-evidence/phase5-deadlock/final-fix/L0-matrix/mysql-window.log#L6) 持幂等状态索引 X 记录锁，等待订单 idx_pay_status 的 X；第 28 行附近 43368 反向等待。占位和写成功都维护状态索引。受控 EXPLAIN 出现唯一键与状态索引的 index_merge intersect|仅 markSuccess 用 FORCE INDEX 指定唯一索引，保留状态与逻辑删除谓词。新计划为 range，仍维护二级索引。6100 次中 35→0。不能把每条异常都推断成同一锁型，也不能得出查询更快|
|不同订单建单|RR 先对缺失目标 FOR UPDATE，事务可同时持有覆盖同一间隙的锁，INSERT 需要插入意向，形成互等。HTTP 原版图指向任务唯一索引 supremum；只修任务后本地出现事件索引记录前间隙等待|直接 INSERT；仅对 1062、23000 且命中目标约束时共享当前读，不重置已有任务。任务号、事件号唯一冲突等仍抛错。HTTP 各 96 次中 80→0。无法拆分两处各自的 HTTP 净贡献|

**支付与关单。** 两方都可能先读到相同版本。InnoDB 在 UPDATE 时加锁并根据可更新的行检查条件，版本能发现不改变业务状态的并发修改，业务谓词约束合法迁移。UPDATE 为 0 不能用旧对象承诺最新订单状态；关单竞争分支返回跳过并允许状态为空。复测 140 轮的合法终态和原故障见 [TEST_REPORT.md L12](../testing/TEST_REPORT.md#L12)。CAS 负责识别冲突，数据库行锁负责串行修改，外层事务负责跨表原子性。

## 五、消息投递的三道边界

1. **本地提交。** 订单事务中创建任务、Outbox 并回填事件关联。唯一约束分别为 [campus_runner_schema.sql L2295](../../campus_runner_schema.sql#L2295) 和 [campus_runner_schema.sql L2339](../../campus_runner_schema.sql#L2339)。提交后才可被扫描。失败回滚后不存在仅发布消息、没有订单的本地孤儿事件。
2. **发送。** [OutboxEventPublishServiceImpl L59](../../src/main/java/com/campus/runner/modules/timeout/service/impl/OutboxEventPublishServiceImpl.java#L59) 扫描到期事件，单事件事务锁行并重查下次时间。同步发送要求 SEND_OK 且有长度合法的消息 ID。其他返回和异常走失败恢复，配置默认 30 秒间隔，次数取事件或默认上限，达到上限进数据库死信。客户端发送重试与应用重扫分层。发送成功与数据库确认之间有窗口，重复交付仍可能发生。持锁发送也会占连接。
3. **消费。** [OrderTimeoutConsumeServiceImpl L1131](../../src/main/java/com/campus/runner/modules/timeout/service/impl/OrderTimeoutConsumeServiceImpl.java#L1131) 消费键基于消费组、主题、优先使用消息业务键，缺少时依次回退任务标识、消息 ID。任务行锁、唯一消费记录、订单条件与关单日志共同约束副作用。早到超过 3 秒时在插入消费记录前重排原 Outbox，将已发布改成可扫描，保留更晚重试时间，兼容历史 WAITING 配成功键。原 3 秒容差仍可能提前关单。[OrderTimeoutRocketMqConsumer L53](../../src/main/java/com/campus/runner/modules/timeout/mq/OrderTimeoutRocketMqConsumer.java#L53) 某些失败结果只记录告警后正常返回。不能由本地测试推导 ACK、刷盘、副本、Broker 重投或死信队列行为。
## 六、AI 应用的五条真实路径

### 1. 从知识文档到可检索切片

- [AdminAiKnowledgeServiceImpl L3203](../../src/main/java/com/campus/runner/modules/ai/service/impl/AdminAiKnowledgeServiceImpl.java#L3203) 支持直接正文、本地文件与 OCR 字段。文件与 OCR 可使用请求自带正文。文件直读限定本地正常资源、UTF-8 的 txt、md、markdown、csv、json，本质是读取文本，没有为 CSV 或 JSON 做结构化抽取。OCR 来源检查任务状态并按字段顺序组装。未见通用 PDF、Word 版面解析链。
- [AiKnowledgeTextChunker L115](../../src/main/java/com/campus/runner/modules/ai/rag/chunk/AiKnowledgeTextChunker.java#L115) 统一换行、折叠水平空白和连续空行。默认正文上限 200000，以 Java 字符串索引计，目标 800、重叠 120、配置最大 1200。[AiKnowledgeTextChunker L150](../../src/main/java/com/campus/runner/modules/ai/rag/chunk/AiKnowledgeTextChunker.java#L150) 从目标位置向前找中英文句末或换行，无边界则按目标截断，未向后延展至 1200。保存起止偏移，估计 token 数为长度乘 0.6 向上取整。**静态风险**：第 109 行用 end 减重叠作为下一段起点，若仅在重叠区找到句界，起点可能不前进。未触发运行验证，不承诺所有输入都可切完。
- 发布、下线和重建见 [AdminAiKnowledgeServiceImpl L1273](../../src/main/java/com/campus/runner/modules/ai/service/impl/AdminAiKnowledgeServiceImpl.java#L1273)、[AdminAiKnowledgeServiceImpl L1537](../../src/main/java/com/campus/runner/modules/ai/service/impl/AdminAiKnowledgeServiceImpl.java#L1537)、[AdminAiKnowledgeServiceImpl L1718](../../src/main/java/com/campus/runner/modules/ai/service/impl/AdminAiKnowledgeServiceImpl.java#L1718)。修改生成新版本。发布或重建时创建索引任务和 Outbox，[AiKnowledgeIndexRocketMqConsumer L41](../../src/main/java/com/campus/runner/modules/ai/mq/AiKnowledgeIndexRocketMqConsumer.java#L41) 转调消费服务。事务内先锁任务，跳过已成功、已取消和不可启动状态，核对文档、版本、任务类型。PENDING 或 FAILED 可启动。任务行去重不等于所有不同任务都能归并。
- [AiKnowledgeIndexConsumeServiceImpl L316](../../src/main/java/com/campus/runner/modules/ai/service/impl/AiKnowledgeIndexConsumeServiceImpl.java#L316) 重建目标版本先清旧点、旧片，再切分并批量调用 Ollama `/api/embed`，配置 bge-m3、1024 维，客户端检查向量维度。[AiKnowledgeNoGenerator L67](../../src/main/java/com/campus/runner/modules/ai/support/AiKnowledgeNoGenerator.java#L67) 用文档 ID、版本 ID、块序号生成确定性 UUID。Qdrant 以 wait=true 写入向量与版本、分类等 payload。发布成功才切换生效版本，重建保留生效指针。数据库事务内的外部请求会延长占锁，Qdrant 删除和写入不会随 MySQL 回滚。失败被记录并不保证自动重投。
- [QdrantVectorStoreClient L178](../../src/main/java/com/campus/runner/modules/ai/rag/vector/QdrantVectorStoreClient.java#L178) 走 points/search，默认 Cosine，支持 limit、score_threshold、可选 JSON filter。管理端检索测试可传过滤条件，配置默认 Top 5、上限 20、最低分 0.35。没有实测底层 HNSW 参数、召回率、混合检索、交叉编码重排或增量索引吞吐。下线流程可见数据库状态更新，未见同步清除全部向量。客服从 point ID 查未删除的片段，未见强制核对当前发布版本及校区。不能宣称旧版本绝不被召回。

### 2. 订单上下文客服

[AppAiCustomerServiceImpl L106](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiCustomerServiceImpl.java#L106) 创建关联订单的会话时校验发布者，415 行核对当前会话用户。同步 chat 进入请求幂等。查询文本经 Embedding 后检索，客服独立默认值见 [AiProperties L298](../../src/main/java/com/campus/runner/modules/ai/config/AiProperties.java#L298)。[AiKnowledgeChunkMapper L40](../../src/main/java/com/campus/runner/modules/ai/mapper/AiKnowledgeChunkMapper.java#L40) 按点 ID 回表，引用带片段、文档标识、分值和正文。空结果或检索异常可返回空引用。[AppAiCustomerServiceImpl L513](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiCustomerServiceImpl.java#L513) 在启用工具上下文时，重新查会话关联订单并验证归属，送入订单、支付和资金状态。触发条件由程序控制，没有模型自主调用接口。

[AppAiCustomerServiceImpl L646](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiCustomerServiceImpl.java#L646) 把当前问题、订单事实、引用及会话 ID 放入用户提示，系统提示要求不确定时建议转人工。[DeepSeekChatClient L52](../../src/main/java/com/campus/runner/modules/ai/rag/deepseek/DeepSeekChatClient.java#L52) 封装 Java HTTP 请求，接口路径为 /chat/completions，默认 deepseek-v4-flash，配置档案可另指定模型、温度及 max_tokens。这里只能确认代码和配置，不能证明特定云端模型在某次线上请求中被实际调用。

会话、消息、反馈和转人工记录有持久化及游标查询，未见同步客服把历史对话全文送入模型。模型失败分支尝试写未答问题和失败消息后抛异常，同一事务可能回滚。[AppAiCustomerServiceImpl L191](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiCustomerServiceImpl.java#L191) 的 SSE 分支在异步线程直接调用同类 chat，跨线程身份传递和事务代理存在风险，且先取得完整回答再发事件。小程序有同步回退入口，但不能断言所有 SSE 失败都自动恢复。人工接管后 AI 会话有状态限制。

### 3. 运营问数与受控工具

这是最适合 AI 应用岗位的主线。用户可问“本校区上周的取消率和平均接单时长是多少”。这里只演示调用路径，不编造回答。

1. [OpsAiQueryApplicationService L95](../../src/main/java/com/campus/runner/modules/ai/operations/application/OpsAiQueryApplicationService.java#L95) 核对请求头和请求体、会话归属，解析时间窗口并确定学校与校区。[OpsMetricDataScopeResolver L26](../../src/main/java/com/campus/runner/modules/ai/operations/scope/OpsMetricDataScopeResolver.java#L26) 拒绝普通管理员越域，超级管理员也必须有可解析的范围。[OpsAiQueryPersistenceService L51](../../src/main/java/com/campus/runner/modules/ai/operations/persistence/OpsAiQueryPersistenceService.java#L51) 使用独立事务认领请求，成功和失败分别在第 153、216 行起落库，处理令牌用于检查本次执行权。模型请求与最终结果提交分段，与订单幂等 MANDATORY 有区别。
2. [OpsAiQueryPlanner L30](../../src/main/java/com/campus/runner/modules/ai/operations/planning/OpsAiQueryPlanner.java#L30) 读取指标目录，以问题、时间、范围和指标说明构造提示。[OpsAiPromptFactory L25](../../src/main/java/com/campus/runner/modules/ai/operations/support/OpsAiPromptFactory.java#L25) 要求 JSON 计划。[OpsAiPlanValidator L32](../../src/main/java/com/campus/runner/modules/ai/operations/planning/OpsAiPlanValidator.java#L32) 规范化、去重、核验启用和数量，[AiProperties L358](../../src/main/java/com/campus/runner/modules/ai/config/AiProperties.java#L358) 默认单次最多 5 项。[种子定义 L7](../../src/main/resources/db/migration/V20260726_1602__p16_ops_ai_metric_catalog_seed.sql#L7) 含创建数、完成数、取消率、平均接单时长、平台收入和投诉数六项。代码提供六个执行器，实际可用数取决于数据库配置。
3. [OpsAiQueryOrchestrator L81](../../src/main/java/com/campus/runner/modules/ai/operations/orchestration/OpsAiQueryOrchestrator.java#L81) 按计划逐项构建受后台范围约束的命令。[OpsMetricToolGuard L23](../../src/main/java/com/campus/runner/modules/ai/operations/metric/OpsMetricToolGuard.java#L23) 核查管理员权限与 ops_metric_query 工具开关。按指标配置的 executorCode 分发至 Java 执行器，读取参数化聚合 SQL，工具日志记处理中、成功或失败。例如 [OpsOrderMetricReadMapper L59](../../src/main/java/com/campus/runner/modules/order/mapper/OpsOrderMetricReadMapper.java#L59) 计算创建至接单的平均秒数。模型不能自由提交 SQL。
4. 结果再送入分析提示。规划和分析各自对指定解析或校验错误有一次格式修复机会，未配置无限重试。[OpsAiAnswerGenerator L68](../../src/main/java/com/campus/runner/modules/ai/operations/analysis/OpsAiAnswerGenerator.java#L68) 约束答案与局限字段，后端组装图表。[DeepSeekOpsAiModelGateway L36](../../src/main/java/com/campus/runner/modules/ai/operations/modelgateway/DeepSeekOpsAiModelGateway.java#L36) 复用非流式调用，记录耗时、成功失败和估算 token，不能当成供应商账单。
5. [OpsAiStreamApplicationService L77](../../src/main/java/com/campus/runner/modules/ai/operations/stream/OpsAiStreamApplicationService.java#L77) 捕获管理员上下文并调用 executeWithContext。[OpsAiStreamCoordinator L45](../../src/main/java/com/campus/runner/modules/ai/operations/stream/OpsAiStreamCoordinator.java#L45) 处理心跳、超时和断线，运营 SSE 发布计划、工具、指标、分析、图表。Vue 经 fetch 和 TextDecoder 消费事件，可 Abort。独立的 [DeepSeekOpenAiCompatibleStreamingClient L71](../../src/main/java/com/campus/runner/modules/ai/operations/stream/model/DeepSeekOpenAiCompatibleStreamingClient.java#L71) 有流式实现，但主编排第 105–106 行取得完整分析后统一通知；不能据此宣称主链逐 token 输出。

**能力定性**　有模型选择受限指标、计划验证、工具注册与执行、结果驱动二次生成、多步骤编排及上下文持久化，可称为“受控工具调用工作流”。没有找到主链使用原生 functions/tools 协议、自由选任意工具、观察结果后自主循环重规划、通用长期记忆、MCP 接入或多智能体协同的证据。投 Agent 岗时应说明这一边界。

### 4. 自然语言下单

[create.js L204](../../../campus-runner-miniapp-base/pages/ai-order/create.js#L204) 贯穿解析、澄清、报价、确认。[AiOrderDraftParseOrchestrator L47](../../src/main/java/com/campus/runner/modules/ai/support/AiOrderDraftParseOrchestrator.java#L47) 在模板基础上限制 JSON 字段，加入前一轮语义，校验意图、置信度及字段，禁止模型决定价格、订单状态及数据库标识。[AiOrderSlotResolver L47](../../src/main/java/com/campus/runner/modules/ai/support/AiOrderSlotResolver.java#L47) 用校区分类、地点字典、本人地址等解析槽位，限制候选并检查缺项，澄清时合并前一轮信息。配置草稿有效期 30 分钟、最多 10 轮澄清、候选上限 5。

确认请求需明确同意。[AiOrderSlotResolver L129](../../src/main/java/com/campus/runner/modules/ai/support/AiOrderSlotResolver.java#L129) 拒绝在确认时改动影响价格的字段。[AppAiOrderServiceImpl L806](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiOrderServiceImpl.java#L806) 风险检查后进入事务，验证草稿状态、报价关联和可用性，调用正式建单，再带版本标记草稿已确认。验证依据为字段、状态和请求约束测试，没有真实模型识别率或转化数据。

### 5. 投诉辅助与传统规则

[AiComplaintFactAssembler L41](../../src/main/java/com/campus/runner/modules/ai/support/AiComplaintFactAssembler.java#L41) 组装订单时间线、证据与凭证元数据、消息及轨迹摘要，对部分文本脱敏。投诉检索在 AiComplaintAnalysisOrchestrator.java 第 116–124 行逐条核对学校、校区、发布状态与当前版本。该校验发生在全局向量召回之后，过滤可能减少可用片段数。客服未复用这段校验。[AiComplaintAnalysisCoordinator L100](../../src/main/java/com/campus/runner/modules/ai/support/AiComplaintAnalysisCoordinator.java#L100) 管理活动生成键和超时处理。[AiComplaintAnalysisOrchestrator L57](../../src/main/java/com/campus/runner/modules/ai/support/AiComplaintAnalysisOrchestrator.java#L57) 结合规则召回生成分析，校验后在无规则命中时把置信度上限设为 0.65。[AiComplaintResultValidator L51](../../src/main/java/com/campus/runner/modules/ai/support/AiComplaintResultValidator.java#L51) 限制允许的建议动作，补充固定免责声明。该分数是业务约束，没有概率校准证明。不能称为自动仲裁、视觉识别全部证据或完全防注入。

[DispatchAsyncTaskServiceImpl L437](../../src/main/java/com/campus/runner/modules/dispatch/service/impl/DispatchAsyncTaskServiceImpl.java#L437) 调加权评分引擎，距离、评级、信用和活跃度归一加权。[EtaDistanceCalculator L30](../../src/main/java/com/campus/runner/modules/eta/engine/EtaDistanceCalculator.java#L30) 用球面距离，[EtaRuleEngine L47](../../src/main/java/com/campus/runner/modules/eta/engine/EtaRuleEngine.java#L47) 由取货及配送分钟数生成预估区间，存在配置兜底。[EtaAsyncTaskServiceImpl L114](../../src/main/java/com/campus/runner/modules/eta/service/impl/EtaAsyncTaskServiceImpl.java#L114) 有回测入口。二者属于可解释的业务规则，没有证据表明使用训练所得 ETA 模型或大模型派单。

## 七、实验方法与取舍

同一请求可同时产生 HTTP 成功、业务拒绝或幂等重放，须分别统计。使用 JTL 的 phase、outcome 和 elapsed，先按角色分组，合并原始样本后取最近秩。交易 TPS 用实际新增成交数除以整批时间，不能用全部 HTTP 响应数代替。事务指标来自测试专用监听器，Hikari 与 Tomcat 峰值为采样值。详情见 [ACCEPT_RESULTS.md L3](../performance/ACCEPT_RESULTS.md#L3)、[ACCEPT_GOVERNANCE.md L5](../performance/ACCEPT_GOVERNANCE.md#L5)、[PHASE7_A0.md L5](../performance/PHASE7_A0.md#L5)、[TEST_REPORT.md L10](../testing/TEST_REPORT.md#L10) 和 [既有面试笔记](../testing/INTERVIEW_NOTES.md)。

源码与实验同时支持的优先项是事务前准入、三类死锁、幂等与超时可靠性。AI 项优先受控问数、下单草稿与版本化 RAG。主动舍弃普通列表管理、框架数量、未实测的推理效果、万人瞬时并发和生产稳定性承诺。
