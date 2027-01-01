# 07 · 从简历逐条回到源码

每节对应一个岗位版本中的一条，A 为 Java 后端，B 为 AI 应用，C 为 Java 全栈。T、A、F 等主题编号对应[证据表](02_TECHNICAL_EVIDENCE.md)中的主题。建议先读问题和链路，关掉笔记画出数据流，再以原始记录回答 5 个追问。同一能力在不同岗位下追问角度不同。

## A1 · 抢单准入

证据主题 T1。[AcceptTraffic L68](../../src/main/java/com/campus/runner/modules/order/admission/AcceptTraffic.java#L68) 入口 → [AppRunnerOrderController L45](../../src/main/java/com/campus/runner/modules/order/controller/AppRunnerOrderController.java#L45) → [AcceptAdmission L40](../../src/main/java/com/campus/runner/modules/order/admission/AcceptAdmission.java#L40) execute → 66 零等待锁 → 92–114 执行与排队 → 117 交易代理 → 126–165 归还与解锁。

**原理与设计理由**　同单用订单锁快速分流，不同订单用公平信号量控制进入数据库的速度。另一个信号量限制等待人数，超时只限制等待段。

**方案取舍**　普通 tryAcquire 可以绕过公平队列，故立即探测也用定时零等待。仅靠 RLock 无法约束许多不同订单，仅靠限流也不能选出订单胜者。

**依据**　[pooled.csv](../../logs/performance/queue/paired-final/pooled.csv)、[AdmissionQueueTest L75](../../src/test/java/com/campus/runner/modules/order/admission/AdmissionQueueTest.java#L75)。300/300，等待 P95 5393.89 ms，HTTP P95 6115 ms。

**局限**　同步占线程，8 与 92 是试点值。B0 对照缺失，异单全部到达时等待已满。

**学习顺序**　先手画两个订单的同时入站，再追中断、过期和提交后解锁异常，最后从 JTL 复算尾延迟。

1. 谁持有数据库连接，如何证明排队者未开始事务？
2. 为什么 8 个执行许可外还要 92 个等待名额？
3. 为何用定时 0 而非无参 tryAcquire？
4. 等待期间锁丢失或 owner 变化会发生什么？
5. 为什么不能把 8 秒等待直接当作 HTTP 超时？

## A2 · 交易一致性

证据主题 T2、T3。[AppRunnerOrderServiceImpl L302](../../src/main/java/com/campus/runner/modules/order/service/impl/AppRunnerOrderServiceImpl.java#L302) → [IdempotentService L32](../../src/main/java/com/campus/runner/modules/idempotent/service/IdempotentService.java#L32) → [AppRunnerOrderServiceImpl L422](../../src/main/java/com/campus/runner/modules/order/service/impl/AppRunnerOrderServiceImpl.java#L422) 条件更新 → 516 资金、560 统计、595 ETA → [IdempotentRecordMapper L103](../../src/main/java/com/campus/runner/modules/idempotent/mapper/IdempotentRecordMapper.java#L103)。另看 [AppOrderServiceImpl L797](../../src/main/java/com/campus/runner/modules/order/service/impl/AppOrderServiceImpl.java#L797) 已支付重入。

**原理与设计理由**　唯一键防同一次请求重复执行，摘要防参数换用；订单条件保护换键、不同用户和失效锁。代理完成后才释放许可。

**方案取舍**　Java 先查后改存在时间差，单靠请求号也挡不住不同用户。业务状态阻止重复迁移，Version 还可发现未改变状态的并发修改。

**依据**　[OrderIdempotencyIntegrationTest L166](../../src/test/java/com/campus/runner/testing/OrderIdempotencyIntegrationTest.java#L166)、[OrderAcceptConcurrencyIntegrationTest L247](../../src/test/java/com/campus/runner/testing/OrderAcceptConcurrencyIntegrationTest.java#L247)、[all-orders.tsv](../../logs/performance/queue/A3-queue-20261216-155216-486/all-orders.tsv)。三轮同单 3 次提交，各 1 胜者。

**局限**　接单摘要包括操作、跑腿员与订单标识。参数冲突首选建单更换报价的用例解释。成功键重放仍要通过入口鉴权和准入。

**学习顺序**　先读建单的 TreeMap 与摘要，再画接单 SQL，最后复述资金失败如何回滚。

1. 同一 requestId 换报价，与换 requestId 操作同一资源有什么不同？
2. MANDATORY 能阻止哪类错误调用？
3. UPDATE 影响零行是否一定是数据库故障？
4. 资金更新失败后为何不遗留幂等占位？
5. 断线后只凭业务返回码能否判定没成交？

## A3 · 死锁定位

证据主题 T4，T5 为扩展。[IdempotentRecordMapper L24](../../src/main/java/com/campus/runner/modules/idempotent/mapper/IdempotentRecordMapper.java#L24) → [IdempotentService L98](../../src/main/java/com/campus/runner/modules/idempotent/service/IdempotentService.java#L98) 重放或 [IdempotentRecordMapper L103](../../src/main/java/com/campus/runner/modules/idempotent/mapper/IdempotentRecordMapper.java#L103) 成功更新。对照 [同键锁图 L31](../../logs/transaction-evidence/pre-phase3/phase2-fix/A0/deadlock.txt#L31) 与 [跨表锁图 L6](../../logs/transaction-evidence/phase5-deadlock/final-fix/L0-matrix/mysql-window.log#L6)。

**原理与设计理由**　同键事务持 S 后互相申请 X。不同键时，事务一持状态二级索引锁等订单，事务二持订单等状态索引。EXPLAIN 和绑定 SQL 用来判断访问路径。

**方案取舍**　普通读可能沿用旧 Read View。删状态索引影响查询。拆分事务失去原子性。只读分支改共享当前读，更新分支限定唯一索引定位。

**依据**　[rounds.csv](../../logs/transaction-evidence/pre-phase3/phase2-fix/rounds.csv)、[verified-rounds.csv](../../logs/transaction-evidence/phase5-deadlock/final-fix/verified-rounds.csv)、[执行计划 L64](../../logs/transaction-evidence/phase5-deadlock/final-fix/L1-controlled/maven.log#L64)。433/1762、35/6100 各降到 0。

**局限**　无重试，未承诺消除所有死锁或降低 P95。索引名变更需同步检查 SQL。

**学习顺序**　先逐行标持锁和等待边，再读执行计划，最后用另一张图解释插入意向等待。

1. 为什么重复插入会持有 S 锁？
2. FOR SHARE 如何在 RR 下看到新提交结果？
3. 不同用户的唯一键为何会碰到同一二级索引？
4. FORCE INDEX 会不会跳过状态索引维护？
5. 缺失记录的间隙锁如何和插入意向形成循环？

## A4 · 可靠关单

证据主题 T6、T7。[OrderTimeoutTaskCreateServiceImpl L305](../../src/main/java/com/campus/runner/modules/timeout/service/impl/OrderTimeoutTaskCreateServiceImpl.java#L305) → [OutboxPublishScheduler L34](../../src/main/java/com/campus/runner/modules/timeout/scheduler/OutboxPublishScheduler.java#L34) → [OutboxEventPublishServiceImpl L134](../../src/main/java/com/campus/runner/modules/timeout/service/impl/OutboxEventPublishServiceImpl.java#L134) → [RocketMqDelayMessagePublisher L83](../../src/main/java/com/campus/runner/modules/timeout/mq/RocketMqDelayMessagePublisher.java#L83) → [OrderTimeoutConsumeServiceImpl L274](../../src/main/java/com/campus/runner/modules/timeout/service/impl/OrderTimeoutConsumeServiceImpl.java#L274) → [OutboxEventMapper L19](../../src/main/java/com/campus/runner/modules/timeout/mapper/OutboxEventMapper.java#L19)。

**原理与设计理由**　先提交业务和事件，发送后再标记发布。提前到达先重新安排投递；到期后竞争消费键并校验任务和订单状态。

**方案取舍**　直接在建单事务中发 MQ 会把两套提交时点耦合。无条件写成功可能永久挡住合法消费，随机换键又会绕过去重。

**依据**　[rounds.json](../../logs/transaction-evidence/phase5-fix/rounds.json) 与 [database.tsv](../../logs/transaction-evidence/phase5-fix/database.tsv) 按 event 对齐。60 个 S1 事件各两次模拟接收，一单一条关单日志。[summary.csv](../../logs/transaction-evidence/phase4-fix/ledger/summary.csv) 另证到期恢复。

**局限**　没有真实 Broker。同步发送持有数据库连接。失败返回可能只写日志；核验时间点不能外推永久可靠性。

**学习顺序**　先读发布确认，再画发送已受理但事务回滚的时间线，最后分析无消息重投时由谁触发。

1. 如何区分任务 ID、事件键、消费键和消息 ID？
2. 非 SEND_OK 为什么仍可能重复投递？
3. 原事件已发布怎样重新进入扫描？
4. 数据库 DEAD_LETTER 与 Broker DLQ 有何区别？
5. 如果订单已支付或到期前 2 秒消费会怎样？

## A5 · 运营问数的后端边界

证据主题 A1。[AdminAiOperationsController L77](../../src/main/java/com/campus/runner/modules/ai/controller/AdminAiOperationsController.java#L77) → [OpsAiQueryApplicationService L95](../../src/main/java/com/campus/runner/modules/ai/operations/application/OpsAiQueryApplicationService.java#L95) → [OpsMetricDataScopeResolver L26](../../src/main/java/com/campus/runner/modules/ai/operations/scope/OpsMetricDataScopeResolver.java#L26) → [OpsMetricToolExecutor L40](../../src/main/java/com/campus/runner/modules/ai/operations/metric/OpsMetricToolExecutor.java#L40) → [OpsOrderMetricReadMapper L59](../../src/main/java/com/campus/runner/modules/order/mapper/OpsOrderMetricReadMapper.java#L59)。

**原理与设计理由**　管理员身份与会话范围决定数据边界。后端把已验证计划变成有时间和校区参数的聚合命令，并在工具执行处再次鉴权。

**方案取舍**　模型不持有数据库执行权。只靠提示约束拦不住越权请求，自由 SQL 也难保证统一统计口径。

**依据**　[OpsMetricToolExecutor L46](../../src/main/java/com/campus/runner/modules/ai/operations/metric/OpsMetricToolExecutor.java#L46)、[OpsMetricToolExecutor L70](../../src/main/java/com/campus/runner/modules/ai/operations/metric/OpsMetricToolExecutor.java#L70)、[OpsMetricToolExecutor L85](../../src/main/java/com/campus/runner/modules/ai/operations/metric/OpsMetricToolExecutor.java#L85) 分别记录处理、成功、失败。按源码讲解。

**局限**　未验证所有角色的动态权限矩阵或真实问答准确率。

**学习顺序**　从平均接单时长 SQL 反查执行器，再到权限组件和控制器。

1. 普通管理员提交其他校区 ID 如何处理？
2. 会话默认校区如何参与范围校验？
3. 禁用工具与禁用某一指标有何不同？
4. 如何阻止模型生成任意 SQL？
5. 幂等重放和重新查询实时数据的语义有何区别？

## B1 · 受控工具调用

证据主题 A1、F3。[OpsAiQueryPlanner L30](../../src/main/java/com/campus/runner/modules/ai/operations/planning/OpsAiQueryPlanner.java#L30) → [OpsAiPlanValidator L28](../../src/main/java/com/campus/runner/modules/ai/operations/planning/OpsAiPlanValidator.java#L28) → [OpsAiQueryOrchestrator L81](../../src/main/java/com/campus/runner/modules/ai/operations/orchestration/OpsAiQueryOrchestrator.java#L81) → [OpsMetricExecutorRegistry L22](../../src/main/java/com/campus/runner/modules/ai/operations/metric/OpsMetricExecutorRegistry.java#L22) → [OpsAiAnswerGenerator L31](../../src/main/java/com/campus/runner/modules/ai/operations/analysis/OpsAiAnswerGenerator.java#L31) → [OpsAiSseExecutionListener L27](../../src/main/java/com/campus/runner/modules/ai/operations/stream/OpsAiSseExecutionListener.java#L27)。

**原理与设计理由**　模型基于目录生成受限 JSON 计划，服务端执行预注册指标，第二轮分析使用真实聚合结果。对指定格式错误提供一次修复。

**方案取舍**　查询数值适合确定性 SQL，纯向量检索无法稳定回答当前指标。固定执行阶段使工具边界可审计，无需开放式 Agent 循环。

**依据**　[六项指标 L7](../../src/main/resources/db/migration/V20260726_1602__p16_ops_ai_metric_catalog_seed.sql#L7)、[AiProperties L358](../../src/main/java/com/campus/runner/modules/ai/config/AiProperties.java#L358) 默认单次 5 项。[OpsAiQueryPersistenceService L55](../../src/main/java/com/campus/runner/modules/ai/operations/persistence/OpsAiQueryPersistenceService.java#L55) 记录请求。

**局限**　无原生 tools 协议、MCP 或自由重规划证据。六种执行器不等于六种可随时调用的工具。

**学习顺序**　用取消率举例，写出计划字段，逐步检查注册、授权、执行、结果解释与日志。

1. 模型决定什么，哪些参数由代码决定？
2. 重复编码或未知指标怎样处理？
3. 规划与分析分别在什么情况下修复？
4. 为什么同一工具能对应多个 Java 执行器？
5. 如何设计非法计划率与数值一致性的离线评测？

## B2 · RAG 知识库

证据主题 A2。[AdminAiKnowledgeServiceImpl L3203](../../src/main/java/com/campus/runner/modules/ai/service/impl/AdminAiKnowledgeServiceImpl.java#L3203) → [AdminAiKnowledgeServiceImpl L2098](../../src/main/java/com/campus/runner/modules/ai/service/impl/AdminAiKnowledgeServiceImpl.java#L2098) → [AiKnowledgeIndexConsumeServiceImpl L138](../../src/main/java/com/campus/runner/modules/ai/service/impl/AiKnowledgeIndexConsumeServiceImpl.java#L138) → [AiKnowledgeTextChunker L78](../../src/main/java/com/campus/runner/modules/ai/rag/chunk/AiKnowledgeTextChunker.java#L78) → [OllamaEmbeddingProvider L81](../../src/main/java/com/campus/runner/modules/ai/rag/embedding/OllamaEmbeddingProvider.java#L81) → [QdrantVectorStoreClient L121](../../src/main/java/com/campus/runner/modules/ai/rag/vector/QdrantVectorStoreClient.java#L121) → [AiKnowledgeIndexConsumeServiceImpl L851](../../src/main/java/com/campus/runner/modules/ai/service/impl/AiKnowledgeIndexConsumeServiceImpl.java#L851)。

**原理与设计理由**　版本隔离编辑和发布。按文档、版本、片序生成确定性 UUID，写向量及元数据。任务锁和状态判断约束同一任务的重复投递。

**方案取舍**　随机点 ID 会导致相同位置反复生成新点。同步发布会让管理操作等待整个嵌入过程。异步索引带来暂态和恢复成本。

**依据**　[AiKnowledgeNoGeneratorTest L12](../../src/test/java/com/campus/runner/modules/ai/support/AiKnowledgeNoGeneratorTest.java#L12)、[application.yml L433](../../src/main/resources/application.yml#L433)、[campus_runner_schema.sql L500](../../campus_runner_schema.sql#L500)。配置 800/120、1024 维，点 ID 具备单测。

**局限**　非精确 token 切分，重叠区句界可能阻止起点前进。跨库写入不原子，旧版下线需在检索端复核。

**学习顺序**　手推一段文本的三个窗口，再追任务重复投递、版本切换和 Qdrant 失败。

1. 为什么是 800 和 120，是否实测最优？
2. 只有重叠区有标点时下一段能前进吗？
3. 版本重建后块数减少，旧点如何处理？
4. Qdrant 成功而 MySQL 回滚会怎样？
5. 如何验证下线文档不再被召回？

## B3 · 智能客服

证据主题 A3。[AppAiCustomerServiceImpl L106](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiCustomerServiceImpl.java#L106) → [AppAiCustomerServiceImpl L415](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiCustomerServiceImpl.java#L415) → [AppAiCustomerServiceImpl L481](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiCustomerServiceImpl.java#L481) → [AppAiCustomerServiceImpl L513](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiCustomerServiceImpl.java#L513) → [AppAiCustomerServiceImpl L646](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiCustomerServiceImpl.java#L646) → [AppAiCustomerServiceImpl L341](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiCustomerServiceImpl.java#L341)。

**原理与设计理由**　订单数据重新查库并校验归属，平台规则通过向量召回补充。消息可关联引用和工具上下文，用户能发起人工接管。

**方案取舍**　订单状态随时变化，不宜把实时状态固化到文档向量里。程序直接查询已绑定订单，避免任由模型拼接订单标识。

**依据**　[AiCustomerChatRequest L23](../../src/main/java/com/campus/runner/modules/ai/dto/AiCustomerChatRequest.java#L23) 默认开关、[AdminAiCustomerServiceImpl L125](../../src/main/java/com/campus/runner/modules/ai/service/impl/AdminAiCustomerServiceImpl.java#L125)、[chat.js L272](../../../campus-runner-miniapp-base/pages/ai-customer-service/chat.js#L272)。仅源码能力。

**局限**　会话持久化不代表历史进入 Prompt。客服与投诉的版本过滤不同，模型失败记录存在回滚风险。

**学习顺序**　先读提示实际内容，逐项追溯来源，再检查会话权限和人工接管状态。

1. 如何阻止访问别人的订单？
2. 向量检索失败和模型失败走什么不同分支？
3. 引用列表能证明回答每个事实都有依据吗？
4. 消息历史是否直接成为大模型记忆？
5. SSE 异步线程能否沿用登录上下文和事务代理？

## B4 · 自然语言下单

证据主题 A4、T3。[AiOrderDraftParseOrchestrator L41](../../src/main/java/com/campus/runner/modules/ai/support/AiOrderDraftParseOrchestrator.java#L41) → [AiOrderSlotResolver L47](../../src/main/java/com/campus/runner/modules/ai/support/AiOrderSlotResolver.java#L47) → [AppAiOrderServiceImpl L366](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiOrderServiceImpl.java#L366) clarify → [AppAiOrderServiceImpl L1399](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiOrderServiceImpl.java#L1399) → [AppAiOrderServiceImpl L1600](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiOrderServiceImpl.java#L1600)。

**原理与设计理由**　区分文本意图、已解析槽位、可用报价和已确认订单。模型返回语义候选，后端从用户所在学校校区解析真实实体，确认事务仍走正式建单。

**方案取舍**　模型直接给出金额、ID 或订单状态缺乏业务授权与时效验证。需要用户确认和正式计价。

**依据**　[AiOrderSlotResolverTest L27](../../src/test/java/com/campus/runner/modules/ai/support/AiOrderSlotResolverTest.java#L27) 禁改计价字段，[AiOrderRequestValidationTest L41](../../src/test/java/com/campus/runner/modules/ai/dto/AiOrderRequestValidationTest.java#L41) 要求显式确认，[AiOrderDraftStatusEnumTest L9](../../src/test/java/com/campus/runner/modules/ai/enums/AiOrderDraftStatusEnumTest.java#L9) 验证状态。

**局限**　测试不代表所有自然语言都能解析正确，也未评估误下单率。

**学习顺序**　先演示缺少目的地，再讲补充语义、重新报价、并发确认。

1. 模型返回未定义字段会怎样？
2. 两个校区有同名地点如何选？
3. 追问时保留了哪些上一轮信息？
4. 为什么确认时有些字段修改必须重新报价？
5. 草稿状态更新失败，已插入的订单怎么办？

## B5 · 投诉辅助

证据主题 A5。[AiComplaintAnalysisCoordinator L100](../../src/main/java/com/campus/runner/modules/ai/support/AiComplaintAnalysisCoordinator.java#L100) → [AiComplaintFactAssembler L41](../../src/main/java/com/campus/runner/modules/ai/support/AiComplaintFactAssembler.java#L41) → [AiComplaintAnalysisOrchestrator L100](../../src/main/java/com/campus/runner/modules/ai/support/AiComplaintAnalysisOrchestrator.java#L100) → [AiComplaintPromptBuilder L1](../../src/main/java/com/campus/runner/modules/ai/support/AiComplaintPromptBuilder.java#L1) → [AiComplaintResultValidator L22](../../src/main/java/com/campus/runner/modules/ai/support/AiComplaintResultValidator.java#L22) → [AiComplaintAnalysisOrchestrator L77](../../src/main/java/com/campus/runner/modules/ai/support/AiComplaintAnalysisOrchestrator.java#L77)。

**原理与设计理由**　用真实记录构建时间线，检索后核验校区、文档发布状态与生效版本。动作枚举、置信度界限和免责声明由代码执行。

**方案取舍**　仅提示模型谨慎回答无法阻止其建议越权操作。遇到规则不足，限制表达可信度并保留人工处理。

**依据**　[AiComplaintContentSafetyServiceTest L13](../../src/test/java/com/campus/runner/modules/ai/support/AiComplaintContentSafetyServiceTest.java#L13)、[AiComplaintResultValidatorTest L28](../../src/test/java/com/campus/runner/modules/ai/support/AiComplaintResultValidatorTest.java#L28)、[AiComplaintPromptBuilderTest L14](../../src/test/java/com/campus/runner/modules/ai/support/AiComplaintPromptBuilderTest.java#L14)。0.65 是规则值。

**局限**　检索后过滤可能耗尽候选。脱敏和动作校验无法验证模型的所有判断；未直接理解图片证据。

**学习顺序**　沿一次后台投诉分析查证据来源，手工构造越权动作、空召回、过高置信度三种反例。

1. 聊天记录中有提示注入如何处理？
2. 为什么召回后还要核对生效版本？
3. 无规则时 0.65 怎么解释？
4. 哪些输出不符合契约会被拒绝？
5. 并发生成和长期卡在处理中如何处理？

## C1 · 跨端交易

证据主题 F1、T2、T3。[order-create.js L488](../../../campus-runner-miniapp-base/pages/order-create/order-create.js#L488)、[order-create.js L631](../../../campus-runner-miniapp-base/pages/order-create/order-create.js#L631) → [AppOrderServiceImpl L256](../../src/main/java/com/campus/runner/modules/order/service/impl/AppOrderServiceImpl.java#L256) → [order-detail.js L536](../../../campus-runner-miniapp-base/pages/order-detail/order-detail.js#L536) → [AppOrderServiceImpl L723](../../src/main/java/com/campus/runner/modules/order/service/impl/AppOrderServiceImpl.java#L723) → [runner-order-hall.js L538](../../../campus-runner-miniapp-base/pages/runner-order-hall/runner-order-hall.js#L538)。

**原理与设计理由**　小程序负责同一操作请求号和界面状态，后端以登录身份和业务状态判定操作。Admin 与 App 登录分离，跑腿员还要通过档案校验。

**方案取舍**　仅在按钮上禁用重复点击没有覆盖网络重发，客户端传入的身份或金额也不可信。

**依据**　[SaTokenConfig L89](../../src/main/java/com/campus/runner/config/SaTokenConfig.java#L89)、[AppRunnerOrderServiceImpl L1480](../../src/main/java/com/campus/runner/modules/order/service/impl/AppRunnerOrderServiceImpl.java#L1480)、[OrderIdempotencyIntegrationTest L182](../../src/test/java/com/campus/runner/testing/OrderIdempotencyIntegrationTest.java#L182)。

**局限**　真实 HTTP 使用合成换码，不代表微信登录服务、真机交互或支付渠道已联调。

**学习顺序**　从下单按钮追一次请求，再人为区分同键重发和换键模拟支付。

1. 在哪里生成并保留接单请求号？
2. 后台与跑腿员如何分别鉴权？
3. 两个用户使用同一请求号是否冲突？
4. 报价过期或不属于当前用户如何处理？
5. 前端超时但后端已提交如何确认？

## C2 · 抢单体验

证据主题 T1、T2。[request.js L37](../../../campus-runner-miniapp-base/utils/request.js#L37) → [runner-order-hall.js L436](../../../campus-runner-miniapp-base/pages/runner-order-hall/runner-order-hall.js#L436) → [AcceptTraffic L68](../../src/main/java/com/campus/runner/modules/order/admission/AcceptTraffic.java#L68) → [AcceptAdmission L66](../../src/main/java/com/campus/runner/modules/order/admission/AcceptAdmission.java#L66) → [AppRunnerOrderServiceImpl L471](../../src/main/java/com/campus/runner/modules/order/service/impl/AppRunnerOrderServiceImpl.java#L471)。

**原理与设计理由**　48001 表示资格竞争，48003 代表繁忙，48004 代表依赖异常，48007、48008 是容量满和等待超时。真正接单需订单条件更新并提交。

**方案取舍**　区分临时失败与业务终态，避免用“已接走”误导用户，也避免同单重复排队或盲目重试。

**依据**　[latencies.csv](../../logs/performance/queue/paired-final/latencies.csv)、[rounds.csv](../../logs/performance/queue/paired-final/rounds.csv)。三轮热点各一胜，独立百单三轮首发全成。

**局限**　服务端能区分不代表所有前端已针对全部新码提供专门 UI。10 秒小程序超时仍可能早于业务完成。

**学习顺序**　先解释返回码，再读取 JTL 中成功和竞争中两类样本，最后核对数据库。

1. 为何没有获得锁不代表已经成交？
2. 服务端排队是否会占用 Tomcat 线程？
3. 如何确定百人不是只有配置上的线程数？
4. 整体 P95 与胜者 P95 为什么差距很大？
5. 如何核对某个用户是否已成功接单？

## C3 · 实时沟通

证据主题 F2。[realtimeSocket.js L186](../../../campus-runner-miniapp-base/utils/realtimeSocket.js#L186)、[index.vue L518](../../../campus-runner-admin/src/views/RealtimeConversations/index.vue#L518) → [RealtimeHandshakeInterceptor L50](../../src/main/java/com/campus/runner/modules/realtime/websocket/RealtimeHandshakeInterceptor.java#L50) → [RealtimeWebSocketTicketServiceImpl L238](../../src/main/java/com/campus/runner/modules/realtime/service/impl/RealtimeWebSocketTicketServiceImpl.java#L238) → [AppRealtimeConversationServiceImpl L747](../../src/main/java/com/campus/runner/modules/realtime/service/impl/AppRealtimeConversationServiceImpl.java#L747) → [AppRealtimeConversationServiceImpl L1804](../../src/main/java/com/campus/runner/modules/realtime/service/impl/AppRealtimeConversationServiceImpl.java#L1804)。

**原理与设计理由**　先申请短效票据，握手原子消费后校验登录类型和过期时间。已持久化消息通过事务同步回调推送，游标接口可补读。

**方案取舍**　拆开的 GET 和 DEL 可被并发复用。事务内推送可能让客户端看到已回滚消息，提交后发送仍需历史记录兜底。

**依据**　[detail.js L337](../../../campus-runner-miniapp-base/pages/conversation/detail.js#L337)、[detail.js L460](../../../campus-runner-miniapp-base/pages/conversation/detail.js#L460)、[AppRealtimeConversationServiceImpl L424](../../src/main/java/com/campus/runner/modules/realtime/service/impl/AppRealtimeConversationServiceImpl.java#L424)。源码路径，未见 WebSocket 专项报告。

**局限**　握手校验失败可能已经消耗票据，需重新申请。推送非持久投递，不承诺自动补发。

**学习顺序**　先读两端握手，再看一次性消费，最后按提交前后两个故障时刻推演。

1. 为什么不直接用长期令牌做握手参数？
2. 并发握手同一票据只有谁成功？
3. 票据类型校验失败是否还能复用？
4. 事务提交后进程退出，消息还能查到吗？
5. 游标分页如何应对新消息插入？

## C4 · 智能下单交互

证据主题 A4、F1。[create.js L204](../../../campus-runner-miniapp-base/pages/ai-order/create.js#L204) → 237 澄清 → 280 报价 → 341 确认。[ai-order.js L11](../../../campus-runner-miniapp-base/services/ai-order.js#L11) → [AppAiOrderServiceImpl L719](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiOrderServiceImpl.java#L719) → [AppAiOrderServiceImpl L1614](../../src/main/java/com/campus/runner/modules/ai/service/impl/AppAiOrderServiceImpl.java#L1614)。

**原理与设计理由**　将不确定的文本输入收敛成用户可确认的结构化草稿。服务端验证字段、风险和报价，确认阶段使用草稿版本控制。

**方案取舍**　直接把模型输出塞进普通下单接口会丢失澄清过程，也难以区分失效报价与用户最终确认。

**依据**　[AiOrderRequestValidationTest L15](../../src/test/java/com/campus/runner/modules/ai/dto/AiOrderRequestValidationTest.java#L15)、[AiOrderSlotResolverTest L33](../../src/test/java/com/campus/runner/modules/ai/support/AiOrderSlotResolverTest.java#L33)、[AiOrderSlotResolver L129](../../src/main/java/com/campus/runner/modules/ai/support/AiOrderSlotResolver.java#L129)。与 B4 共用后端。

**局限**　未测真机断网、跨端恢复及最终转化率。

**学习顺序**　先梳理四个按钮及载荷，再对照后端状态机，练习报价失效时如何提示用户。

1. 提交解析与确认的请求号怎样传递？
2. 哪些不确定字段需要继续澄清？
3. 用户返回修改地址时旧报价还能用吗？
4. 模型响应与数据库实体 ID 如何关联？
5. 两个页面同时确认同一草稿如何防重复？

## C5 · 运营问数

证据主题 F3、A1。[Operations.vue L276](../../../campus-runner-admin/src/views/AdminAi/Operations.vue#L276) → [index.ts L60](../../../campus-runner-admin/src/api/adminAiOperations/index.ts#L60) → [postSseRequest.ts L72](../../../campus-runner-admin/src/utils/postSseRequest.ts#L72) → [AdminAiOperationsController L90](../../src/main/java/com/campus/runner/modules/ai/controller/AdminAiOperationsController.java#L90) → [OpsAiStreamApplicationService L87](../../src/main/java/com/campus/runner/modules/ai/operations/stream/OpsAiStreamApplicationService.java#L87) → [OpsAiSseExecutionListener L27](../../src/main/java/com/campus/runner/modules/ai/operations/stream/OpsAiSseExecutionListener.java#L27)。

**原理与设计理由**　POST 可携带请求体与幂等信息。前端从 ReadableStream 读取字节，TextDecoder 处理 UTF-8 分块，累积事件后更新展示。后端处理心跳和取消信号。

**方案取舍**　浏览器内建 EventSource 不直接提供该 POST 交互。阶段反馈适合有限分析任务，不需要双向长连接。

**依据**　[Operations.vue L198](../../../campus-runner-admin/src/views/AdminAi/Operations.vue#L198) 事件合并、[Operations.vue L504](../../../campus-runner-admin/src/views/AdminAi/Operations.vue#L504) 数据展示、[OpsAiStreamCoordinator L136](../../src/main/java/com/campus/runner/modules/ai/operations/stream/OpsAiStreamCoordinator.java#L136) 生命周期。

**局限**　部分内容以 JSON 呈现，主链不等于模型逐 token 输出。中止 HTTP 不保证立即停止在途模型调用。

**学习顺序**　从流读取循环开始，检查事件分隔、分析文本、done 和中断处理，再看后端回调。

1. 为什么用 fetch 而非 EventSource？
2. 中文字符跨块拆分如何解码？
3. 工具事件和分析事件分别何时发出？
4. AbortController 能否保证远端不再计费？
5. 为什么最终结果还需要可查询的持久记录？
