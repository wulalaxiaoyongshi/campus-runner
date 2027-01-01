# 校园跑跑交易一致性测试总报告

## Phase 6 最终结论

2026-12-11，最终完整 Maven 回归 **129/129 通过，失败、错误、跳过均为 0**。按测试类和用例名称逐项比对，修复前 123 项全部保留，新增 6 项。最终报告来自 Phase 5.2 首次完整回归。实验使用独立 MySQL 8.0.46、REPEATABLE-READ、Hikari 上限 4，按事务提交后的业务状态判定结果。下表的分母分别是请求、订单或发送事件；回归用例数单独统计。[最终 Maven 日志](../../logs/transaction-evidence/phase5-deadlock/final-fix/L1-regression/maven.log) · [原 123 项回归](../../logs/transaction-evidence/phase5-deadlock/regression/maven.log)

| 业务问题 | 原始观测与修复后对照 | 数据库或调用边界证据 |
|---|---|---|
| 环境与事务 | SMOKE01–06 通过。独立 3307 测试库有 101 张 InnoDB 表；`uk_idempotent_key(idempotent_key)` 约束业务键。回调失败后占位消失，原键可再提交 | [实例与 DDL](../../logs/transaction-evidence/pre-phase3/mysql-check.txt) · [6 项冒烟](../../logs/transaction-evidence/pre-phase3/maven-final.log) |
| 同键重复下单 | 原 ID02 为 162 请求、127 成功、35 次 1213。另做 A0/A1 对照，每组 34 轮、1,762 请求。只读重放分支改用 `FOR SHARE` 后，死锁由 433 降为 0，原响应返回由 1,329 增至 1,762。均无重试 | 两组共 68 张订单，每轮报价、快照、建单日志、任务和两类 Outbox 各只生效一次。[逐轮数据](../../logs/transaction-evidence/pre-phase3/phase2-fix/rounds.csv) · [独立 SQL](../../logs/transaction-evidence/pre-phase3/phase2-fix/verified-orders.csv) |
| 不同跑腿员抢同一单 | Phase 3 的 80 轮、6,100 个请求中，80 人接单、6,020 人正常被拒。受控实验让两事务同读版本 1，条件更新分别影响 1、0 行；隔离对照中只做 Java 判断允许后写者覆盖归属 | [订单与资金复核](../../logs/transaction-evidence/phase3/ledger/orders.csv) · [逐轮分类](../../logs/transaction-evidence/phase3/ledger/rounds.csv) · [条件更新对照](../../logs/transaction-evidence/phase3/control/maven.log) |
| 支付与到期关单 | Phase 4 的 140 轮中支付胜 111、关闭胜 29；Phase 4.1 同规模回归分别为 116、24。两次均得到合法终态，胜负比例随本地调度变化 | 支付胜需匹配成功流水与冻结资金；关闭胜需一条关单日志、零笔成功支付。[原矩阵](../../logs/transaction-evidence/phase4/ledger/summary.csv) · [修复后矩阵](../../logs/transaction-evidence/phase4-fix/payment-ledger/summary.csv) |
| 提前消息与恢复 | PAY08 原任务 WAITING，消费键已 SUCCESS，到期重放仍被跳过。D0/D1 各 150 轮，其中各有 120 单应关，核验时已关由 0 增至 120，已支付误关和重复日志均为 0。D1 无原消息重投的 30 轮通过持久化 Outbox 扫描恢复。支付赢得竞争时，关单更新 0 行的返回值改为跳过且 orderStatus 为空 | [PAY08 独立查询](../../logs/transaction-evidence/phase4/pay08-independent.tsv) · [五组对照](../../logs/transaction-evidence/phase4-fix/ledger/summary.csv) · [重启、旧视图及监听器专项](../../logs/transaction-evidence/phase4-fix/focused/maven.log) |
| Outbox 故障窗口 | 300 轮、580 次发送尝试、380 次模拟接收，含 100 次额外接收。终态 280 个事件已发布、20 个进入数据库死信；233 单关闭、47 单已支付、20 单等待人工恢复。重复关单副作用为 0 | 发送替身的接收记录独立于 MySQL 事务，能观察到接收后发布事务回滚、下次重复交付。[分组统计](../../logs/transaction-evidence/phase5/ledger/summary.json) · [提交边界](../../logs/transaction-evidence/phase5/ledger/commit-boundary.txt) |
| 发送状态与连接池 | S0/S1 各 60 个非 SEND_OK 回执，覆盖三种状态。错记 PUBLISHED 由 60 降至 0；S1 有 60 次同键恢复、60 次额外模拟接收，重复关单为 0。资源诊断中，2 秒慢发送时 4 个连接均活跃、1 个线程等待，独立订单查询耗时 2,059.154 ms，每档仅测一次查询 | [逐事件回执](../../logs/transaction-evidence/phase5-fix/rounds.json) · [数据库终态](../../logs/transaction-evidence/phase5-fix/database.tsv) · [连接池采样](../../logs/transaction-evidence/phase5-fix/pool/maven.log) |
| 不同键抢单的跨表死锁 | L0/L1 各 80 轮、6,100 请求。仅让快照 UPDATE 经唯一键定位，1213 从 35 降至 0；两组均 80 人成功，正常拒绝从 5,985 增至 6,020，无自动重试。L1 三档 P95 均高于 L0 | 两组 160 张订单与 12,200 个参与者逐轮复核，重复接单、重复关联写入及资金错配均为 0。[逐轮账本](../../logs/transaction-evidence/phase5-deadlock/final-fix/verified-rounds.csv) · [真实生产 SQL 与锁边](../../logs/transaction-evidence/phase5-deadlock/final-fix/L1-controlled/maven.log) |

### 历史失败与最终状态

| 当时的批次 | 保留的失败 | 后续证据 |
|---|---|---|
| Phase 2 联合测试 15/18 | ID02 的 10、50、100 并发均有受害事务；订单仍各创建一次 | [首次验收失败](../../logs/transaction-evidence/pre-phase3/phase2/final/maven.log) · [Phase 2.1 回归 43/43](../../logs/transaction-evidence/pre-phase3/phase2-fix/regression/maven.log) |
| Phase 3 两次完整回归各 61/62 | 旧 FIX01、FIX02 先后出现同步屏障超时，归为测试协调错误 | [首次](../../logs/transaction-evidence/phase3/regression/maven.log) · [原样复跑](../../logs/transaction-evidence/phase3/regression-repeat/maven.log) · [最终 62/62](../../logs/transaction-evidence/phase3/regression-final/maven.log) |
| Phase 4 完整回归 71/72 | 订单 371 的提前消费占用了成功键 | [原始回归](../../logs/transaction-evidence/phase4/regression/maven.log) · [Phase 4.1 回归 85/85](../../logs/transaction-evidence/phase4-fix/regression/maven.log) |
| Phase 5 完整回归 102/102 | 事件 2956 的诊断记录了 FLUSH_DISK_TIMEOUT 被记为 PUBLISHED；该现象在当时用例中是预期观测 | [Phase 5 回归](../../logs/transaction-evidence/phase5/regression/maven.log) · [S0/S1 结果](../../logs/transaction-evidence/phase5-fix/rounds.json) |
| Phase 5.1 完整回归 119/120 | OS 通过；AC04 订单 1622 出现两次 1213，其中一次与当时的死锁图精确匹配。原样复跑通过 | [失败报告](../../logs/transaction-evidence/phase5-fix/regression/maven.log) · [匹配的图](../../logs/transaction-evidence/phase5-fix/ac04-recheck/before.txt) · [复跑报告](../../logs/transaction-evidence/phase5-fix/ac04-recheck/maven.log) |
| Phase 5.2 修复前 121/123 | 订单 1729 两个受害事务均有本窗口日志。修复前完整回归另有两项 AC04 失败；正式 L0 矩阵有 20/80 轮未满足原断言 | [1729 日志](../../logs/transaction-evidence/phase5-deadlock/natural/mysql-window.log) · [修复前回归](../../logs/transaction-evidence/phase5-deadlock/regression/maven.log) · [L0 报告](../../logs/transaction-evidence/phase5-deadlock/final-fix/L0-matrix/maven.log) · [最终 129/129](../../logs/transaction-evidence/phase5-deadlock/final-fix/L1-regression/maven.log) |

### 验证边界

- **消息传输。** 发布器、消费者业务、MySQL 事务和部分监听器入口经过实测；MQ 网络由发送替身模拟。真实 RocketMQ 的刷盘、复制、延迟到达、ACK、重投与 Broker 死信队列均待验证。SEND_OK 是应用接受回执的条件。监听器对部分 Service 失败结果会记录日志并正常返回，真实投递结果仍有风险。数据库 DEAD_LETTER 需按项目的人工恢复流程处理。上述数据支持“允许重复交付、已测消费副作用一次”，不足以证明端到端 Exactly Once。
- **时间与恢复。** 应用上下文及连接池重启后，持久化安排可恢复。超过失败上限的任务、缺少后续触发的历史任务、长期基础设施故障仍有人工处置依赖。既有 3 秒容差内实测出现约提前 2 秒关单，严格截止时间仍是业务限制。
- **流量与外部系统。** 已测入口为本地 Service，支付为模拟支付；真实 HTTP、第三方支付回调及对账、生产 Redis 副作用重放、生产吞吐和恢复 SLA 均未验证。自动死锁重试未实施，DL04–DL08 中依赖它的部分保留为待验证。

## Phase 1 历史验收报告

2026-12-04，在 test/order-consistency 的实际工作区运行。HEAD 为 e5eba74acc4f6c967cedcb9131dfdfe476f5c07d，包含未提交修改。JDK 21.0.10、Maven 3.9.15、Spring Boot 3.5.14、MyBatis-Plus 3.5.12、Connector/J 8.4.0、MySQL Server 8.0.46、JUnit/Surefire 3.5.5（3.5.5 为 Surefire 版本）。测试 Hikari 池上限 4。

## 结构核验

原件 campus_runner_schema.sql 为 287767 字节，SHA-256 为 `8AFEE48CAEB727C3E96EBE25E75E497B39D3D957BAC52B3574CE23F9DDAE9473`。Navicat 导出头给出的源、目标版本均为 80046，并含来源主机、库名等环境元数据。未发现真实业务记录、明文口令、USE、CREATE DATABASE、DEFINER、存储过程或触发器。账号或密钥相关字段的定义不同于凭据数据。表注释与来源信息应按本地结构资料保存。

识别出 101 个建表定义、101 个 DROP TABLE，以及 SET NAMES 和两条 FOREIGN_KEY_CHECKS 设置。直接在错误连接执行原件会破坏已有同名表。初始化器以文件指纹限定审核对象，构造仅供测试使用的内存 DDL 副本，保留列、索引、引擎及约束。101 张表实际导入成功。存在 AI 投诉分析反馈指向分析表的显式外键。核心交易表的数据库约束以实际索引为准；表存在并不能代替后续的业务一致性验证。

快照已有 V20260726_1603 加入的 ai_ops_export_job.idx_ai_ops_export_due 等结构、V20260726_1601 涉及的 related_query_id，以及 flyway_schema_history 表定义。快照没有迁移执行历史行，不能反推出每一版历史脚本都成功执行。此次从目标结构启动，Flyway 与自动 SQL init 关闭，仅在专属库补一条合成环境所需的 WAIT_PAY_AUTO_CLOSE 策略（15 分钟、动作 1、启用）。独立查询显示 sys_user、campus_order、payment_record、order_fund_record、flyway_schema_history 均为 0 行。

## 运行中的实例

| 查询项 | 实际值 |
|---|---|
| VERSION() / DATABASE() / @@port | 8.0.46 / campus_runner_test / 3307 |
| @@datadir | C:\Users\cjy\AppData\Local\CampusRunner\OrderConsistencyMySQL\data\ |
| @@server_uuid / @@bind_address | ddb41dbb-efe1-11f1-881b-fc5cee1c22ad / 127.0.0.1 |
| JDBC 与客户端会话隔离级别 | REPEATABLE-READ |
| CURRENT_USER() | campus_tx_test@127.0.0.1 |
| 实际授权 | 对字面库名 campus_runner_test 的 SELECT，对其中 idempotent_record 的 INSERT、UPDATE；没有业务库授权或全局管理权限 |
| 启停交叉检查 | 测试实例重启后 PID 13668，原服务仍为 3306/PID 7684。阶段结束已正常停止测试实例 |

### 核心表与唯一约束

以下 11 张表的服务端引擎均为 InnoDB。除共同的 PRIMARY(id) 外，实测唯一键如下；列顺序按 seq_in_index 排列。

| 表 | 唯一索引及字段 |
|---|---|
| idempotent_record | uk_idempotent_key(idempotent_key) |
| campus_order | uk_order_no(order_no)，uk_user_request(user_id, request_id, deleted) |
| payment_record | uk_pay_no(pay_no)，uk_out_trade_no(out_trade_no)，uk_order_request(order_id, request_id)，uk_success_key(success_key) |
| order_fund_record | uk_order_id(order_id)，uk_order_no(order_no) |
| runner_profile | uk_runner_no_deleted(runner_no, deleted)，uk_user_id_deleted(user_id, deleted) |
| price_quote | uk_price_quote_no_deleted(quote_no, deleted)，uk_price_quote_user_request_deleted(user_id, request_id, deleted) |
| order_timeout_rule | uk_rule_code_deleted(rule_code, deleted) |
| order_timeout_task | uk_task_no_deleted(task_no, deleted)，uk_order_rule_deleted(order_id, rule_code, deleted) |
| outbox_event | uk_event_no_deleted(event_no, deleted)，uk_event_key_deleted(event_key, deleted) |
| mq_consume_record | uk_consume_key_deleted(consume_key, deleted) |
| order_status_log | 仅主键；日志是否重复需要断言业务行为 |

SHOW INDEX FROM idempotent_record 的业务索引行是 `Non_unique=0, Key_name=uk_idempotent_key, Seq_in_index=1, Column_name=idempotent_key, Index_type=BTREE`。完整 SHOW CREATE TABLE 和其他索引都在 mysql-check.txt。原学习资料中提及的复合键与本次实物不同。

## Maven 和查库结果

命令为 `mvn "-Dtest=TransactionEnvironmentSmokeTest" test`。初次 6 项通过，收紧账号权限后重跑又通过。最终 Surefire 为 6 tests、0 failures、0 errors、0 skipped，类耗时 1.942 秒；Maven 总耗时 4.659 秒。上述时间只描述这一轮测试运行。

| 场景 | 最终轮观察 |
|---|---|
| SMOKE01 | Hikari JDBC 连接报告了上表的库名、版本、UUID、端口、数据目录和隔离级别 |
| SMOKE02 | 查询元数据返回单列唯一 BTREE；引擎断言通过 |
| SMOKE03 | 键 smoke:03:497b86ae-841e-47da-81da-e120a6933307 在事务外查得状态 1，摘要正确，响应 JSON 还原为首次 Receipt |
| SMOKE04 | 键 smoke:04:cd4c9ff6-532b-428d-b8fe-012fec04ecf9 两个事务都返回 reference=execution-1，回调计数恰好 1，数据库一行 |
| SMOKE05 | 键 smoke:05:1e878815-bb90-4662-80de-13d3d9151b41 在回调内被读为处理中，主动抛错后事务外计数为 0 |
| SMOKE06 | 键 smoke:06:b0778a0f-880c-4dd4-9492-3fba838261ac 回滚后计数为 0；原键重试提交状态 1，响应 reference 带 retry 前缀 |

最终独立客户端复查两轮合计六条成功记录，均来自 03、04、06，05 的测试键未残留。第一次运行后的三个结果还经过实例重启前后逐字节比较。这些记录是测试产生的合成数据。

## 原始证据与边界

- [最终 Surefire 文本](../../target/surefire-reports/com.campus.runner.testing.TransactionEnvironmentSmokeTest.txt) 和 [JUnit XML](../../target/surefire-reports/TEST-com.campus.runner.testing.TransactionEnvironmentSmokeTest.xml)。
- [初次 Maven 日志](../../logs/transaction-evidence/pre-phase3/maven-01.log) 和 [最终 Maven 日志](../../logs/transaction-evidence/pre-phase3/maven-final.log)。
- [原始身份、DDL、索引和授权](../../logs/transaction-evidence/pre-phase3/mysql-check.txt)，[重启前查询](../../logs/transaction-evidence/pre-phase3/query-before.txt)、[重启后查询](../../logs/transaction-evidence/pre-phase3/query-after.txt)、[最终持久化记录](../../logs/transaction-evidence/pre-phase3/query-final.txt)。
- 首次启动的 1045 管理连接错误及恢复过程见 [开发日志](DEVELOPMENT_LOG.md)。本轮 Maven 没有失败用例。两份运行日志和数据库日志已检查未匹配专属实例密码；运行证据位于 Git 忽略的本机目录。
- 验收覆盖真实引擎、数据库身份、幂等占位、顺序回放、异常回滚及原键重试。HTTP、Sa-Token、真实订单、副作用回滚、两个事务同时插入同键、支付和超时竞争、MQ、性能与历史迁移重放均未验证。IDEA 手册已提供，实际运行证据来自 Maven 终端。

## 第二阶段 · 2026-12-07 真实业务联合回归

独立 MySQL 8.0.46，REPEATABLE-READ，Hikari 最大连接数 4，执行 Spring 事务代理后的 AppOrderService。联合运行 18 项，15 通过、3 失败、0 错误、0 跳过。第一阶段 6 项通过；第二阶段 12 个用例中 9 通过、3 失败。Maven 返回 BUILD FAILURE。下表只统计最终轮。

| 场景 | 实际结果 |
|---|---|
| ID01 顺序重放 | 通过。订单 82 只建一次。相同订单号和 ID，完整响应匹配成功快照。报价 version=1，一条创建日志、一个任务、各一条 ETA 和超时事件 |
| ID02 并发重放 | 2 请求返回 2、死锁 0；10 请求返回 8、死锁 2；50 请求返回 39、死锁 11；100 请求返回 78、死锁 22。后三组失败。四轮预期业务异常、锁等待超时、连接池超时和其他异常均为 0。订单 83–86 每轮仅一单且副作用检查通过 |
| ID03 同键异参 | 通过。保持用户、请求号及其他参数相同，更换另一份合法报价后收到明确参数摘要冲突。原幂等行与订单整行一致，新报价仍有效、版本 0 |
| ID04 用户作用域 | 通过。用户 31、32 共享请求号，分别提交订单 88、89，各有自己的成功快照与副作用 |
| ID05 事务内故障 | 通过。事务内读到订单 90、任务 89、两条 Outbox、日志、已用报价和处理中占位。事务结束后订单、日志、任务、两类事件和占位分别为 0；报价恢复有效、版本 0 |
| ID06 原键重试 | 通过。订单 91、任务 90 的首次写入回滚；同一键、用户、报价和参数重试后只提交订单 92、任务 91 和一份成功响应 |
| ID07 丢弃响应 | 通过。忽略第一次已提交的返回值后，第二次响应与预先读出的 JSON 快照相同，订单 93 只有一份副作用。此实验模拟客户端行为 |
| ID08 换键模拟支付 | 通过。订单 94 两条支付幂等记录，一笔成功流水（payment ID 2）、一条冻结资金、一条支付日志。订单 version=1，第二次支付前后订单、流水、资金整行一致 |
| ID09 首事务回滚、等待者接续 | 通过。首连接 76 的事务 5562 持有键，连接 77 在 uk_idempotent_key 等待 S 锁。控制线程观察到等待后释放首事务。订单 95、任务 94 的写入回滚，等待者提交订单 96、任务 95 |

独立 mysql 客户端复核最终轮 12 张已提交订单，每张有一条建单日志、一个超时任务、各一条 ETA 和超时事件，报价核销版本均为 1。ID02 是每个规模一轮正确性检查，未测线上吞吐。

**缺陷及修复候选。** 最近死锁图显示事务 5526 与 5527 均持有 uk_idempotent_key 的 S 锁，均在锁定读时请求 X 锁，InnoDB 回滚一个事务。真实路径是 INSERT IGNORE 重复键分支随后 SELECT … FOR UPDATE。可优先验证外层事务边界之外、仅针对 1213 的有限次数完整事务重试；每次用原 requestId、新事务与退避。另一候选是让抢占和当前读采用一致的排他锁策略，需要重新验证冲突时的影响行数及首次执行判断。两种方案均未实施或验证。直接删除锁定读可能在 RR 下读取到旧快照。

[最终 Maven 与逐请求分类](../../logs/transaction-evidence/pre-phase3/phase2/final/maven.log) · [第二阶段 Surefire](../../logs/transaction-evidence/pre-phase3/phase2/final/com.campus.runner.testing.OrderIdempotencyIntegrationTest.txt) · [引擎死锁图](../../logs/transaction-evidence/pre-phase3/phase2/final/deadlock.txt) · [独立 SQL 账单](../../logs/transaction-evidence/pre-phase3/phase2/final/orders.tsv) · [数据库身份与权限](../../logs/transaction-evidence/pre-phase3/phase2/final/mysql.txt)。尚未验证 HTTP 网络断连、Redis 登录持久化、真实支付渠道、消息投递、抢单和性能。

## Phase 2.1 · 2026-12-07 共享锁定读对照

**结果。** 同机、同一独立 MySQL 8.0.46、RR、同一 Hikari 上限 4、相同下单业务和断言。原历史结果 35/162 死锁留在 baseline 中。本次 A0、A1 各 34 轮，每组 1762 个请求；每个规模先跑一轮，再对 10/50/100 各增加十轮。顺序执行，两组均无重试。首轮 2/10/50/100，A0 分别有 0/2/13/22 个死锁，A1 均为 0。

| 请求并发 | 每组轮数 | 每组请求数 | A0 成功 / 1213 | A1 成功 / 1213 |
|---:|---:|---:|---:|---:|
| 2 | 1 | 2 | 2 / 0 | 2 / 0 |
| 10 | 11 | 110 | 70 / 40 | 110 / 0 |
| 50 | 11 | 550 | 423 / 127 | 550 / 0 |
| 100 | 11 | 1100 | 834 / 266 | 1100 / 0 |
| 合计 | 34 | 1762 | 1329 / 433 | 1762 / 0 |

A0 最终失败率 24.57%，A1 为 0%。本次每一例最终失败均为首次请求处理时的 MySQL 1213，两组重试均为 0。业务冲突、锁等待超时、池超时和其他系统异常均为 0。独立 SQL 复核 68 个请求键对应 68 张订单，68 次报价核销、68 条建单日志、68 个超时任务、68 条 ETA 和 68 条超时事件。各轮均仅一份成功快照。两组均未测得重复执行副作用。逐轮耗时和分类见 rounds.csv，P95 是该轮全部请求延迟的最近秩分位数。该测量包含 JVM 调度和池等待，未控制主机负载和预热，不据此推断吞吐或性能提升。

| 精确回归 | 结果 |
|---|---|
| FIX01 旧 X 锁升级 | 已提交记录、两次真实重复插入命中，屏障后 1 个读取成功、1 个真实 1213。死锁图中事务 9709/9710 均持有 S 并申请 X，SQL 键与测试日志匹配 |
| FIX02 新 S 锁定读 | 两个重复请求各取得相同的已提交响应；持锁期间都抵达第二个屏障，0 死锁 |
| FIX03 RR 旧视图 | 首次查空后另一事务提交。原事务普通读仍为 0 行，FOR SHARE 和 FOR UPDATE 均返回同一已提交响应 |
| FIX04 / 原 ID09 | 首连接 30 的事务 9943 被连接 31 的 S 锁请求等待。首事务回滚后第二请求成功建单，首事务的关联行无残留 |
| FIX05 / 原 ID03 | 同键更换合法报价被摘要校验拒绝，原订单和幂等记录不变，第二份报价仍有效 |
| FIX06 / A2 | 未实施事务重试，独立设计见 DEVELOPMENT_LOG |

完整 mvn test 为 43 项、0 失败、0 错误、0 跳过，包含 22 项既有单测、原 18 项与新增 3 项锁语义测试。真实接口网络、生产流量、其他业务回调的全覆盖和其他锁顺序未验证。

[逐轮统计](../../logs/transaction-evidence/pre-phase3/phase2-fix/rounds.csv) · [独立数据库复核](../../logs/transaction-evidence/pre-phase3/phase2-fix/verified-orders.csv) · [A0 原始日志](../../logs/transaction-evidence/pre-phase3/phase2-fix/A0/maven.log) · [A1 原始日志](../../logs/transaction-evidence/pre-phase3/phase2-fix/A1/maven.log) · [完整回归](../../logs/transaction-evidence/pre-phase3/phase2-fix/regression/maven.log) · [FIX01 死锁图](../../logs/transaction-evidence/pre-phase3/phase2-fix/regression/fix01-deadlock.txt) · [生产代码 Diff](../../logs/transaction-evidence/pre-phase3/phase2-fix/A1/production.diff)。

**简历表述。** 在真实 MySQL 上定位并修复订单重复请求的唯一索引锁升级死锁。在连接池上限 4、最高 100 个并发请求的 34 轮本地对照中，每组 1762 次调用，改用共享锁定读后，1213 导致的最终失败从 433 次降至 0 次，逐轮复核订单与 Outbox 单次落库。

## 第三阶段 · 并发抢单与关联业务数据

实验日志日期 2026-12-07。MySQL 8.0.46、REPEATABLE-READ、Hikari 4，真实 Spring 事务、MyBatis-Plus 和本地 Sa-Token 身份。本阶段仅改测试、测试脚本和文档。工作区基于 e5eba74acc4f6c967cedcb9131dfdfe476f5c07d，具体运行快照见源码索引。

| 专项 | 观测 |
|---|---|
| AC01 | 单 180 的订单和资金均绑定用户 120，版本分别为 2 和 1。一份成功快照、一次接单日志、一次接单 ETA |
| AC02 | 两个独立跑腿员竞争单 181，1 成功、1 正常拒绝 |
| AC03 | 连接 25/26 同读单 182 的版本 1，两个绑定 UPDATE 均含 version=1；用户 126 影响 1 行，125 影响 0 行 |
| AC04 首轮 | 10/50/100 人分别 1 人成功、9/49/99 人正常拒绝，系统异常 0 |
| AC05 | 同键 2/10/50/100 人分别成功返回 2/10/50/100 次，每单一个成功快照和一套业务副作用 |
| AC06 | 不同键各有成功快照，第二次返回“订单已由当前跑腿员接单”。订单、资金、统计、日志和 ETA 各仅变化一次 |
| AC07 | 写事务连接 41 操作单 194，故障前订单/资金版本 2/1，统计 +1，接单日志、ETA、推荐、占位可见。独立连接 40 在回滚后观测版本 1/0，完整订单、资金、档案与推荐行恢复，接单日志、ETA、占位为 0；原键重试成功 |
| AC08 | 连接 30/31 已分别更新单 192/193 且同时持锁，随后两个事务都成功，跨订单错配 0 |

| 正式并发数 | 轮数 | 请求 | 成功 | 正常拒绝 | 系统异常 | 平均 / P95 毫秒 | 轮次墙钟合计（毫秒） |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 10 | 10 | 100 | 10 | 90 | 0 | 42.325 / 157.521 | 493.035 |
| 50 | 20 | 1000 | 20 | 980 | 0 | 62.908 / 96.443 | 1704.454 |
| 100 | 50 | 5000 | 50 | 4950 | 0 | 66.137 / 107.003 | 4927.311 |
| 合计 | 80 | 6100 | 80 | 6020 | 0 | 65.22 / 105.85 | 7124.800 |

按全部正式样本计算，胜者平均/P95 为 37.80/61.25 ms，正常拒绝为 65.58/105.95 ms。每个请求从池外起跑后的 Service 调用准备计至返回或抛错，含身份绑定、连接池排队及数据库提交或回滚。P95 用最近秩；夹具、独立复核、输出日志、HTTP 和网络传输不计入单请求延迟。正式 Surefire 用时 20.73 s，Maven 总耗时 24.347 s，均使用 formal 日志，三种耗时口径不同。

独立 mysql.exe 按正式轮订单号查询 80 张订单和 6100 个参与者。订单与冻结资金归属不一致 0，重复接单副作用 0；每单接单日志、接单 ETA、成功快照均为 1。推荐中 80 个胜者变为已接单、6020 个败者变为已过期。累计接单数只有胜者各增加 1。所有请求样本保留，1213、1205、连接池超时与其他系统异常均为 0。

| 隔离机制对照 | 两人读同一版本，先后 UPDATE | 先改备注并增加版本，再尝试接单 |
|---|---|---|
| C0 只在 Java 检查 | [1,1]，第二人覆盖第一人，最终只有一个归属 | 1 行，版本变 2 |
| C1 SQL 检查资格与空归属 | [1,0]，第一人保有订单 | 1 行，版本变 2，备注保留 |
| C2 状态条件加版本 | [1,0]，第一人保有订单 | 0 行，版本为 1，备注保留，订单仍可接 |

完整回归共执行三次。首次 62 项中 1 错误（旧 FIX01 屏障超时），原样复跑 1 错误（旧 FIX02 同一屏障）。独立诊断及一次未采用的夹具试验也有原始失败记录。最终完整回归 **62 项、0 失败、0 错误、0 跳过**，含前序 43 项、13 项接单用例实例和 6 项机制对照。最终 FIX01 仍取得真实 1213 及匹配的 uk_idempotent_key 死锁图。专项阶段未发现需修改接单生产代码的缺陷。真实 Redis 驱逐、MQ 投递、生产吞吐以及其他交易路径的锁顺序均未验证。

[本地持久证据](../../logs/transaction-evidence/phase3/index.csv) · [逐轮统计](../../logs/transaction-evidence/phase3/ledger/rounds.csv) · [全部样本](../../logs/transaction-evidence/phase3/ledger/samples.csv) · [数据库订单复核](../../logs/transaction-evidence/phase3/ledger/orders.csv) · [数据库跑腿员复核](../../logs/transaction-evidence/phase3/ledger/profiles.csv) · [完整回归](../../logs/transaction-evidence/phase3/regression-final/maven.log) · [早期诊断](../../logs/transaction-evidence/phase3/diagnostic/maven.log) · [停机检查](../../logs/transaction-evidence/phase3/shutdown.txt)。

## Phase 4 · 支付与超时关单，2026-12-08

**验收有一项未通过。** 全部八个场景已执行，PAY01–07 通过，PAY08 因提前消费占用业务消息键而失败。阶段专项按参数展开为 10 项；完整 mvn test 是 72 项、71 通过、1 失败、0 错误、0 跳过。前序 62 项本轮通过。实验在同一独立 MySQL 8.0.46、RR、Hikari 4 环境运行，无事务重试。

| 场景 | 实测结果 |
|---|---|
| PAY01 | 单 362 支付提交后安全跳过关单。订单/支付/资金为 1/1/1，版本 1，成功流水和冻结资金各 1，关单日志 0，任务 SKIPPED(6)，消费 SUCCESS(1) |
| PAY02 | 单 363 关单后为 10/3/4，版本 1；支付拒绝、支付流水/资金/支付幂等均为 0，系统关单日志 1，任务 SUCCESS(2)，消费成功 |
| PAY03 | 自然起跑可以产生两种合法终态，100 轮分布见下表。按订单、任务、流水和日志独立判定 |
| PAY04 | 单 365 的连接 22/23、事务 20316/20315 均读版本 0；支付/关单分别更新 1/0 行。单 366 的连接 22/23、事务 20325/20324 同读版本 0；分别更新 0/1 行 |
| PAY05 | 关闭和已支付两种订单，原消息及更换 Broker ID 的相同键重放后各仅一条消费记录；换业务键指向同任务后各有两条成功消费记录。任务版本维持首次处理后的值，关单日志各为 1/0 |
| PAY06 | 单 369 支付事务内可见 1 笔匹配金额流水、1 条冻结资金、1 条支付日志及 1 条 PROCESSING 占位。抛错后独立连接读到原订单整行及关联状态，四项都为 0；原 requestId 重试成功 |
| PAY07 | 单 370 事务内已关闭且日志已写，注入异常后正常事务回滚；补偿提交 FAILED 任务(3)、失败消费(2)、retry_count=1 和一条真实告警。同一 MessageExt 再执行后关单日志仅一条，任务/消费为 SUCCESS，重试计数和告警保留 |
| PAY08 | 单 371、任务 370。提前与到期两次都返回 success=true、skipped=true、orderClosed=false。独立 SQL 于 15:15:37.302 读到 timeout_time=15:12:47.216、due=1、任务 WAITING、订单版本 0、消费 SUCCESS、零条关单日志。到期应关闭订单的断言保留并失败 |

| 正式模式 | 轮数 | 支付胜 | 关单胜 | 支付业务拒绝 | 安全跳过消费 |
|---|---:|---:|---:|---:|---:|
| 支付先提交 | 20 | 20 | 0 | 0 | 20 |
| 关单先提交 | 20 | 0 | 20 | 20 | 0 |
| 两线程自然竞争 | 100 | 91 | 9 | 9 | 91 |
| 合计 | 140 | 111 | 29 | 29 | 111 |

正式实验共 140 个独立用户、报价、任务、订单及消息键。MySQL 死锁、锁等待超时、连接池超时、其他系统异常、非法终态、订单与支付/资金不一致、重复支付/关单副作用各为 0。支付胜出的 111 单各有 1 笔匹配订单金额的成功支付和同额冻结，另 29 单支付/资金均为 0；两组各保留一条建单 ETA 和一条超时 Outbox。原始数据在 ledger/requests.csv、orders.csv、keys.csv、summary.csv。正式 Surefire 用时 14.02 秒。自然胜率只反映本次本地调度。

**提前到达的根因与修复建议。** 消费事务锁定任务后发现 timeout_time 晚于当前时间加 3 秒，却调用 markSuccess(consumeKey) 并提交。其后同键消息在读取任务前命中 SUCCESS 分支。可评估持久化“延后至指定时间”并保证到期有可靠唤醒，或由补偿投递新的尝试键、依赖任务状态保证单次关单。需一起验证唤醒失败、并发重投、重复提前到达及最终关闭。当前监听器对 Service 返回失败只记录日志，单改返回值不足以保障再投递。后台补发源码可以构造含后缀的 mqKeys，本实验只证明同键重投受阻，补偿扫描最终能否恢复需另行验证。无生产修复。

**返回值观察。** 完整回归订单 544 在关单 UPDATE 返回 0 行后，返回 VO.orderStatus=0、taskStatus=6，而事务外订单状态=1，流水、资金均正确。该分支用普通 selectById 回查，在 RR 下可能继续使用旧视图或同事务读缓存；本次未拆分两者的贡献。调用方若需要最新展示状态，可在事务完成后再查。该现象与 PAY08 的未关单缺陷分开统计。

[正式 Maven 日志](../../logs/transaction-evidence/phase4/formal/maven.log) · [逐单数据库证据](../../logs/transaction-evidence/phase4/ledger/orders.csv) · [绑定 SQL](../../logs/transaction-evidence/phase4/pay03-05/maven.log) · [故障注入](../../logs/transaction-evidence/phase4/pay06-07/maven.log) · [提前消费失败](../../logs/transaction-evidence/phase4/pay08/maven.log) · [到期后的独立查询](../../logs/transaction-evidence/phase4/pay08-independent.tsv) · [完整回归](../../logs/transaction-evidence/phase4/regression/maven.log) · [停机检查](../../logs/transaction-evidence/phase4/shutdown.txt)。

## Phase 4.1 提前消费、恢复及返回语义

2026-12-08，独立 MySQL 8.0.46、REPEATABLE-READ、Hikari 上限 4。D0 原 PAY08 在单 371 上留下 WAITING 任务和 SUCCESS 消费记录，到期同键重投未关单。D1 原 PAY08 在单 551 上通过，订单为 10/3/4、版本 1、系统关单日志 1。完整回归 85 项通过，0 失败、0 错误、0 跳过。

| PF | 数据库或调用边界观察 |
|---|---|
| 01 | 隔离副本重现 D0，原失败断言及独立 SQL 均留存 |
| 02–04 | 同键重投和连续三次提前投递均能到期关单；提前期间支付则到期安全跳过。提前分支无消费占位，无任务失败计数 |
| 05 | 无外部原消息重投。真实扫描到期发现同一 Outbox，发送替身首发失败，退避期间未发，恢复后扫描再发。真实监听器完成关单，扫描不再投递 |
| 06 | 恢复产生的消息与原消息并发处理，两个调用都正常返回，一个关闭、一个跳过。另测两个发布扫描线程只发送一次 |
| 07 | 第一个应用及 Hikari 已关闭，新应用的发送队列为空；新上下文根据数据库扫描并交付，只有一条关单日志 |
| 08 | 普通 MyBatis 首次查询、清缓存查询、新 SqlSession 查询实际共发出 3 次 SQL，重复查询命中一级缓存。三次均为 0；同事务普通 JDBC 为 0，共享锁定读和独立连接均为 1；该 Mapper 无二级缓存 |
| 09 | 支付赢得同版本竞争，关单 UPDATE 影响 0 行，返回 skipped=true、orderStatus=null、taskStatus=6，实际订单状态=1、资金冻结 |
| 10 | 持久化延后、成功关单、安全跳过均正常返回。普通业务失败提交失败补偿并正常返回。无法重排死信事件时异常穿过监听器，占位、任务失败计数、关单日志均为 0 |

| 五组各 30 轮 | D0 实际关单 / 应关 | D1 实际关单 / 应关 | D1 原事件首次发送后的额外发送尝试 |
|---|---:|---:|---:|
| 提前后同键到期重投 | 0/30 | 30/30 | 0 |
| 连续提前后到期 | 0/30 | 30/30 | 0 |
| 提前期间支付 | 0/0 | 0/0 | 0 |
| 无原消息重投，经发布扫描恢复 | 0/30 | 30/30 | 60，其中 30 次注入失败 |
| 补偿与原消息竞争 | 0/30 | 30/30 | 30 |

独立客户端复核 300 张订单。D0 有 150 个 WAITING 任务已有 SUCCESS 业务消息键；D1 为 0。核验时应关而未关从 120 降至 0，历史任务仍可能人工补发，永久遗漏数量不能从有限观测推出。两组矩阵均未观测到已支付订单被关闭、截止前关单或重复日志，D1 各轮的消费/订单终态符合断言。没有观测到数据库死锁或意外系统异常。D0 的竞争组因原发布扫描没有产生恢复消息，只能观察到原键重投被跳过。

**3 秒容差另算。** 超过容差时延后，容差内允许关单。专项运行的关闭日志比业务截止时间早 1.990 秒，完整回归中早 1.993 秒。如果业务要求绝不提前关单，现有规则仍不满足，需独立决策。

**已有任务与可靠性边界。** 历史 WAITING+SUCCESS 收到同键时可接管；发布前已经滞留且再无触发的旧任务不会仅因更新代码自动补扫。真实管理员扫描已发现受限窗口内的任务 562，把事件 1220 替换为 1221，使用含扫描请求号的新键；完成后再次扫描候选数为 0。D1 新提前路径仍使用原事件/业务键。任务闭环依赖数据库、已启用并运行的发布器及成功发送或故障后的恢复；耗尽发布重试、事件取消或基础设施长期不可用仍需处置。未启动真实 Broker。Spring 重启实验覆盖应用上下文和连接池，未模拟数据库进程故障。已知 FIX01/02 自然主键诊断继续保留。

原支付竞争 140 轮复核通过。顺序两组各 20 轮覆盖两种终态；自然竞争 100 轮支付胜 96，关单胜 4。合计支付胜 116、关单胜 24，无非法订单或资金不一致。

[生产 Diff](../../logs/transaction-evidence/phase4-fix/production.diff) · [逐轮核验](../../logs/transaction-evidence/phase4-fix/ledger/summary.csv) · [历史失败](../../logs/transaction-evidence/phase4-fix/D0/pay08/maven.log) · [专项日志](../../logs/transaction-evidence/phase4-fix/focused/maven.log) · [完整 Maven 报告](../../logs/transaction-evidence/phase4-fix/regression/maven.log) · [140 轮数据库复核](../../logs/transaction-evidence/phase4-fix/payment-ledger/summary.csv) · [停机检查](../../logs/transaction-evidence/phase4-fix/shutdown.txt)。

## Phase 5 · Outbox 实测报告（2026-12-09）

完整无筛选回归 19 个 Surefire XML，102 项测试，0 失败、0 错误、0 跳过。单独 OB01 为 1/1，首轮专项为 15/15，正式矩阵为 300/300；各批次有重复覆盖，不将它们相加当作独立测试数。使用真实 MySQL、事务代理、Mapper、TransactionTemplate、发布器、监听器与消费服务，MQ 发送端使用确定性替身。消息 ID 由替身生成。

| 场景 | 实际观察 |
|---|---|
| OB01 | WAITING 超时事件的键、payload 中 taskId/orderId、scheduled_time 和任务绑定正确；重放仍为一个超时事件和一个 ETA 事件。写后异常回滚全部建单数据，报价恢复未用 |
| OB02 | 未接收时的注入失败产生 FAILED、retry=1、错误原因和 30 秒退避，订单/任务保持等待 |
| OB03 | 退避前扫描没有再次发送；已选中事件的等待者取得行锁后复查时间，同样没有再次发送 |
| OB04 | 重试沿用事件行和业务键，监听器成功关单；事件 2272 在旧应用首败、新连接池重启后恢复，只有一条关单日志 |
| OB05 | 第 1–4 次为 FAILED，第 5 次为 DEAD_LETTER、next_retry_time=NULL。任务仍 WAITING，未新增消费记录或业务告警。真实管理员识别死信并补发，原死信保留；同请求重放复用补发结果，关单后再扫无候选 |
| OB06 | 同一事件 2 和 5 个发布请求只产生一次接收。正式组 50 轮均取得对应主键的真实等待边。两个不同事件可同时进入发送边界 |
| OB07 | 四种故障窗口均区分。未接收对应 0 次接收；接收后丢响应、Mapper 更新前故障对应 FAILED 但仍留有一次接收；Mapper 已更新 1 行后在 beforeCommit 注入异常，对应事务内 PUBLISHED、事务外 WAITING/version=0、一次接收。后续扫描再发，两个模拟消息 ID 指向相同业务键 |
| OB08 | 对两份实际模拟接收样本并发消费，再投同 ID 和异业务键；同键一条消费记录，异键增加一条成功记录，任务只完成一次、关单日志一条。另验消费事务先失败再同键恢复 |
| OB09 | 失败恢复后的支付先行、关单先行、自然竞争和重复交付均得到合法终态；正式自然竞争 47 笔支付、3 笔关闭 |

| 正式场景 | 轮数 | 尝试 | 模拟接收 | 提交为已发布 | 持久化发布失败次数 | 额外接收 | 轮耗时平均/P95，毫秒 |
|---|---:|---:|---:|---:|---:|---:|---:|
| 正常 | 30 | 30 | 30 | 30 | 0 | 0 | 38.025 / 61.630 |
| 首败恢复 | 50 | 100 | 50 | 50 | 50 | 0 | 31.447 / 49.335 |
| 重试耗尽 | 20 | 100 | 0 | 0 | 100 | 0 | 39.090 / 47.383 |
| 两发布器 | 50 | 50 | 50 | 50 | 0 | 0 | 38.291 / 44.756 |
| 收到后提交前故障 | 50 | 100 | 100 | 50 | 0 | 50 | 30.645 / 44.434 |
| 重复消息并发消费 | 50 | 100 | 100 | 50 | 0 | 50 | 35.091 / 49.723 |
| 恢复投递竞争支付 | 50 | 100 | 50 | 50 | 50 | 0 | 31.129 / 40.003 |
| 合计 | 300 | 580 | 380 | 280 | 200 | 100 | — |

正式样本有 300 个超时事件及 300 个独立核验的建单 ETA 事件。只发布目标超时事件。200 个事件经历失败或提交回滚后成功恢复；其中 100 个事件首次模拟接收成功、发布事务回滚，未计入持久化 retry_count。20 个预期死信与 280 个已发布事件分别核验。终态 233 笔关单、47 笔支付、20 笔保留待管理员恢复。应处理的非死信任务在核验时遗漏 0，重复业务副作用 0，已支付误关 0。原始异常栈中的 100 次指定 beforeCommit 故障均保留，正式批次未观测到数据库死锁、锁等待超时、连接池超时或其他意外系统异常。

表内计时从夹具提交、任务推进至到期之后开始，覆盖本轮扫描、故障、重试推进及消费等操作，部分场景还包括分支内的核验。750 次 scan 调用（含空扫和竞争跳过）平均 7.375 ms，P95 25.358 ms；正常组的 30 次单事件发布扫描平均 11.806 ms，P95 19.334 ms。用专用行推进时间，首败恢复组 31.447 ms 的平均轮耗时不包含现实中的 30 秒等待。没有测量 HTTP 吞吐、网络延时或生产恢复 SLA。

**两个额外诊断。** 提前消费持任务锁等待发布事务的事件锁，发布提交后成功将原事件重新安排，后续扫描无旧结果覆盖。事件 2956 在发送替身返回 FLUSH_DISK_TIMEOUT 且无异常时提交为 PUBLISHED。生产代码传递 sendStatus 但发布器只使用 messageId。这个通过的诊断用例记录现状；该状态下究竟有无耐久副本需要单独验证。建议先确定认可的发送状态和持久化要求，对不确定结果保留可恢复记录并接受重复交付，改动需另行确认。

[正式逐组核验](../../logs/transaction-evidence/phase5/ledger/summary.json) · [真实锁等待](../../logs/transaction-evidence/phase5/ledger/lock-waits.txt) · [提交前证据](../../logs/transaction-evidence/phase5/ledger/commit-boundary.txt) · [回滚后证据](../../logs/transaction-evidence/phase5/ledger/rolled-back.txt) · [完整回归](../../logs/transaction-evidence/phase5/regression/maven.log) · [证据索引](../../logs/transaction-evidence/phase5/index.json)。

## Phase 5.1 · 实测结论

S0 与 S1 在 MySQL 8.0.46、RR、Hikari=4 下用真实建单夹具。三种状态分别为 FLUSH_DISK_TIMEOUT、FLUSH_SLAVE_TIMEOUT、SLAVE_NOT_AVAILABLE，每组每种 20 轮。所有首次调用都由替身先记录模拟接收，再正常返回指定状态。收件证据与数据库事务独立。全部 120 个样本由独立客户端复核。

| 每种状态各 20 轮 | 错标已发布 | 保留恢复资格 | 下次成功重发 | 额外接收 | 重复关单 | 死信 |
|---|---:|---:|---:|---:|---:|---:|
| S0，每种状态 | 20 | 0 | 0 | 0 | 0 | 0 |
| S1，每种状态 | 0 | 20 | 20 | 20 | 0 | 0 |

OS01 已确认的 ID 与数据库一致；OS02–04 均保存可恢复状态及具体回执；OS05 七种异常/非法结果均未误记成功。OS06–07 的 60 轮 S1 全部沿用原键恢复，每轮收到两份、关单一次。OS08 两个独立持续故障样本各失败 5 次后停止扫描，原任务仍等待且无自动业务告警；管理员补发完成后再消费旧消息仍仅一条关单日志。OS09 原应用重启、早到与锁内复查回归通过。OS08 的两个人工处置样本单列，不在 120 个对照样本中。

| 资源专项，每档一次查询 | 订单查询耗时 ms | 四个事务的持锁下界范围 ms |
|---|---:|---:|
| 立即返回 | 54.407 | 73.119–78.093 |
| 100 ms | 124.058 | 125.692–126.641 |
| 500 ms | 511.592 | 515.355–517.358 |
| 2 s | 2059.154 | 2010.002–2011.283 |
| 3 s 后抛发送超时 | 3016.428 | 3017.706–3017.843 |

五档均观测到活跃 4、空闲 0、等待取连接 1，结束后活跃 0、空闲 4。发送超时档四个事务提交了 FAILED，发生连接池超时 0 次。20 个事件均在发送期间观察到独立主键排他锁。立即返回档也含测试同步、真实数据库操作及调度开销，每档样本量仅用于机制诊断。

完整回归 120 项，119 通过、1 失败、0 错误、0 跳过。AC04 百人抢单有 1 成功、97 正常拒绝、2 死锁；独立复跑 3/3 通过。最新锁图能与其中一个真实事务对应，属于抢单订单锁与幂等状态索引锁之间的等待环。当前阶段的发送结果优化无需触碰这两处更新，保留问题供独立验收。

[生产 Diff](../../logs/transaction-evidence/phase5-fix/production.diff) · [120 行数据库核验](../../logs/transaction-evidence/phase5-fix/database.tsv) · [资源原始报告](../../logs/transaction-evidence/phase5-fix/pool/maven.log) · [完整回归](../../logs/transaction-evidence/phase5-fix/regression/maven.log) · [匹配的锁图](../../logs/transaction-evidence/phase5-fix/ac04-recheck/before.txt)。

## Phase 5.2 · 2026-12-10 跨表死锁诊断

- 自然竞争原样运行 AC04。10/50/100 三组分别出现 0/2/0 次死锁，每组仅一次接单。订单 1729 的两个失败事务都出现在本窗口的独立错误日志，39747/39748 等待订单表 idx_pay_status 的同一索引项，39749 回写快照等待失败者的 idx_process_status。与历史 1622 方向一致，订单侧实际索引不同。
- 双事务首次探针只接受订单 PRIMARY 和单字段锁数据：默认计划捕获 1213，另两组观测超时。原报告在 controlled。随后按真实双方连接与订单表关联锁边，同时保留实际 index_name 和 lock_data。controlled-observed 三组通过，实际观察到 PRIMARY/idx_pay_status 两种路径。测试未放宽业务或错误码断言。
- 专项中订单 1734 的默认 index_merge 和 1735 的状态索引访问均导致 1213/40001；1736 的唯一键访问得到普通竞争拒绝。全回归中 1737–1739 重现对应三种结果。每组受害/竞争失败者已提交占位零条，胜者快照一条，订单、资金、统计、日志、推荐与 ETA 均通过逐项 SQL 断言。
- 无筛选 mvn test 共 123 项，121 通过、2 失败、0 错误、0 跳过。两项失败均为原 AC04：订单 1743 的 10 个请求中 1 成功/8 拒绝/1 死锁；订单 1744 的 50 个请求中 1/48/1；100 人组 1/99/0。测试没有自动重试。诊断用例预期的 1213 单独计数。
- 决策为优先申请公共 Mapper 单条 UPDATE 唯一键定位优化，暂缓自动重试。测试内两次候选对照通过尚不足以推断总体失败率。DL04–DL08、生产修复后的 80 轮/6100 请求均待授权。本轮没有生产 Diff。原 6100 次与新样本数据分布、统计信息和调度不同，历史样本无法给出新路径的发生概率；接单持锁写入 ETA Outbox，实际发送及其确认分支没有进入这两个事务，未发现 Phase 5.1 发送状态校验导致此锁环的证据。

[真实 DDL 与计划](../../logs/transaction-evidence/phase5-deadlock/natural/metadata.txt) · [自然竞争的全死锁日志增量](../../logs/transaction-evidence/phase5-deadlock/natural/mysql-window.log) · [受控计划和 SQL 绑定参数](../../logs/transaction-evidence/phase5-deadlock/controlled-observed/maven.log) · [完整回归](../../logs/transaction-evidence/phase5-deadlock/regression/maven.log) · [停机核验](../../logs/transaction-evidence/phase5-deadlock/regression/shutdown.txt)。

## Phase 5.2 最终验收数据（2026-12-11）

MySQL 8.0.46，campus_runner_test，3307，RR，Hikari 最大连接数 4。每组独立 80 轮、6,100 个请求，无自动重试。表中平均与 P95 是该档全部本地 Service 调用的毫秒数，包含连接池排队；每轮指标见逐轮账本。

| 版本 | 并发 × 轮 | 成功接单 | 正常拒绝 | 1213 | 平均 ms | P95 ms |
|---|---:|---:|---:|---:|---:|---:|
| L0 | 10 × 10 | 10 | 86 | 4 | 42.688 | 124.212 |
| L0 | 50 × 20 | 20 | 955 | 25 | 58.749 | 102.683 |
| L0 | 100 × 50 | 50 | 4,944 | 6 | 58.686 | 92.710 |
| L1 | 10 × 10 | 10 | 90 | 0 | 63.385 | 220.070 |
| L1 | 50 × 20 | 20 | 980 | 0 | 78.456 | 116.400 |
| L1 | 100 × 50 | 50 | 4,950 | 0 | 118.182 | 174.044 |

L0 有 20/80 轮未满足 AC04，客户端收到 35 个 1213。该窗口的 InnoDB 日志中有 35 条等待 idx_process_status、25 条等待订单 idx_pay_status、10 条等待订单 PRIMARY 的锁记录。L1 通过 80/80，本窗口无新增死锁图。锁等待超时、连接池超时和其他系统异常两组均为零。L1 各档 P95 均高于 L0；分开顺序运行、夹具持续积累，本次实验支持正确性判断，无法归因延迟差异或推导生产吞吐。

两组的独立 mysql.exe 核验共覆盖 160 张订单与 12,200 个参与者。每轮订单版本 2、资金版本 1，成功快照、接单日志、已绑定资金、接单 ETA 各一条。推荐记录版本 1，胜者推荐状态 3，其他为 4。各跑腿员计数增量与响应归属一致。所查重复接单、重复副作用及资金错配均为 0。[逐轮请求和副作用统计](../../logs/transaction-evidence/phase5-deadlock/final-fix/verified-rounds.csv)

旧 SQL 在订单 1928 上使用 index_merge，交集包含 uk_idempotent_key、idx_process_status，败者 1213。1929 强制状态索引也出现 1213。全回归中历史 SQL 在订单 2014 上经 PRIMARY 等待时复现，2017 的无提示 SQL 恰好选中唯一索引并正常拒绝，2018 强制状态索引仍产生 1213。L1 订单 2012/2013 和全回归的 2126/2127 分别观察到 idx_pay_status 的 X 等待与 PRIMARY 的 X,REC_NOT_GAP 等待，四次均为正常业务拒绝。L1 胜者已绑定 UPDATE 的 EXPLAIN 为 range、key=uk_idempotent_key、rows=1。负向对照的预期死锁单列。[历史受控实验](../../logs/transaction-evidence/phase5-deadlock/final-fix/L0-controlled/maven.log) · [生产受控实验](../../logs/transaction-evidence/phase5-deadlock/final-fix/L1-controlled/maven.log)

完整 Maven 首次运行 129/129 通过，0 失败、0 错误、0 跳过。原 123 项保留，新增两条历史主键路径和四项生产回归。包括订单幂等类 12 项、接单类 13 项、支付/超时竞争类 22 项、冒烟 6 项。真实后台按同键和 PROCESSING/SUCCESS 查询已提交胜者分别返回零条和对应记录一条。单独状态筛选的 EXPLAIN 走 idx_process_status、type=ref。已成功行与逻辑删除行再执行 markSuccess 均影响 0 行。[完整回归](../../logs/transaction-evidence/phase5-deadlock/final-fix/L1-regression/maven.log) · [实际索引和计划](../../logs/transaction-evidence/phase5-deadlock/final-fix/L1-regression/metadata.txt) · [复核历史证据清单](../../logs/transaction-evidence/phase5-deadlock/final-fix/verified-baselines.json)
