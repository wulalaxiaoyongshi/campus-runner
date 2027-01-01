# 校园跑跑交易一致性实验记录

## Phase 6 归档复核（2026-12-11）

本次只整理现有五份测试文档。先读取各批次 Maven 日志的最终汇总，再解析最终 23 份 Surefire XML，与修复前 22 份 XML 按测试类名和用例名比较。得到 129 项全部通过，原 123 项缺失数为 0。最终运行基于工作区 HEAD `e5eba74acc4f6c967cedcb9131dfdfe476f5c07d` 加未提交修改；复现具体 SQL 还需使用归档源码或其指纹。[HEAD](../../logs/transaction-evidence/phase5-deadlock/final-fix/git-head-after.txt) · [生产差异](../../logs/transaction-evidence/phase5-deadlock/final-fix/production.diff) · [修复后 Mapper SHA-256](../../logs/transaction-evidence/phase5-deadlock/final-fix/after.sha256)

对 A0/A1、D0/D1、S0/S1、L0/L1 的逐轮或逐事件记录分别聚合，并与 Phase 3、4、5 的正式矩阵交叉核对。两种 35 次死锁分别属于早期重复建单的 162 个请求和最终抢单 L0 的 6,100 个请求，各自保留分母及来源。正式矩阵、预期触发的死锁和完整回归分别计数。[全阶段对照与历史失败](TEST_REPORT.md)

按 SHA-256 重算最终验收清单 124 项、历史基线清单 97 项，各自不匹配数均为 0。最后一次实验归档记录显示死锁日志设置恢复为 0、3307 已停、MySQL80 运行且 3306 监听。Phase 6 未重启实例、重跑 Maven 或修改生产与测试代码。[最终验收清单](../../logs/transaction-evidence/phase5-deadlock/final-fix/manifest.json) · [历史清单](../../logs/transaction-evidence/phase5-deadlock/final-fix/verified-baselines.json) · [日志设置](../../logs/transaction-evidence/phase5-deadlock/final-fix/L1-regression/window.txt) · [实验结束状态](../../logs/transaction-evidence/phase5-deadlock/final-fix/L1-regression/shutdown.txt)

## Phase 1 开发记录

日期为 2026-12-04，工作分支 test/order-consistency，起点 HEAD 为 e5eba74acc4f6c967cedcb9131dfdfe476f5c07d。POM、生产源码与迁移已有用户未提交工作；按工作区当前内容编译。全程没有暂存、提交、推送或还原用户文件。

| 操作 | 实际命令或入口 | 结果与决定 |
|---|---|---|
| 核验导出 | Get-FileHash、按语句类型扫描、对照实体 @TableName 和近期迁移 | 已扫描到的显式 @TableName 字符串均有对应表。101 张表均定义为 InnoDB，101 条 DROP、3 条 SET；没有业务行导入语句。导出头含来源主机等环境信息，原件保留并加入后端 .gitignore |
| 检查本机 | Get-Command、Get-Service、netstat -ano -p tcp | mysql/mysqld 可用；MySQL80 监听 3306，PID 7684；开始前 3307 空闲。没有观察到本机 6379、9876、10911 TCP 监听或名为 Redis/RocketMQ 的进程。未探测远程服务 |
| 隔离与初始化 | TestMySQL.ps1 Start | 新配置、新目录、独立 UUID。专属实例首次建立账号通过关闭 TCP 的共享内存连接完成 |
| 首次启动自检失败 | Start 的 Wait-Ready | 原始错误为 `ERROR 1045 (28000): Access denied for user 'root'@'127.0.0.1' (using password: YES)`。账号 root@localhost 已建成，而正常启动时自检尝试 TCP root。修正为管理走专属共享内存，业务测试走 TCP |
| 恢复过程 | 核对 PID、命令行、@@server_uuid、@@datadir、@@port | 初版进程没有可认证的 TCP 管理通道。尝试 Windows 命名事件返回 `No handle of the given name exists.`。在核验上述身份并获工具审批后，仅终止尚无业务表的测试进程 PID 21448，保留数据目录并重启。没有操作 MySQL80。最终脚本日常 Stop 使用经认证的 SQL SHUTDOWN |
| 导入 | TestMySQL.ps1 InitSchema、再次 InitSchema、Check | 实际依次创建 101、0 张表，规则只有一条。身份与索引证据在 mysql-check.txt |
| 第一次冒烟 | TestMySQL.ps1 Env，mvn "-Dtest=TransactionEnvironmentSmokeTest" test | 当前工程正常编译，6/6 通过。耗时 52.025 秒为整次 Maven 生命周期，含编译；日志 maven-01.log。测试框架输出 Mockito 自挂载提示，测试代码没有创建数据库替身 |
| 生命周期复查 | Query、Stop 两次、Start 两次、Identity、InitSchema、Query | 两次停止成功；重复启动显示同一 PID 13668 和同一 UUID；再次初始化创建 0 张表。前后查询文件哈希相同，独立 mysql.exe 查得首次执行的三条提交记录 |
| 收紧授权并复跑 | InitSchema、Check、Env、同一 Maven 命令 | MySQL 库级授权允许通配符。对 partial_revokes 关闭的情况转义库名下划线，并撤销测试实例内旧的模糊 SELECT 授权；表级写权限限幂等表。最终 6/6 通过，日志 maven-final.log |
| 最终核对 | Query、Stop、Get-Service、netstat、密码文本匹配检查 | 两轮共产生 6 条状态 1 的合成记录。3307 已停止监听；MySQL80 仍为 Running、3306/PID 7684。专属实例密码未匹配本次收集的日志、Surefire 输出及 mysql.err |

## 文件变更

本阶段新增 11 个文件，另修改后端 .gitignore 一处。新增脚本为 scripts/testing/TestMySQL.ps1 和 timeout-rule.sql；测试代码为 IntegrationTestBase、TestDatabaseIdentity 和 TransactionEnvironmentSmokeTest；测试资源为 application-test.yml；五份文档位于本目录。未修改 pom.xml 或 src/main。运行文件在用户 LocalAppData 和已被忽略的 target 中；原始导出 SHA-256 见 TEST_REPORT.md。git diff 默认不列未跟踪新增文件，复核时要同时看 git status --short --untracked-files=all。

## 测试设计

仅建真实事务所需的 Spring Bean。入口必须是 Spring AOP 代理；MyBatis 使用同一 Hikari 数据源，JdbcTransactionManager 将连接绑定到当前事务线程。每次 execute 都由独立的 TransactionTemplate 调用包住，方法返回或抛错后事务已经结束。断言通过事务外 JdbcTemplate 自动提交查询检查可见结果，最终还换了 mysql.exe 客户端复查。在同一池中先后借到同一个物理连接也是不同的事务；测试不依赖连接池必须换一条物理连接。

未为第一阶段预建空的并发执行器、用户上下文或订单夹具。完整接口请求需要真实用户身份和额外业务表授权，在第二阶段经确认后按实际需要加入。

## 第二阶段 · 2026-12-07

沿用 3307、原 UUID、原有 101 张表。按验证后的管理通道执行 OrderAccess。原 MySQL80 全程未作为交易目标，开始与结束检查均显示 3306/PID 6928；结束时已停止测试实例。

新增 OrderFixture、AfterTimeoutTask、OrderIdempotencyIntegrationTest 和 order-test-ledger.sql。修改 IntegrationTestBase 的 MyBatis 自动填充配置、TestMySQL.ps1 的表级授权及死锁取证操作，并更新五份文档。未改生产代码或依赖。夹具使用 JDBC 和已提交事务生成用户、类别、取送地点和报价，复用真实建单/支付生成业务状态。待支付规则复用第一阶段种子并查验。每个线程绑定 Sa-Token 测试请求上下文，使用 StpKit.APP 签发的 token 和框架内存登录存储；生产 Service 仍验证用户、报价归属和状态。ETA、派单缓存使用 Mockito 替身，真实数据库写 Outbox，未启动发布器或 Broker。

先执行 Maven 方法选择器 #id01，暴露手工 MyBatis 工厂遗漏生产自动填充，报 Column 'create_time' cannot be null。接入项目的 MybatisPlusMetaObjectHandler。第一次 #id01+id02+id03+id04 运行又发现 outbox_event 的 FOR UPDATE 权限不足，补齐专用账户表级 UPDATE。保留两个失败轮次，排障数据未混入最终验收。

ID01–08 独立批次里 ID02 四组死锁为 0、2、15、26。ID09 首次按两端 thread_id 匹配未观测成功，诊断显示引擎返回相同的 requesting_thread_id 和 blocking_thread_id。改为由首事务读取自己的 engine_transaction_id，与等待边的 blocking_engine_transaction_id 精确匹配；等待方仍校验连接 ID、表、唯一索引和 WAITING 状态。单独复跑观察到连接 72 等待事务 5297，首单 80 回滚，第二单 81 提交。最终联合回归独立生成数据，结果见 TEST_REPORT.md。

原始每批 Maven、Surefire 与故障记录位于 target/transaction-test-evidence/phase2 下的 01、01-04、01-08、09、09-diag、09-trx、final。

## Phase 2.1 · 2026-12-07

先归档恢复材料，再启动原实例。baseline 保存 HEAD e5eba74acc4f6c967cedcb9131dfdfe476f5c07d、未提交文件状态、已跟踪差异、原 test 和幂等包、旧 Surefire 与完整第二阶段证据及哈希。记录了 i9-14900HX、24 核 32 逻辑处理器、本机内存 16890322944 字节、MySQL 配置和 Maven 版本。A0/project 另存当时 src、pom.xml 与加计时后的同一 ID02；A1 的 production.diff 仅涉及通用幂等 Service 与 Mapper。

对 37 个生产文件的 87 个 idempotentService.execute 调用位置及上下文做了检索归档。覆盖订单、跑腿、售后、评价信用、定价、提现、风控、实时、ETA、派单、AI、OCR、超时管理和监控等模块。它们传入首次处理回调，没有调用通用 Mapper 的排他读。管理分页、运营 AI 专用写路径单独检查，范围见 INTERVIEW_NOTES。通用重复分支直接返回回放值或拒绝；原 tryInsert、markSuccess 及业务事务边界没有改动。

在隔离副本 A0 运行原矩阵和额外十轮，34 项中 33 项最终成功数断言失败，同键数据库副作用断言均通过。只变更生产 SQL 与方法名后，A1 的 34 项全部通过。原始日志包含每轮请求键和分类。全量 mvn test 独立回归 43 项全部通过。FIX01 专门触发的最后一次死锁图按唯一实验键核对，归档在 regression/fix01-deadlock.txt。独立 mysql 客户端按 68 个键核对每个键只对应一张订单、成功快照关联正确、报价核销版本为 1、日志/任务/两种事件各一。结束时 3307 已关闭，开发 MySQL80 在 3306 运行，PID 6928。

**方案 B 设计（未部署）。** A1 本轮正常建单请求没有 1213，故保留 A1 单因素结论。若要单独验证，可在独立测试外层协调器中对代理后的 AppOrderService.createOrder 做至多三次总尝试。协调器进入时要求没有活动事务，每次使用同一用户、原键及从相同输入构造的 DTO。Service 代理自己开启事务；捕获点必须在代理调用返回异常之后，此时死锁牺牲事务已结束。逐层识别 SQLException.vendorCode=1213；对业务异常、1205、连接超时及提交结果未知直接向上抛出。前两次 1213 后在事务外随机退避，例如 5–20、10–40 毫秒，遇中断立即退出。分别记录初次死锁、额外尝试、最终成功重试和最终失败，不在 MANDATORY 方法里循环。

该入口的订单、核销、日志、ETA 和超时 Outbox 同库提交，投递另行执行。其他入口的缓存驱逐、外部 AI、资金渠道或即时消息需逐条审计，不能直接套用统一重试。另选 TransactionTemplate 时避免在已有事务内以 REQUIRED 重试；不要用同类自调用绕过 Spring 代理。若采用 Spring Retry 或全局 AOP，需确认新增依赖和切面位次，目前未引入。FIX06 的独立验证设计是在同一业务键下让第一次真实写入后产生指定 1213，再核验首次订单消失、新事务提交一次；再对每次都触发 1213、参数错误各做一组，验证恰好达到上限或零次重试。A2 应与 A1 用同一矩阵对照，并把退避纳入延迟统计。

## 第三阶段 · 2026-12-07 本机执行

1. 在 test/order-consistency、HEAD e5eba74acc4f6c967cedcb9131dfdfe476f5c07d 的未提交工作区开始。先清点历史证据，再复制 188 个关键文件至 Git 忽略的 logs/transaction-evidence/pre-phase3，逐文件复核 SHA-256。索引 index.csv 保留来源、阶段和版本。原始数据目录与凭据留在用户私有目录。
2. 复用现有启动器、TestDatabaseIdentity、IntegrationTestBase 和 OrderFixture。AcceptAccess 只处理固定测试库的 runner_profile、runner_order_recommendation、order_fund_record 权限及独立 it_accept_control 表。已有 OrderAccess 负责建单支付等权限。独立库仍为 3307、8.0.46、RR、Hikari 4。
3. 跑腿员资料直接通过 SQL 创建，以受控方式预设已认证账号、可接单档案和有效推荐。每轮在一个夹具事务提交后再从库读回各人的初值。订单和资金通过真实 createOrder/mockPay 生成。APP 登录使用 Sa-Token 测试请求上下文，每个线程绑定 token、核对用户 ID、新建 DTO。Service 由 Spring 代理开启事务，测试方法无外层事务。ETA 和派单缓存使用 Mockito 替身，配送反馈服务未在接单路径调用。真实 Mapper 负责更新所有业务行及 Outbox。
4. 分批运行 ac01、ac02–06、ac07–08、机制对照和强化的 ac07，每批有独立 Maven 日志。AC03 从真实 Statement 取连接和绑定好的 UPDATE，在执行前暂停并在返回后记录行数。AC07 在真实 Mapper 成功写入多表后、标记幂等成功前抛错。单独预留的物理连接不参与写事务。AC08 在各自更新之后同时持锁才放行。线程、连接等待点均有界。
5. 全部专项通过后运行 `-Daccept.formal=true` 的 ac04。formal/maven.log 存所有原始样本。Export-AcceptEvidence.ps1 从独立 mysql.exe 读取本轮订单、资金、快照、日志、ETA、推荐和累计数，按 requestId 对齐，不从日志反推数据库值。
6. 完整回归前两次各 62 项中有一项报错。分别是旧 FIX01 和 FIX02 在重复插入后的屏障超时。diagnostic/maven.log 记录事务 19081 在 PRIMARY supremum 上请求 X,INSERT_INTENTION，被 19080 的 X 阻塞。一线程等 MySQL，持锁者在 Java 等屏障，通用锁定读尚未执行。这类等待不会由 InnoDB 单独检测为 Java + 数据库的死锁。
7. 在隔离机制实验先试过会话 insert_id，后续 FIX02 夹具首次插入意外返回零，保留 isolated-primary 的失败报告并移除该实现。最终方案为每个实验线程预留独立的空主键（事务回滚释放行，另写入并提交后继记录），在测试 SQL 中显式绑定该主键，仍争用相同的业务唯一键，仍断言重复插入影响零行。其余锁定读、受害事务数量、响应和双屏障断言保留。可选 locks.naturalPrimary 模式继续执行真实 tryInsert 与原分配方式。该调整限于 FIX01/02 机制实验；订单创建、抢单和 AC05 等完整调用均继续使用生产 Mapper。未更改生产代码、连接池、超时或重试策略。
8. regression-final 的完整 mvn test 为 62/62。final-deadlock.txt 中的业务键与本次 FIX01 匹配，双方持 uk_idempotent_key 的 S 并申请 X。以原脚本停止 3307，shutdown.txt 记录 MySQL80 仍在 3306 监听，PID 6928。

阶段证据按批次保存于 target/transaction-test-evidence/phase3 并复制至 logs/transaction-evidence/phase3。后者的 index.csv 与 source/ 中的文件指纹共同标识未提交工作区的测试实现。

## Phase 4 · 2026-12-08

- 开始时逐件校验 pre-phase3 的 188 个文件及 phase3 的 156 个文件，与其 SHA-256 索引全部匹配。仍在 test/order-consistency 的未提交工作区，HEAD e5eba74acc4f6c967cedcb9131dfdfe476f5c07d。旧 FIX01/02 的自然主键入口与诊断文件保留。新证据从首次运行起直接写入 Git 忽略的 logs/transaction-evidence/phase4。
- 使用 TestMySQL.ps1 Start、Identity、PaymentTimeoutAccess、Check 和 Env。身份检查确认 8.0.46、campus_runner_test、3307、RR 以及原 UUID。Hikari 上限 4。PaymentTimeoutAccess 复用私有管理通道和实例校验，授予该测试账号对 mq_consume_record、business_alert 的表级 INSERT/UPDATE。
- 通过 OrderFixture、真实 createOrder 和已提交的 Outbox 生成待支付订单与 MessageExt。保留真实告警服务、消费 Mapper、任务 Mapper、事务管理器与派单推荐生命周期服务。ETA 缓存和派单缓存用已有 Mockito 替身；没有网络支付和 Broker。到期场景仅在独立事务外自动提交地改动该条合成任务的 timeout_time，使真实的时间判断通过。
- 顺序执行 Maven 批次 pay01-02、pay03-05、pay06-07、pay08；分别为 2/2、5/5、2/2、0/1 通过。各目录独立保存 Maven 日志、Surefire XML 和文本报告。pay06-07 日志中的异常为预定故障注入，断言验证其来源及提交结果。PAY08 的业务断言失败，原始结果保留。
- PAY04 在两方开始真实条件 UPDATE 前触发测试探针。支付已经持有支付幂等记录锁，消费已持消费记录及任务锁。此时两方都未取得订单写锁。控制线程先让一方完成事务，再放行另一方，所以两条 SQL 都绑定同一旧版且无 Java/数据库互相等待。该安排证明受控的旧读竞争，自然交错另由 PAY03 验证。
- 正式批次启用 payment.formal，仅运行 PAY01–03。140 个用例完成后用 Export-PaymentTimeoutEvidence.ps1 从独立 mysql.exe 会话导出并核验 140 组数据、身份、报价和业务键。PAY08、受控竞争、故障注入均在正式胜率分母之外。
- 完整 mvn test 无筛选运行。检查到消费跳过返回对象可能携带旧订单状态，把它与事务外数据库值一并记录。完整回归 72 项中唯一失败为 PAY08。关停前再次核验订单 371 的实际到期时刻、消费状态和关单日志；3307 已停止，MySQL80 仍在 3306 监听。
- 本阶段改动为 PaymentTimeoutRaceIntegrationTest.java、payment-timeout-ledger.sql、Export-PaymentTimeoutEvidence.ps1、TestMySQL.ps1 的新授权动作和五份文档。phase4/index.csv、source-index.csv 记录证据与源码指纹。生产代码与原锁实验未作改动。

## Phase 4.1 · 2026-12-08 实验，12-09 完成交付核验

1. 逐件按历史索引归档 D0 的 80 份文件；原 PAY08 红色断言、日志、独立 SQL、140 轮结果及历史回归在 phase4-fix/D0。生产修改前另存三个实际工作文件到 before，以便在未提交工作区计算阶段增量。
2. 核查发现后台 compensationScan 需要管理员，按校区、任务时间窗、next_retry_time 及 WAITING/FAILED 筛选，锁任务后产生含 SCAN 和请求号的新事件与消息键。retryTask 面向 FAILED/DEAD_LETTER。项目的定时入口扫描 Outbox 的 WAITING/FAILED 与下次可发时间。D0 的 PUBLISHED 事件和旧消费 SUCCESS 一起使到期任务无法靠原键或普通发布扫描继续。
3. D1 复用原事件行。提前时按任务→已绑定超时事件加锁，校验事件类型和聚合 ID，将 PUBLISHED 改回 WAITING，scheduled_time 设置为截止时间，next_retry_time 取已有退避时间与截止时间的较晚者。保留上次发送元数据、事件键及 MQ keys。取消/死信事件不复活，无法持久化安排会抛异常。扫描候选在获得事件锁后复查到期条件。正常与失败补偿均先锁任务再处理消费记录。旧版同任务 WAITING+SUCCESS 在到期重投时可继续。普通业务故障仍走回滚后的失败记录和告警。
4. 订单 UPDATE 零行后，消费结果报告跳过并省略无法确认的订单状态。生产消费结果仅由超时监听器读取，未发现对该分支 orderStatus 的依赖。候选共享当前读能得到新状态，但增加了持任务锁时对订单的读锁；事务外回查需要第二个时点与一次额外查询。选用返回空状态，无需改变隔离级别、全局缓存或锁顺序。
5. 先独立重跑 PAY08，再跑缓存、监听器、双扫描、应用重启和管理员补偿专项。D0-project 只用于隔离复现；诊断用例以观测历史错误行为为成功条件，D0 原始业务验收仍失败。D1 五种情况各 30 轮。独立 mysql.exe 对两组共 300 张订单交叉核验。原 140 轮支付竞争由已有脚本另行复核。
6. 无筛选 mvn test 于 12-08 正常结束。12-09 从完整日志与 Surefire 文件核验结果，并按原启动器停止实例。生产 Diff、原始结果、源码指纹与停机证据位于 logs/transaction-evidence/phase4-fix。没有新增数据库字段、Flyway 迁移、定时任务或全局事务重试。

## Phase 5 · 2026-12-09

1. 只读核验分支 test/order-consistency。3307 启动后核对原实例 UUID、数据库名、RR 与账号；实际元数据为 102 张表。使用已有授权。测试执行仅选择各自生成的事件，原历史证据保留。
2. OB01 单独运行 1/1。订单 1059 成功提交，1060 写后故障回滚。复用 ID05 的事务内探针，在真实建单幂等重放后另外查超时任务的 event_key、mq_keys、payload、scheduled_time 以及发布字段。测试与真实支付/超时夹具共用同一 Spring 上下文配置。
3. 首轮专项 15/15，包括重启。事件 2248 的 X,REC_NOT_GAP 等待从 performance_schema 实际观察；2250 更新返回 1，beforeCommit 见 PUBLISHED，随后 afterCompletion 为回滚，独立查询见 WAITING/version=0。发布器记录异常并继续扫描，发送边界日志和模拟接收队列保留。单次首败时数据库重试计数为 1；提交前失败使计数仍为 0。第二个模拟接收有新消息 ID 和原业务键。
4. OB05 通过管理员详情看到关联事件状态 3；对 WAITING 任务按精确时间窗执行 compensationScan，生成并绑定新的补发事件。相同管理员 requestId 重放复用补发结果；消费后用新请求再扫描为零。原死信行仍为 3。该路径恢复的是任务；单纯调用 publishOne 或定时扫描不会重发原死信。没有观察到发布耗尽本身创建业务告警。
5. 正式执行 300 轮，独立 mysql.exe 逐一核对 300 个 order/task/event，查询消费行、业务日志、支付与资金。逐事件发送日志与所有样本按业务键交叉计数。提交前异常均为指定注入。每次扫描的候选、发送、接收及事务耗时可从原始 Maven 日志定位。
6. 两项追加诊断随完整回归运行。真实提前消费者等待旧发布事务释放 Outbox 行锁，延后安排保留，最终只关闭一次。模拟非 SEND_OK 正常返回时仍标记 PUBLISHED，风险样本记录为 OB_DIAGNOSTIC。未改生产。无筛选 Maven 回归 102/102；测试实例已停止，3306 服务 Running。全部结果分别归档在 phase5/ob01、focused、formal、ledger、regression。正式批次之后新增的两个诊断和发送状态注入只用于最终回归，正式轮数维持 300。

新增 OutboxReliabilityIntegrationTest、OutboxSendRecorder、Export-OutboxEvidence.ps1。在 TimeoutRestartIntegrationTest 中增加失败后跨应用恢复一项，更新既有五份测试文档。发送证据、SQL 导出、源文件及 SHA-256 索引均保存在独立 phase5 目录。

## Phase 5.1 · 2026-12-09 至 12-10

1. 先将原发布器及测试复制到 phase5-fix/S0-project，原生产文件 SHA-256 为 16B2DA678A6FE5DDF42BE831E79435012F6BA22D53462D34C50F008E12BFC35C。复现事件 2956 对应的历史诊断；基线 61 项通过，其中 60 轮确认旧误判。旧诊断在副本中可继续执行。当前同名诊断先断言 FAILED，再断言确认重发后 PUBLISHED。
2. 在发布器加入返回值校验，保留现有锁、版本条件、退避与死信次数。扩展测试发送替身以注入非法回执，复用原管理员处置步骤。S1 批次 80 项、资源批次 5 项全部通过。两组初始结果取自各轮提交后的状态；再以独立 mysql.exe 对账 120 组最终事件、任务、订单和成功消费键。
3. 12-10 执行无筛选 mvn test。120 项中 119 项通过，1 项 AC04 失败。两个栈均在 CampusOrderMapper 条件 UPDATE，订单 1622 仍有唯一成功者和一套接单副作用。最新 InnoDB 图匹配其中一个受害者 8930；它持有 idempotent_record.idx_process_status 的 X 记录锁，等待 campus_order 主键。成功者 8929 持订单主键锁，markSuccess 更新幂等记录时等待状态索引。另一个受害者 8927 的独立锁图未取得。建议下一步隔离复现并检查 markSuccess 在相同统计信息下的访问路径、涉及的索引记录和加锁顺序，然后评估更精确的更新定位。未改抢单或幂等逻辑。
4. 一次独立 AC04 复查覆盖 10、50、100 并发，3/3 通过，保留首次失败。关闭 3307 后开发服务仍在 3306 监听。依赖树的离线 Maven 插件不可用，实际 JAR 版本由本次 Surefire 运行时类路径核实。

新增 OutboxSendStatusIntegrationTest、OutboxPoolOccupancyIntegrationTest；修改发布器、OutboxSendRecorder、OutboxReliabilityIntegrationTest 和五份原文档。phase5-fix 内的 production.diff 以 S0 工作文件为基准，保留之前未提交改动。

## Phase 5.2 · 诊断记录

保留 Phase 3 正式报告、Phase 5.1 首次失败、锁图、复查以及发送与资源专项原件。新增测试 AcceptCrossTableDeadlockTest 和 Test-AcceptDeadlock.ps1；测试专用索引提示仅限成功方线程，finally 清理。依据原始堆栈与锁图做归因，当前批次同时收集真实 SQL、连接、事务、受害异常码和锁数据。每批从已通过身份校验的 3307 获取起始日志偏移，只保存实验窗口新增字节与前后最新图。各批 innodb_print_all_deadlocks 从 0 临时改 1 后恢复为 0，3307 停止，3306 继续监听。

自然组开始时已提交的 2533 行均为 SUCCESS；SHOW INDEX 的 idx_process_status 估算基数为 1。未提交的占位可形成短暂的状态 0 聚集。实例启动后的 performance_schema 累计读数还包含诊断自己的 GROUP BY，不应外推为线上索引利用率。按状态查询的代表性 EXPLAIN 选择 idx_process_status；后台支持状态及超时处理中筛选。AI 专用 Mapper 也读写此表，公共幂等服务横跨多个模块；在当前源码范围未定位到以该状态索引定期清理记录的实现。现场原 UPDATE 的 EXPLAIN 为 index_merge，相交的两个索引包括 idx_process_status；事务内用当次业务键解释的等形 UPDATE 也观察到该计划。对照 EXPLAIN 保留于 DL_SNAPSHOT。

自然 AC04、初版观测失败、按实际索引修正的受控组及完整回归分别归档，未互相替换。完整回归两项 AC04 失败；到达本阶段决策点后停止。复现步骤见 EXECUTION_GUIDE，副作用边界和修复取舍见 INTERVIEW_NOTES。

## Phase 5.2 最终修复记录（2026-12-11）

基于工作树（HEAD e5eba74acc4f6c967cedcb9131dfdfe476f5c07d）保存 L0 可执行副本与修改前状态。校验 97 个历次证据文件的原 SHA-256。生产文件逐字节比较确认仅增加一处索引提示。

- 修改前完整 SHA-256 为 `9cc1abc883beeaefaece4ddf3e66f6df9c3fe54a7ea3830edb240f8220af64c6`。
- 修改后完整 SHA-256 为 `d2dd594283cf5bf27aaa250a52ff4a0773d7b54ab9e1d245c64c2421ed738aae`。

执行顺序为 L0 自然矩阵、L0 原版受控、L1 自然矩阵、L1 生产受控、一次完整 Maven 回归。诊断脚本每批核对 UUID、库名、端口和数据目录，记录错误日志起始字节，并在 finally 恢复设置及停止独立实例。L0 的 20 个失败轮保留原断言及 Surefire XML。独立 SQL 复核允许记录系统异常样本，并继续严格核对每个参与者和订单的归属。L1 的成功标准仍由 AC04 的全部原断言执行。原工作区中的修改与本次生产差异分开保存。[生产 Diff](../../logs/transaction-evidence/phase5-deadlock/final-fix/production.diff) · [实验前工作树](../../logs/transaction-evidence/phase5-deadlock/final-fix/workspace-before.txt) · [停机核验](../../logs/transaction-evidence/phase5-deadlock/final-fix/L1-regression/shutdown.txt)
