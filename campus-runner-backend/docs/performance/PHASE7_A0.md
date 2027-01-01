# Phase 7 · A0 HTTP 容量基线与独立环境

## Phase 7.4 · HTTP 验收和 A0-fixed 热点基线（2026-12-15）

**两处创建路径修复后，HTTP03 的 96 个请求全部创建成功。相同负载下原版仅 16 个成功，80 次 MySQL 1213。** 不启用重试。热点抢单的正确性通过，延迟仍高。每轮 50 人中有 49 人最终未接到订单，却都开启了完整接单事务。三轮合并 P95 为 10.840 秒，超过 1 秒参考目标。

[复现手册](BASELINE_GUIDE.md) · [逐轮数据](../../logs/performance/phase7/phase74/http/final/stages.csv) · [合并分位数](../../logs/performance/phase7/phase74/http/final/pooled.csv) · [分结果样本](../../logs/performance/phase7/phase74/http/final/outcomes.csv) · [资源](../../logs/performance/phase7/phase74/http/final/resources.csv) · [SQL 判定](../../logs/performance/phase7/phase74/http/final/checks.csv) · [交叉核验](../../logs/performance/phase7/phase74/http/final/crosscheck.txt)

### 实验条件与证据

- [原版建单](../../logs/performance/phase7/phase74/A0-original/Original74-20261215-102522-996/)使用归档的两个创建 Service 和两个 Mapper 字节码优先加载。[修复版建单](../../logs/performance/phase7/phase74/A0-fixed/Fixed74-20261215-102928-994/)和[热点与有限回归](../../logs/performance/phase7/phase74/A0-fixed/Hot74-20261215-103327-747/)加载当前编译产物。测试启动器校验加载位置，见各目录 *.source、bytecode.csv。只编译测试入口，沿用本地 141/141 报告。本轮 [src/main 1,349 个文件与旧基线 766 个文件哈希均无变化](../../logs/performance/phase7/phase74/http/production-check.txt)。
- Windows 16,108 MiB，开始可用 2,451 MiB。Linux 2 vCPU、3,868 MiB，可用 1,652 MiB，单独暂停 Dashboard 后 1,922 MiB。其余开发容器保持运行。MySQL 8.0.46、RR、0.75 核 / 1 GiB，Redis 7.2.14、0.25 核 / 192 MiB。后端 256–768 MiB、Hikari 最大 20、Tomcat 200，JMeter 64–256 MiB。HTTP 走本机 8088，依赖经 SSH 13307 / 16380 到客机回环 3307 / 6380。与 7.3 保持相同拓扑与容器组合。
- 三组从独立压测库导入不同新库，各 101 张 InnoDB 表，初始 371 单、1,002 条 Outbox。[有序逻辑快照 SHA-256 一致](../../logs/performance/phase7/phase74/http/final/sources.txt)。Redis 分用空闲 DB 1、2、3，物理实例共享。微信身份交换使用合成适配器，真实登录、Sa-Token、Redis、Controller、事务和 MySQL；模拟支付，隔离 MQ、AI、后台发布，保留 Outbox。三组依次执行，缓存温度、随机标识及出现失败后的表规模不能完全相同。不同日期的实验不合并。
- 34 份 raw.jtl。按正式请求计算最近秩分位数，合并原始样本再取分位。短批次 TPS = 新提交业务数 ÷ 各轮首个起跑至最后完成的时间之和，剔除登录、准备和独立核验。失败响应也参与全样本延迟。短批次不能推算持续容量。

### HTTP03 · 真实并发建单

每档三轮。每组 20 个测试用户，批内用户互异，跨轮复用合法会话。每组各 96 份独立报价和 96 个请求键。两组其他系统错误均为 0。

|版本|并发|计划 / 实发|成功|1213|系统异常率|均值 ms|P95 / P99 ms|有效 TPS|
|---|---:|---:|---:|---:|---:|---:|---:|---:|
|A0-original|2|6 / 6|4|2|33.33%|997.7|1247 / 1247|1.248|
|A0-original|10|30 / 30|3|27|90%|449.5|554 / 632|1.781|
|A0-original|20|60 / 60|9|51|85%|494.6|686 / 890|3.710|
|A0-fixed|2|6 / 6|6|0|0%|974.2|1169 / 1169|1.989|
|A0-fixed|10|30 / 30|30|0|0%|538.1|774 / 901|14.728|
|A0-fixed|20|60 / 60|60|0|0%|636.3|958 / 1030|21.186|

原版异常率 83.33%。10、20 并发下大量请求在提交前失败，不能以更低的全样本 P95 判断原版成功建单更快。测试侧按 requestId 记录 [JDBC 1213 / 40001](../../logs/performance/phase7/phase74/A0-original/Original74-20261215-102522-996/creation-errors.tsv)，与 MySQL lock_deadlocks 增量 80 吻合。[本次原版锁日志](../../logs/performance/phase7/phase74/A0-original/Original74-20261215-102522-996/mysql-window.log)中 181 条 insert intention waiting 均指向 uk_order_rule_deleted，这是等待记录数，不能计作 181 次死锁。修复组数据库死锁增量 0，空 stderr 窗口另用 [Docker 日志复核](../../logs/performance/phase7/phase74/http/fixed74-error-window.txt)。两处修复整体对照，不能从这组 HTTP 结果分别计算每处收益。

### HTTP04、HTTP06、HTTP07 · 有限回归

|场景|响应与新增业务|P95 / P99 ms|有效 TPS|
|---|---|---:|---:|
|同键 10 次|10 成功，1 新单，9 次重放|394 / 394|2.519|
|分散 10 单|10 人各接 1 单|807 / 807|12.392|
|分散 20 单|20 人各接 1 单|1110 / 1140|17.544|
|混合 12 次|查询、下单、模拟支付、接单各 3 成功，9 次变更|750 / 750|12.000|

均无系统异常。混合负载为不同资源的并发操作，不能作三条顺序端到端交易解释。分散 20 单超过 1 秒 P95 参考线，未观察到行锁等待。

### HTTP05 · A0-fixed 热点基线

六轮使用六张不同已支付订单。只将业务码 10001 且文案为“订单已被其他跑腿员接走”或“订单已被接走或状态已发生变化”的响应记作正常拒绝。每轮都只有一名胜者，无系统异常、死锁或池超时。起跑跨度来自 JTL 毫秒时间戳，0 表示落在同一毫秒。

|人数 / 轮次|起跑跨度 ms|提交 / 拒绝|胜者 ms|全体 P95 / P99 ms|Hikari 活跃 / 等待峰值|平均借连接 ms|行锁等待次数 / 累计 ms|SQL / Redis 增量|Redis PING 均值 ms|
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
|10 / 1|0|1 / 9|2708|3333 / 3333|10 / 0|31.64|9 / 23222|124 / 111|47.14|
|10 / 2|0|1 / 9|2375|2966 / 2966|10 / 0|27.01|9 / 20754|124 / 109|34.56|
|10 / 3|0|1 / 9|2655|3220 / 3220|10 / 0|33.52|9 / 22985|124 / 109|35.70|
|50 / 1|1|1 / 49|9630|10082 / 10208|20 / 30|5908.95|19 / 179153|453 / 483|39.49|
|50 / 2|2|1 / 49|10204|10812 / 10875|20 / 30|6248.40|19 / 193007|448 / 485|46.85|
|50 / 3|1|1 / 49|10253|10840 / 10964|20 / 30|6288.56|19 / 194256|448 / 485|40.33|

|并发|真实开启 / 提交 / 回滚|胜者 P95 / P99 ms|拒绝 P95 / P99 ms|整体 P95 / P99 ms|累计行锁等待|平均借连接|
|---|---:|---:|---:|---:|---:|---:|
|10|30 / 3 / 27|2708 / 2708|3266 / 3333|3266 / 3333|27 次，66.961 秒|30.72 ms|
|50|150 / 3 / 147|10253 / 10253|10840 / 10875|10840 / 10875|57 次，566.416 秒|6148.64 ms|

每档胜者仅 3 条，P95、P99 都取最大值。Spring 测试入口监听 AppRunnerOrderServiceImpl.acceptOrder 新事务的 afterBegin、afterCommit、afterRollback，累计计数，不将等待连接算成已开启。50 人三轮共 150 次借连接，150 次进入事务，147 次回滚。20 个连接同时占用时另有 30 个线程排队，每轮 19 次 InnoDB 行锁等待。累计等待可跨线程重叠，不能与单次借连接时间直接相加，也不能断言所有拒绝都在数据库等锁。

50 人三轮采样内宿主机 CPU 平均值范围 9.72%–11.32%，客机 19.54%–24.92%，可用内存最低分别 2,566 / 1,218 MiB，客机 swap 0，MySQL、Redis 未观测到 CPU 配额节流。证据支持热点行竞争和连接排队共同放大延迟，尚未分离胜者持锁期间各项 I/O 的贡献。最长响应 10,964 ms，接近 11 秒保护线，本次止于 50 人。

### 相同普通查询负载下的干扰

[查询独立窗口](../../logs/performance/phase7/phase74/http/final/overlay.csv)每组预热 5 秒，16 个线程共享 10 RPS 计划，正式 20 秒，均发出 200 次查询，发送滞后 P95 为 3 ms。写入于第 5 秒触发，实际首发偏移 5,021 / 5,020 ms。

|场景|窗内发出且窗内完成 QPS|查询均值 / P95 / P99 ms|第 5–10 秒查询 P95 / P99 ms|查询异常|接单结果|
|---|---:|---:|---:|---:|---|
|纯查询|9.95|195 / 339 / 414|339 / 414|0|无|
|叠加 10 人一单|10.00|206 / 348 / 382|343 / 405|0|1 胜、9 拒绝|
|叠加 10 人十单|10.00|198 / 337 / 393|348 / 392|0|10 胜|

纯查询有 1 次跨窗完成，所有 600 次查询最终均成功。按完成时间计入热身跨窗响应则分别为 10.10、10.05、10.05 QPS。叠加热点有 9 次锁等待共 9,643 ms，分散为 0。热点与分散波次期间查询 P95 都略高于纯查询，单窗口不足以确认持续干扰。此处叠加的是 10 人，不能推断 50 人冲击下查询仍然稳定。

### 同一后端与订单 380 的 1 → 10 → 1 查询

[对齐记录](../../logs/performance/phase7/phase74/http/latency.jsonl)。同一 Spring 进程、同一详情接口、Keep-Alive 开启。每档独立 JMeter JVM，热身 10 秒、采样 30 秒。不保证跨档复用同一客户端 TCP 连接。下表为均值，单位 ms。

|线程|样本|HTTP|服务端详情|Connect|借连接|Redis PING|MySQL SELECT 1|独立 SSH 回显|
|---|---:|---:|---:|---:|---:|---:|---:|---:|
|1|55|549.66|545.91|0|21.97|46.50|47.65|2.79|
|10|5335|55.60|55.33|0.007|约 0|5.54|8.04|2.21|
|1|58|514.76|513.55|0|21.32|36.03|42.50|2.72|

回到单线程后延迟再次升高，服务端也同步变化。HTTP 建连与一次性冷启动都不足以解释。池等待采样峰值均为 0，借连接耗时还包含连接检查等开销。复用连接的 Redis、MySQL 往返随并发明显变化，独立 SSH 回显变化较小。回显走独立会话，无法直接测出转发成本。保留依赖往返、连接校验、隧道及客机调度为候选原因，无直连对照，不作单因归因。

### 独立复核、统计边界和恢复

- 30 个写入窗口分别由独立 mysql.exe 只读事务核验。原版 16、修复版 96、回归组 57 条订单核验均通过，另核对 233 条接单参与记录。按场景检查归属、报价、成功快照、支付、资金、日志、推荐、累计接单变化、ETA 和超时事件绑定。80 个失败请求逐一确认报价未用、无对应订单或幂等记录，另按窗口核对任务、日志及事件等表增量。三个库的 all-orders.tsv 七类异常均为 0。结束时订单 / 待发 Outbox 分别为 388 / 1036、468 / 1196、429 / 1168，含准备数据。
- 资源表的累计增量取每档 start.json 至 end.json，排除夹具和事后审计，含启动、监控及有预热场景的预热。SQL 加总 Com_select、insert、update、delete，Redis 使用命令增量，均含探针。[稳态差值](../../logs/performance/phase7/phase74/http/final/steady.csv)只覆盖正式窗口内首末采样点，约 29 或 19 秒。资源约 1 Hz，可能漏掉短峰，缺值不作零。事务计数器、失败时写诊断文件与持续采样有开销，未单独扣除。
- 三组 innodb_print_all_deadlocks 均恢复到 0。独立容器退出码均为 0，端口 8088、13307、16380 残留监听 0。Dashboard 已恢复，能查到 broker-a。开发 MySQL、Redis、Nginx 起始时间不变。[启动前](../../logs/performance/phase7/phase74/http/preflight15.txt) · [停机](../../logs/performance/phase7/phase74/http/restore15.txt) · [恢复核验](../../logs/performance/phase7/phase74/http/health15.txt)。只保留证据和独立数据，不清卷。未实施 Redis 竞争控制、限流或万人实验。

## Phase 7.4 · 本机修复与历史故障记录（2026-12-14）

以下为 HTTP 续期前的本机实验。A0-original 对应两处修复前的业务版本，A0-fixed 对应任务与公共事件创建路径都已修复的版本。历史 JTL、Windows 本机 Service 数据与本次 HTTP 结果分别统计。

### 证据和故障演进

本阶段[证据目录](../../logs/performance/phase7/phase74/)下各路径均独立。工作区以 HEAD `e5eba74acc4f6c967cedcb9131dfdfe476f5c07d` 加未提交修改为起点，不能只按 HEAD 复原。A0-original 保存了 status、main.csv、原四个 Java 文件和字节码、之前的 Surefire 报告。archive73 完整复制 766 个文件，其中 33 份 JTL，原件和副本逐文件 SHA-256 核验差异 0。[校验记录](../../logs/performance/phase7/phase74/archive-check.txt) · [最终生产差异](../../logs/performance/phase7/phase74/A0-fixed/production.diff)

- **历史 HTTP03** 的 10 线程窗口实发 12、成功 4、1213 共 8，平均 905.5 ms，P95 和 P99 均为 1,086 ms。只有最后一张[完整锁图](../../logs/performance/phase7/phase74/A0-original/archive73/Write-20261214-151138-680/deadlock.txt)可以精确定位。4690 和 4697 在索引页 6 持有 uk_order_rule_deleted 尾部 supremum 的 X 锁，各自请求 X insert intention waiting，回滚事务 2。无法逐次归因其余 7 次。
- **任务表机制**。AppOrderServiceImpl.createOrder 外层事务已写入订单、核销、日志和 ETA 事件，随后调用 createWaitPayTimeoutTask。规则必须启用且订单快照匹配。原 SELECT ... WHERE order_id=? AND rule_code=? AND deleted=0 LIMIT 1 FOR UPDATE 在 RR 下精确查找不存在的唯一键时，会保护其所在的空隙。尾部伪记录代表最后一个值之后的间隙。两个事务的间隙锁可共存，但插入意向被对方的间隙锁挡住。环路来自预先持有的锁，单纯向同一间隙插入不同记录无需互斥。
- **仅改任务表的中间版**。full1 中 136/136 通过，随后独立的 local1 三档全部出现失败。[SQL 和锁图](../../logs/performance/phase7/phase74/local1/mysql-window.log)里 22 条等待均为 uk_event_key_deleted 上的插入意向，22 条 INSERT 均为 ORDER_TIMEOUT_CREATED。首对事务 64281、64280 分别插入 ORDER_TIMEOUT_TASK:2331、ORDER_TIMEOUT_TASK:2332，按字符串排序均在已有 ORDER_TIMEOUT_TASK:234 之前。两者先取得 X locks gap before rec，又相互阻塞。这里是普通记录前的间隙。11 次应用 1213 和锁日志窗口一致，未按 requestId 将每条日志强配给受害者。不能据此反推历史另外 7 次。
- **扩展授权后的最终版**。仅修改超时任务和公共事件各自的创建 Service、Mapper，并增加包内 TimeoutDuplicateKey。保留 MANDATORY、规则、逻辑删除、绑定时的状态和版本条件及影响行数检查。无新表、索引、隔离级别调整、事务重试、分布式锁或发布器改动。

### 实现与调用契约

[实际 DDL](../../logs/performance/phase7/phase74/full2/metadata.txt)与 V3.0.3 迁移中的业务键一致。两张表均有自增主键，任务还有 (task_no,deleted) 和 (order_id,rule_code,deleted)，事件还有 (event_no,deleted) 和 (event_key,deleted)。唯一键保证同一键最多一条未删除记录，任务与事件的一致性另外依靠同一事务、插入成功分支和绑定检查。

直接执行 INSERT，仅在 Mapper 插入语句周围捕获 DuplicateKeyException。只认 errno 1062、SQLState 23000 和准确的业务索引名后缀，其他错误原样传播。确认业务键冲突后用 FOR SHARE 读取已提交行，既绕开旧 Read View，也避免多个只读方都要求升级为 X 锁。若没有对应有效记录则抛原异常。重复键是单语句失败，实测 Spring rollbackOnly=false。1213 会回滚事务，不能走这个分支。没有使用 INSERT IGNORE 或通用 ON DUPLICATE KEY UPDATE，避免吞掉编号错误或覆盖历史。未知驱动或本地化消息格式会拒绝复用，需要重新验证。直接插入会消耗自增值和业务编号，重复事件也要先构造并序列化合法载荷，调用方不能依赖无效载荷被旧记录短路。

时间规则和历史任务不变。重复调用对 WAITING、PROCESSING、SUCCESS、FAILED、DEAD_LETTER、CANCELLED、SKIPPED 都只返回已有记录。逻辑删除释放有效键，历史记录及关联保留。原任务创建键 ORDER_TIMEOUT_TASK:<taskId>，后台 AdminOrderTimeoutServiceImpl.republishTask 使用独立补发键和后缀并更新任务关联。提前消息恢复仍沿用已绑定事件。创建入口不负责重开失败或已完成任务。

公共 createOrGetEvent 经源码核对共 11 个调用类、16 个调用点。以下按返回值用途归类，未声称每个模块都执行了端到端测试。

|调用范围|键与返回值|
|---|---|
|任务首次创建、管理员补发，各 1 处|任务 ID 或任务 ID 加补发后缀，取事件 ID 绑定任务。取消另走按 ID 的排他读|
|AI 知识库索引、AI 导出，各 1 处|作业 ID，校验或记录事件 ID|
|售后 6 处|工单 ID、备注 ID 或工单 ID 加请求 ID，只要求存在|
|评价和申诉 4 处|实体 ID 或 ID 加版本，只要求存在|
|OCR、风控各 1 处|OCR 作业加触发类型及请求，或设备上下文，忽略返回值|

未发现这些调用方在复用分支依赖事件排他锁继续改写事件。ETA 使用自己的写入器。按 ID 发布、重试、取消、补发、消费逻辑没有改动。

### 本地结果，独立 MySQL 8.0.46、RR、Hikari 4

|实验|2 人|10 人|20 人|合计|
|---|---:|---:|---:|---:|
|[仅改任务](../../logs/performance/phase7/phase74/local1/maven.log)，提交 / 1213|1 / 1|6 / 4|14 / 6|21 / 11|
|[两处修复](../../logs/performance/phase7/phase74/local2/maven.log)，提交 / 1213|2 / 0|10 / 0|20 / 0|32 / 0|

每档各一轮。Phase74LocalOrdersIT 用不同用户、报价、请求键，先提交夹具，再同时起跑，连接池最多 4 个。走真实 Service、MyBatis、MySQL，使用测试身份上下文和缓存替身。local2 死锁日志窗口 0 字节。两组没有其他系统异常。单轮结果只能说明在这些交错下未再发生原问题。两组均非 A0-original HTTP，不能折算成 HTTP TPS 或断言系统无死锁。

[mysql.exe 独立核验](../../logs/performance/phase7/phase74/audit1/check.tsv)覆盖全部 64 个参与者，53 次提交、11 次回滚，异常行 0。核对报价、订单、幂等快照、超时任务与绑定、日志、ETA、超时事件。实际持久化任务和事件数量增量分别是 21/42、32/64。失败用户未留下相应写入，报价仍为可用初始版本。

|用例|结果与证据|
|---|---|
|TC01 / TC02|原路径 67482 和 67483 各持有 supremum X，插入结果 1、1213。候选没有尾部预锁，两次受影响行数均为 1。机制探针刻意回滚幸存写入|
|TC03|阻塞 67436、等待 67437，真实 S WAITING。提交后共享任务 2512、事件 5382，只有一条有效任务和对应事件|
|TC04|阻塞 67466、等待 67467。2525 和原事件回滚，接管者创建 2526、事件 5391|
|TC05 / TC06|七种状态逐行比对，时间、版本、关联不变。删除标记非零的历史任务保留，重建使用新任务和新事件|
|TC07|复用 ID05 / ID06，观察任务和两类事件已写，再抛异常，独立读取证实全回滚，原键可重新提交|
|TC08|原支付超时、重启、Outbox 可靠性和发送状态用例均通过。真实 Broker、真实网络重投未验证|
|公共事件|原实现 event-before 两项契约通过。修复后五项覆盖五种事件状态、独立键和删除重建、三事务旧快照同键复用、事件号和任务号冲突。仅编号冲突使用编号生成器 Spy|

[最终 Maven 报告](../../logs/performance/phase7/phase74/full2/maven.log)共 **141 项，0 失败、0 错误、0 跳过**，原 129 加任务 7 和公共事件 5。显式 IT 的三档另计。全套日志含 TC01 和早期阶段刻意构造的死锁。target1 首次专项 9 项中 2 项没匹配到等待边，报告保留。改用阻塞事务 ID、等待连接 ID、索引和 WAITING 联合定位后 target2 为 9/9，未降低业务断言。本机所有诊断结束均恢复 innodb_print_all_deadlocks，最后确认 3307 停止、MySQL80 运行、3306 监听。

### 历史查询延迟复核

[原始 JTL 与 Actuator 对齐结果](../../logs/performance/phase7/phase74/latency73.jsonl)。两次均用同一 JMX、Keep-Alive 开启，均为闭环无目标速率，订单分别为 5、6。1 线程预热 10 秒、采样 30 秒，10 线程预热 30 秒、采样 120 秒，来自不同后端启动批次。

|线程|主样本|平均 / P95 ms|非零 Connect|平均 Connect ms|服务端详情均值 ms|Redis 探针均值 ms|Hikari 等待峰值|
|---:|---:|---:|---:|---:|---:|---:|---:|
|1|60|493.517 / 628|0|0|493.271|38.305|0|
|10|25201|47.104 / 91|155|0.006|46.901|5.074|0|

服务端按窗口内首末采样差值估算，覆盖 59、24971 次请求。Connect 为 0 不等于逐连接确认复用。差距也出现在服务端，建连时间不足以解释。Redis PING 同时变化。上文 12 月 15 日的 1→10→1 已统一后端进程、订单和计时配置，仍未分离网络与调度因素。

### Phase 8 候选设计 · 仅供评审，尚未实现

**入口和裁决。** 当前 POST /app-api/v1/runner/orders/{orderId}/accept 由 AppRunnerOrderController.acceptOrder 校验 DTO，直接调用带 @Transactional 的 AppRunnerOrderServiceImpl.acceptOrder。把候选 RunnerAcceptAdmissionService 放在 Controller 验证后、调用原事务代理前，门面本身不标事务。保持原 getCurrentRunnerContext(true)、getExistingOrder、IdempotentService.execute、doAcceptOrder 及所有校验。成功仍要求 SQL 同时匹配订单 ID、Version、WAIT_ACCEPT、PAID、FROZEN、runner_id IS NULL、发布者不是本人且更新 1 行。资金绑定、统计、日志、ETA、推荐更新和幂等成功响应仍在同一事务。Redis 只分配一次竞争机会。

**现有锁不能兼用。** AdminDispatchServiceImpl 调 DispatchCacheService.tryAcquireDispatchLock，用 DispatchRedisKeyBuilder.dispatchLockKey 生成 DISPATCH:ORDER_LOCK:<orderId>，值为 1，默认 30 秒。DispatchRecommendationLifecycleServiceImpl.afterOrderAssigned 会清除推荐缓存并调 evictDispatchLock 直接删除。该锁用于阻止管理员重复派单，缺少持有者标识，且清除点在业务事务内。新方案只复用 RedisTemplate、键构造风格和连接设施，不复用该锁、值、TTL 或删除方法。

**候选状态与时序。**

1. 先从 StpKit.APP 取得真实身份，限制 requestId 格式和长度。预检查可用短时、带失效通知的用户资格缓存，覆盖用户启用、认证、有效 profile、正常状态、允许接单及本人不可接本人订单。缓存未命中只准有界合并查验，无法证明合法时不发资格。防止伪造身份、频繁更换请求号长期占用，按用户限制在途资格数，审核、禁用和资格变更时失效，原事务内再次核实。
2. 请求作用域沿用 RUNNER_ORDER:ACCEPT:<runnerId>:<orderId>:<requestId>。复用现有归一化、排序 JSON 和 SHA-256，摘要当前包含 operationType=RUNNER_ACCEPT、runnerId、orderId。DTO 目前只有 requestId，换订单已换作用域。同作用域若将来增加参数，必须同步纳入摘要。重放先核验身份、权限、业务类型、业务 ID 和摘要；冲突拒绝，不能让热点拒绝覆盖已提交响应。命中可信成功标记的原用户走受保护的持久化快照读取或原幂等分支，不能把赢家拒绝为输家。缓存缺失、持有者相同但结果未明时合并同键请求，短等后有界读库确认，未决返回可查询的处理中结果。
3. 可选键 `accept:{orderId}:lease` 保存不可预测的持有者随机值、用户 ID、请求键指纹和摘要，`accept:{orderId}:done` 保存已提交的用户、请求指纹和订单版本，`accept:{orderId}:result:<fingerprint>` 仅缓存短期结果引用。使用同一 Redis Cluster hash tag 以允许单脚本操作。Lua 原子检查结果、已成交、同请求在途、他人在途及空闲抢占。只需要一个占位时 SET NX PX 已够用，多键判断采用短 Lua，禁止扫描或访问网络。其他用户持有资格只表示竞争中，不提前断言已被接走。
4. 初始租期建议先试 5 秒，约每 1.5 秒用 Lua 比较随机持有者后续期，设置总持有预算与请求超时，基于真实单次事务尾延迟调整。释放必须比较持有者，旧持有者禁止删除新租约。成功时仅在代理返回确认提交或 afterCommit 后写成交标记与结果引用并释放。业务拒绝、回滚在 afterCompletion 后按令牌释放；结果不明确时先查 MySQL，不能把超时等同回滚。进程崩溃依靠 TTL，提交后丢缓存或租约已变时由已提交数据修复，不能覆盖新租约。缓存 TTL 短于业务状态有效期，取消或重新开放须按版本失效，避免旧成交标记永久挡单。
5. Redis 故障时给短超时、熔断与按实例及订单分层的小型并发预算。先保护结果查询和普通交易，预算耗尽快速返回可重试的过载结果，区别于 10001 正常竞争失败。多订单按键隔离，另设全局预算避免多个热点同时耗尽 Hikari；多实例按总预算分摊，不允许全部直通。此处只提出边界，未实施限流或自动重试。
6. Phase 8 对照沿用本轮快照、SSH、容器与到达时刻。独立统计真实到达、资格通过、竞争中、已成交、重放、冲突、降级、事务开启/提交/回滚、Hikari 获取次数与等待、MySQL 语句及锁等待、Redis 开销、普通查询尾延迟。用每轮独立 SQL 确认一单一胜者。要报告每千次合法到达实际减少的事务数、连接获取与占用时间，不能将拒绝吞吐算成有效交易。

## Phase 7.3 · A0 正式基线（2026-12-14）

此次在 Windows 上用真实 JMeter CLI 和 Spring Boot，通过现有 SSH 转发访问独立 MySQL 与 Redis。沿用 7.1 的资源限额和开发服务保护规则。**已发现并发建单死锁，写入稳定容量尚未验收。** 当前结果可供同环境后续对照，不能外推为生产吞吐或万人并发能力。

[操作手册](BASELINE_GUIDE.md) · [交互曲线](../../logs/performance/phase7/baseline/report-20261214-154326/index.html) · [窗口统计](../../logs/performance/phase7/baseline/report-20261214-154326/windows.csv) · [资源统计](../../logs/performance/phase7/baseline/report-20261214-154326/resource.csv) · [业务分类](../../logs/performance/phase7/baseline/report-20261214-154326/by-operation.csv) · [JMeter HTML](../../logs/performance/phase7/baseline/report-20261214-154326/jmeter/index.html) · [中断与失败](../../logs/performance/phase7/baseline/report-20261214-154326/incomplete.csv)

### 环境和试验口径

- HEAD 为 `e5eba74acc4f6c967cedcb9131dfdfe476f5c07d`，工作区含未提交内容。独立实例 UUID 和版本、101 张表、索引、RR、Hikari 20、Tomcat 200、JVM 配额均延续前述配置。未重跑或覆盖 129 项 Service 回归。
- 创建前已存在测试卷，重启前 Windows 可用 4,270 MiB，虚拟机可用 1,538 MiB。暂停 Dashboard 后为 1,862 MiB。原 Broker、NameServer、AI、开发 MySQL、Redis、Nginx 都保持运行。对照时要保持相同背景服务，尤其 Broker。生产代码、Redis 竞争路径、全局隔离级别和连接池均未修改。
- 真实微信交换、支付渠道、MQ 网络与发布扫描、AI 调用未纳入。测试登录按角色编号和随机运行前缀分配合成身份，每人登录一次，保留真实 Sa-Token 及 Redis 会话。只有基础资料、报价与推荐直接准备。计时排除登录、准备和事后复核。详情查询各线程共享同一合法发布者和目标订单，属于热读。对照实验必须匹配登录用户数、待接单分布、初始行数、索引统计和事件积压。
- 闭环 A 记录窗口内实际完成的 HTTP 响应，可能包括预热末尾发起的样本。延迟按主窗口内发起并最终返回的请求，采用排序后向上取整分位数。B 的实际发送以 JMeter sampler 开始时间为准，不等同于网卡发包时刻。C 及写批次统计首发至末个响应的有限窗口。正常抢单拒绝限于已审核的两条 10001 消息。正常拒绝和重放不计入新增交易。混合场景按独立资源的成功写动作计 TPS，不能将三种动作相加解释为完整生命周期数。
- 监控每约 1 秒采集 Windows CPU、可用内存、Pages Input/sec、进程 CPU/RSS、JVM、Tomcat、Hikari、Redis INFO/PING、VM 及容器 cgroup、SQL 状态和 Outbox。VM CPU 包含 iowait，容器 CPU 以一个核为 100%。计数器相邻差分不跨初始化；监控每个 tick 使用 SHOW GLOBAL STATUS、三次 SELECT 和 Redis PING/INFO，仍可能计入统计。监控 Redis 与业务共享隧道。短批次可能不足两个采样点。JMeter GC 指标覆盖 CLI 整个进程，页面换入含文件缓存，不等同于交换区耗尽。
- 参考线为窗口 P95 ≤ 1,000 ms、系统异常率 ≤ 1%。稳定与代表性另行判断，有限批次即使达线也不作为长期容量。样本间断、异常或凭据问题单列。提前停止时不虚构未发请求。合并 HTML 只汇集完成并核验通过的窗口，跨场景总速率无容量意义，失败 JTL 保留在独立原目录。

### 首次访问与通道探针

| 阶段 | n | 客户端均值 ms | P95 ms | 服务端均值 ms | 每次借连接均值 ms |
|---|---:|---:|---:|---:|---:|
| 新 JVM 首次详情 | 1 | 719.24 | 单样本 | 717.96 | 21.02 |
| 连续预热 | 15 | 503.65 | 643.74 | 502.26 | 4.00 |
| 后续连续详情 | 60 | 504.65 | 617.62 | 503.46 | 4.71 |

这里用复用连接的 Python HTTP 客户端探测，登录和建单已完成。连续 60 次查询期间借用 180 次，GC 次数不变，已加载类数增加 14，累计编译时间增加约 1,526 ms。累计编译时间跨编译线程，不等于请求阻塞时间。JMeter 单线程也出现约半秒均值。跨机 SSH 下复用连接、去掉首个样本后的 30 次 Redis PING/GET 均值约 66.77/66.50 ms，JDBC SELECT 1 和订单主键读取约 68.18/71.52 ms。客机内 Redis 回环 PING 约 0.72 ms，Docker exec 内的 MySQL socket 探测约 3.88 ms。不同客户端及传输方式只支持把跨机往返列为候选原因。未开放外部直连，也未单独隔离 SSH、VMware、TCP 确认和 Windows 调度成本。高并发时 PING 中位数明显下降，不能把空闲 RTT 当作恒定成本。[探针明细](../../logs/performance/phase7/baseline/Probe-20261214-115007-462/probe.json) · [虚拟机内部探针](../../logs/performance/phase7/baseline/guest-probe.txt)

### 故障与降压记录

1. 50 线程试跑时共享 JSON 惰性对象并发取值失败，46 次未展开凭据请求得到 20001，4 条本地 NullPointerException。改为预先完整解析并校验身份。原始失败保留，修正后单独试跑为 452.00 QPS、P95 187 ms、0 异常。[原始试跑](../../logs/performance/phase7/baseline/Pilot-20261214-115353-367/HTTP01-pilot-50/raw.jtl)
2. 首次正式 10 线程运行在监控读取超时后连续 OSError，失联保护关闭 JMeter，已写入 4,945 条成功响应，后端出现 ClientAbortException。不能确定首次探针超时的唯一原因。改为仅重建异常的监控 Redis 连接，保留 15 秒监控失联停压，未重试业务。中断段不作为正式 120 秒结果。[现场](../../logs/performance/phase7/baseline/Matrix-20261214-150028-501/progress.txt)
3. **HTTP03 并发建单失败**。不同用户使用独立报价及 requestId，10 线程计划 20 次，实际发出 12，4 次成功、8 次 HTTP 200/业务码 99999、8 次未发。已发异常率 66.67%，中断段 6.403 QPS、2.134 新交易 TPS，P95 1,086 ms。独立 mysql.exe 重新按 20 个请求键、报价逐一复核。4 笔成功订单、快照、任务和日志正确，8 笔失败及 8 笔未发送均无订单和占位，报价未核销；Outbox 从 15 变为 23，符合 4 笔成功各两条。失败没有作为正常业务拒绝。[JTL](../../logs/performance/phase7/baseline/Write-20261214-151138-680/HTTP03-A-10/raw.jtl) · [首次 SQL](../../logs/performance/phase7/baseline/Write-20261214-151138-680/HTTP03-A-10/verify.tsv) · [逐键复核](../../logs/performance/phase7/baseline/Hot-20261214-151412-113/interruption.tsv)
4. InnoDB 累计死锁由 0 变为 8，锁超时 0。最后一张 [死锁图](../../logs/performance/phase7/baseline/Write-20261214-151138-680/deadlock.txt) 中事务 4690 与 4697 均执行 INSERT order_timeout_task，在 uk_order_rule_deleted(order_id,rule_code,deleted) 的同一页 supremum 上持有 X 锁，申请 X insert intention waiting。RR 下，[创建服务](../../src/main/java/com/campus/runner/modules/timeout/service/impl/OrderTimeoutTaskCreateServiceImpl.java) 先对尚不存在的订单规则组合 [FOR UPDATE](../../src/main/java/com/campus/runner/modules/timeout/mapper/OrderTimeoutTaskMapper.java)，不同递增订单 ID 可能落在同一索引尾部间隙。间隙保护可共存，后续插入意向与另一事务的间隙锁冲突。最后一张图支持该锁环，不能证明其他七次锁图完全相同。此处与此前幂等表 S→X 升级以及 markSuccess 查找路径不同。建议另行评估唯一约束先插入、冲突后当前读，须验证回滚、Outbox 原子性及重复任务语义。本阶段未实施。
5. 停止并发建单升压。后续待支付夹具串行建单，支付和接单仍实走 HTTP。HTTP03 另列单线程降压观测，HTTP07 限制一个建单发送线程，其余线程共享读、支付、接单队列。此结果不能代替无约束混合容量。

6. HTTP06 早期准备阶段的夹具支付线程复用长时间空闲的连接，触发 Windows 10053；该批未进入 JMeter。SQL 核对 63–102 共 40 张新订单均为未支付、无支付流水和资金。保留现场，夹具发送前主动关闭闲置超过 8 秒的连接，改用新批次，不补发不确定请求。[准备中断记录](../../logs/performance/phase7/baseline/Write-20261214-152138-538/prepare-abort.tsv)

### 实测表

单位为请求/秒、业务写入/秒及毫秒。下表列出完整正式窗口，历史中断见上文。warm 为独立预热批次，pilot 为短试，均不作容量结论。交易数字只纳入 SQL 复核通过的窗口。HTTP06 的 10/20/50 线程各用 40/60/80 张独立新订单，线程在同一批次内可继续领取其他新订单；单订单热点轮每名跑腿员仅发一次请求。HTTP07 每批 18 次查询、6 次建单、18 次支付、18 次不同订单接单，共 42 笔写入。

| 场景 | 线程 | 秒 | 发出 | 完成 | QPS | 新 TPS | 拒绝 / 重放 | 异常率 | 均值 | P50 | P95 | P99 | 最大 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| control-normal | 10 | 0.751 | 10 | 10 | 13.32 | 6.66 | 0 / 0 | 0.0% | 408.60 | 191 | 751 | 751 | 751 |
| control-plus-hot | 20 | 2.085 | 20 | 20 | 9.59 | 2.88 | 9 / 0 | 0.0% | 1232.05 | 1328 | 1981 | 2085 | 2085 |
| HTTP01-A-1 | 1 | 30.0 | 60 | 60 | 2.00 | 0.00 | 0 / 0 | 0.0% | 493.52 | 472 | 628 | 674 | 674 |
| HTTP01-A-10 | 10 | 120.0 | 25201 | 25201 | 210.01 | 0.00 | 0 / 0 | 0.0% | 47.10 | 41 | 91 | 136 | 188 |
| HTTP01-A-10-r2 | 10 | 120.0 | 24892 | 24893 | 207.44 | 0.00 | 0 / 0 | 0.0% | 47.57 | 41 | 97 | 140 | 228 |
| HTTP01-A-10-r3 | 10 | 120.0 | 24942 | 24942 | 207.85 | 0.00 | 0 / 0 | 0.0% | 47.43 | 41 | 92 | 141 | 222 |
| HTTP01-A-50 | 50 | 45.0 | 20437 | 20436 | 454.13 | 0.00 | 0 / 0 | 0.0% | 109.40 | 101 | 184 | 237 | 384 |
| HTTP01-A-100 | 100 | 45.0 | 18299 | 18299 | 406.64 | 0.00 | 0 / 0 | 0.0% | 245.27 | 222 | 462 | 601 | 1083 |
| HTTP01-B-50 | 50 | 25.0 | 1249 | 1247 | 49.88 | 0.00 | 0 / 0 | 0.0% | 67.36 | 63 | 115 | 143 | 167 |
| HTTP01-B-150 | 50 | 25.0 | 3750 | 3749 | 149.96 | 0.00 | 0 / 0 | 0.0% | 44.99 | 42 | 70 | 110 | 147 |
| HTTP01-B-250 | 50 | 25.0 | 6250 | 6240 | 249.60 | 0.00 | 0 / 0 | 0.0% | 51.92 | 48 | 88 | 122 | 205 |
| HTTP01-B-350 | 50 | 25.0 | 8793 | 8794 | 351.76 | 0.00 | 0 / 0 | 0.0% | 135.01 | 126 | 234 | 300 | 610 |
| HTTP01-B-450 | 50 | 25.0 | 8539 | 8540 | 341.60 | 0.00 | 0 / 0 | 0.0% | 145.21 | 134 | 249 | 328 | 639 |
| HTTP02-A-10 | 10 | 20.0 | 3675 | 3673 | 183.65 | 0.00 | 0 / 0 | 0.0% | 53.70 | 50 | 83 | 129 | 171 |
| HTTP03-reduced-1 | 1 | 5.508 | 6 | 6 | 1.09 | 1.09 | 0 / 0 | 0.0% | 889.00 | 877 | 967 | 967 | 967 |
| HTTP04-A-10 | 10 | 1.804 | 60 | 60 | 33.26 | 0.55 | 0 / 59 | 0.0% | 265.07 | 239 | 552 | 585 | 585 |
| HTTP05-C-10 | 10 | 3.226 | 10 | 10 | 3.10 | 0.31 | 9 / 0 | 0.0% | 2944.00 | 2909 | 3226 | 3226 | 3226 |
| HTTP05-C-50 | 50 | 9.161 | 50 | 50 | 5.46 | 0.11 | 49 / 0 | 0.0% | 8984.26 | 8990 | 9134 | 9158 | 9158 |
| HTTP06-A-10 | 10 | 2.441 | 40 | 40 | 16.39 | 16.39 | 0 / 0 | 0.0% | 538.70 | 505 | 792 | 830 | 830 |
| HTTP06-A-20 | 20 | 2.355 | 60 | 60 | 25.48 | 25.48 | 0 / 0 | 0.0% | 620.33 | 587 | 935 | 1032 | 1032 |
| HTTP06-A-50 | 50 | 2.307 | 80 | 80 | 34.68 | 34.68 | 0 / 0 | 0.0% | 958.38 | 913 | 1318 | 1528 | 1528 |
| HTTP07-reduced-10 | 10 | 3.1 | 60 | 60 | 19.36 | 13.55 | 0 / 0 | 0.0% | 286.98 | 275 | 522 | 902 | 902 |
| HTTP07-reduced-20 | 20 | 4.144 | 60 | 60 | 14.48 | 10.13 | 0 / 0 | 0.0% | 340.43 | 335 | 730 | 900 | 900 |

### 开放到达与排队

B 模型用 50 个有界工作线程按绝对时间调度，8 秒预热、25 秒正式。窗口 HTTP 完成数按墙钟统计，跨界的预热样本可能进入窗口。计划起跑延迟指实际开始相对其计划时间的差。计划到完成仅针对最终发出的本窗口计划请求，未发样本不具备延迟。

| 目标 RPS | 计划 | 实发 RPS | 完成 QPS | 计划未发 | 计划未按窗完成 | 起跑延迟 P95 ms | 计划至完成 P95 ms |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 50 | 1250 | 49.96 | 49.88 | 0 | 5 | 3 | 115 |
| 150 | 3750 | 150.00 | 149.96 | 0 | 8 | 2 | 71 |
| 250 | 6250 | 250.00 | 249.60 | 0 | 23 | 3 | 89 |
| 350 | 8750 | 351.72 | 351.76 | 125 | 174 | 422 | 584 |
| 450 | 11250 | 341.56 | 341.60 | 3148 | 3197 | 6764 | 6898 |


350 档的 8,793 次实际发起中有 168 条从预热延后，当前窗口计划请求仅发出 8,625 条。450 档实际发出 8,539 条，其中 437 条来自预热，当前计划只发出 8,102 条，未发 3,148 条。未发不能算作 HTTP 失败或成功，不能用采样器延迟隐藏排队。这是有界发压端和被测服务共同形成的约束。

### 热点与普通流量

- 10 人同一订单，客户端开始时间极差 0 ms（毫秒精度），1 名胜者、9 名正常拒绝。50 人同一新订单，极差 3 ms，1 名胜者、49 名正常拒绝。每轮独立验证版本、报价、支付流水、冻结资金、接单日志、胜者响应、败者无占位、推荐和累计值、ETA、超时任务及 Outbox。没有借此声称所有事务都同时进入数据库。
- 10 人轮 P95 超过 3 秒后先暂停，核对资源再执行一次获授权的 50 人单波。50 人 P95 9,134 ms，最大 9,158 ms，超过 8 秒保护线，距客户端 12 秒超时较近，**100 人热点未执行**。两档在不同 JVM 运行，池初始空闲数、JIT 和背景负载不完全相同。
- 50 人窗口外包快照覆盖 50 次获取连接，累计等待约 275.39 秒，平均约 5.51 秒（使用 windows.csv 的 bracket 字段，区间内的 resource.csv 仅覆盖部分借用），最多 39 个等待者。数据库累计新增 19 次行锁等待、约 153 秒总等待，未新增死锁。重叠事务的累计时间不可简单相加成墙钟耗时。采样期间客机 CPU 约 29%，与详情热读时的高 CPU 不同。符合部分请求占用连接等待订单锁、其余请求等待连接的现象。没有逐事务锁图证明每一次等待都来自同一行。
- 额外单波对照保持 5 个普通查询和 5 个独立接单，叠加 10 个热点请求后，普通查询均值 191 → 670.6 ms，普通接单 626.2 → 818.4 ms。两组分别核验 5 和 6 张已接单订单。每类只有 5 个样本，总并发也从 10 变为 20，尚不能独立量化热点本身的净影响。

### 资源和容量判读

| 场景 | VM CPU 均值 | MySQL 单核 % | Broker 单核 % | Hikari 平均等待线程 | 借用均值 ms | Tomcat busy 峰值 | JVM 堆峰值 MiB | JMeter RSS 峰值 MiB |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| HTTP01-A-1 | 21.82% | 2.17 | 17.89 | 0.00 | 4.71 | 2 | 177 | 183 |
| HTTP01-A-10 | 75.26% | 31.73 | 14.84 | 0.00 | 0.00 | 11 | 210 | 239 |
| HTTP01-A-50 | 97.87% | 59.77 | 13.76 | 14.96 | 9.90 | 51 | 217 | 243 |
| HTTP01-A-100 | 98.25% | 59.25 | 14.61 | 60.87 | 52.57 | 101 | 223 | 261 |
| HTTP01-B-50 | 46.07% | 11.47 | 15.76 | 0.00 | 0.00 | 7 | 203 | 226 |
| HTTP01-B-150 | 73.65% | 25.11 | 14.20 | 0.00 | 0.00 | 10 | 212 | 242 |
| HTTP01-B-250 | 86.67% | 39.32 | 13.38 | 0.00 | 0.01 | 26 | 210 | 244 |
| HTTP01-B-350 | 98.14% | 59.40 | 15.90 | 14.36 | 13.35 | 51 | 208 | 245 |
| HTTP01-B-450 | 98.61% | 56.99 | 20.55 | 15.48 | 17.60 | 51 | 218 | 244 |
| HTTP01-A-10-r2 | 73.94% | 31.75 | 14.13 | 0.00 | 0.00 | 11 | 213 | 233 |
| HTTP01-A-10-r3 | 75.59% | 32.43 | 13.98 | 0.00 | 0.00 | 11 | 210 | 238 |
| HTTP02-A-10 | 82.80% | 46.58 | 12.81 | 0.00 | 0.00 | 11 | 196 | 232 |


- A 的 50 → 100 线程，吞吐 454.13 → 406.64 QPS，下降约 10.5%，P95 184 → 462 ms。两档 VM CPU 约 98%，Hikari 平均等待线程 14.96 → 60.87，获取连接均值约 9.90 → 52.57 ms。Tomcat 忙线程最多 101，尚未达到 200。MySQL 存在节流但没有连续占满 0.75 核的证据，不能认定单一 SQL、连接池大小或 SSH 加密就是唯一瓶颈。50 线程档 Windows 整机平均 25.72%，JMeter、SSH 分别约占 0.35、0.29 个核心，MySQL 的 nr_throttled 增加 27、throttled_usec 增加 334,406。100 线程时 Hikari 等待峰值 74。Broker 始终占用一部分 CPU。
- 450 RPS 档的观测完成速率低于 350 档。实际发出能力及排队偏差必须一起看。250 RPS 是本次 B 模型中最高的无计划丢发、接近目标且延迟达线档位，但只测了 25 秒。50 线程只是短窗已测峰值，不是系统理论上限。三次 10 线程 × 120 秒实际完成 75,036 条响应，合计 360 秒，平均 208.43 QPS，P95 分别为 91、97、92 ms，三次系统异常均为 0。这是目前可以重复验证的同拓扑长窗参考。
- 独立接单最高实测 34.68 TPS（50 线程），P95 1,318 ms 未达线。短批次中达线最高为 25.48 TPS（20 线程）。混合写入在 10 线程达到 13.55 TPS，20 线程降至 10.14 TPS。写入窗口约 2–6 秒，包含首轮连接建立、分配和排空。只对写入试验报告观测值，没有给出长期稳定 TPS。原因是并发备单本身触发死锁，后续只能串行准备，且发布器停用使测试数据持续增长。
- 由于 VM 接近持续满载，不再上调至 200、500、1000。复测选择资源较宽松的 10 线程详情查询，首轮和后两轮之间存在数据增长，后两轮在同一 JVM、同一夹具下完成。其余档位不做三次稳定性声明。保持准入参考线，不以扩大连接池、延长请求超时或事务重试换取结果。

### 最终复核与回收

[全库只读 SQL](../../scripts/performance/Verify-Baseline.sql) 由最后一轮结束后的独立 mysql.exe 执行。[原始结果](../../logs/performance/phase7/baseline/Repeat-20261214-153640-188/all-orders.tsv) 包含历史冒烟、建单夹具、未支付夹具和已完成批次。共 371 张订单，其中待支付 75、待接单 36、已接单 260。重复用户请求、报价或创建快照异常、支付或资金不符、接单不符、跑腿员累计不符、事件不符、非成功幂等记录七类计数均为 0。该结果不能抵消 HTTP03 的八次失败。

本次开始前已有 3 条 Outbox，结束时 1,002 条全部待发布，payload 合计 151,184 字节。库表估计分配 10,731,520 字节，受 InnoDB 统计缓存、预分配及取样影响，不代表磁盘净增长。没有自动清理、重置或发送这些事件。后续对照要重建相同分布并记录预热前快照，不可直接把增长后的数据库与早期样本相除。

SSH 隧道、后端和 JMeter 已退出，独立容器退出码均为 0，卷和网络保留。已按原 ID 恢复唯一暂停的 Dashboard，Broker 注册正常，开发 MySQL 和 Redis 健康，开发 MySQL、Redis、Nginx 重启计数均为 0。[恢复证据](../../logs/performance/phase7/baseline/restore-health.txt)

### 7.3 当时的后续计划（历史记录）

以下保留原始实验建议。当前顺序以 7.4 为准，Phase 8 仅做 Redis 竞争控制，Phase 9 再做限流，万人实验留给 Phase 10。

1. 先处理或隔离建单间隙死锁的风险。未经授权不改变生产实现。为 A0 和候选组各准备同样的订单分布、唯一身份、会话、报价、索引统计、推荐数据和 Outbox 基数。用独立的预置数据副本，不能清理开发库。记录代码哈希和拓扑。
2. 独立校准发压器，评估 SSH 与仅对受控主机开放的隔离直连，若改变拓扑则重新建立 A0。将后端和发压机分开。先测空载和小波次，预估客户端 CPU、堆、网络和文件描述符。评估多个负载节点、统一时钟与绝对起跑时间，记录 10/50/100 ms 内真实发出人数。到达不足时标为未达到目标。
3. 以 10/50 人复核原结果，解决超时风险后再按 100、200、500、1000、2000、5000、10000 逐档决定能否继续。每个峰值用新订单和互不重复的合法跑腿员，另设同总并发独立订单对照。每档独立复核数据库及拒绝语义，设置低速查询、支付哨兵；一旦一致性失败、接近超时、发压器落后或持续资源耗尽立即停止。万人是候选到达目标，不能把线程配置当作达成证据。
4. 在新的授权下才评估限流、Redis 前置竞争等方案。每次只改变一个变量，数据库最终条件更新及资金一致性检查始终保留。分别比对真实交易、正常拒绝、限流、系统异常、其他接口尾延迟与数据库压力。

---

2026-12-14，Windows 后端与 JMeter 同机，MySQL 和 Redis 位于 VMware 的独立容器中。Phase 7.1 和 7.2 已执行，详见下方实测与复现。创建前的历史采样保留用于排障。Phase 1–6 的 Service 实验数据单独存档。

## 7.1–7.2 验收记录（2026-12-14，UTC+8）

[原始证据目录](../../logs/performance/phase7/a0-20261214-111443-001/) 位于 Git 忽略目录。成功运行的标识为 `a0-20261214-111443-001`。本次只对同步链路做冒烟，未做容量测试。下方历史说明和配置分析中的“创建前”“拟”均为早期记录，以本节实测为准。

### 资源与连接

- SSH 主机指纹校验及专用密钥认证通过，本次授权截至 2026-12-14 18:56:34。未延长。客机 2 vCPU、4 GiB，Linux 可见 3,867 MiB。初检 Windows 可用 5,093 MiB，客机仅 1,583 MiB。核查现有连接、消费组、定时消息和服务依赖后，按授权暂停五个容器。Dashboard 到 Broker 的两条连接经 NAT，暂停 Dashboard 后消失。Broker 和 Dashboard 到 9876 的连接与内部路由相符。未观察到外部业务客户端，无法排除离线或定时使用者。[停止记录](../../logs/performance/phase7/pause-a.txt) · [历史主题](../../logs/performance/phase7/topic-check.txt)
- [创建前最后一次采样](../../logs/performance/phase7/readiness-20261214-110637-719.json) 显示 Windows 可用 5,032 MiB、客机 2,863 MiB、Docker 盘 40,494 MiB，端口与同名资源冲突均为 0。使用现有镜像，未拉取新镜像。专用网络 `campus_perf_net`，数据卷 `campus_perf_mysql_data`、`campus_perf_redis_data`。独立实例、卷和网络保留，停止操作不会执行删除。
- [实际镜像、限额、映射和索引](../../logs/performance/phase7/a0-20261214-111443-001/docker-sql.txt)。MySQL 8.0.46，0.75 CPU、1 GiB，Windows 回环 13307 → SSH → 客机回环 3307 → 容器内 3306。UUID `66a2d493-f76b-11f1-b842-f260a424db22`，库 `campus_runner_perf`，RR，101 张 InnoDB 表，保留 uk_idempotent_key 和 idx_process_status。仅导入已审核 DDL 与一条待支付规则，应用账号只有本库 SELECT、INSERT、UPDATE 权限。Redis 7.2.14，0.25 CPU、192 MiB，16380 → 6380 → 6379，独立 ACL、AOF、96 MiB noeviction。应用配置与其他环境隔离。
- [测试入口](../../src/test/java/com/campus/performance/PerformanceApplication.java) 仅在测试类路径中，显式导入交易组件，未扫描生产全应用。仅用本次随机前缀和三个角色后缀换取合成 openid。注册、钱包、Sa-Token、Redis、鉴权与交易均走真实代码。基础资料由 SQL 初始化，建单、支付和接单由 HTTP 完成。无微信外部网络、真实支付、AI、RocketMQ 收发、后台发布扫描或消费资源竞争。保留超时任务和 Outbox 写入。未修改生产代码、事务隔离级别、FOR SHARE、FORCE INDEX 或订单条件更新。
- [performance 配置](../../src/test/resources/application-performance.yml) 只监听 127.0.0.1:8088，Spring Boot 3.5.14，JVM 256–768 MiB。JMeter 5.6.3 CLI 64–256 MiB。使用 JDK 21 的实际可执行文件，避免 Windows javapath 引导进程与监听 PID 不同。首次 PID 检查未通过时未发送业务请求。[本次 PID 核验](../../logs/performance/phase7/a0-20261214-111443-001/listeners.csv)

### HTTP 与独立 SQL

首次登录 1、2、3 后，建单报 64103。容器会话使用 UTC，DATETIME 报价截止 04:13:48，在 JVM 的本地时间 11:13 已过期。订单和幂等记录各为 0。保留原用户和夹具，只对压测 mysql.exe、JDBC 连接设置 +08:00，不改全局时区和一小时报价有效期。[失败响应](../../logs/performance/phase7/a0-20261214-111311-784/http.jsonl) · [时钟和回滚](../../logs/performance/phase7/quote-sql.txt)

| 成功运行的检查 | 实际结果 |
|---|---|
| 登录和权限 | 用户 4、5、6 的 openid、ID、令牌各不相同。三次登录结束后，4 可以建单、查详情及支付，5、6 都能在大厅读到该订单。Redis APP 令牌由 3 增至 6。匿名 GET 返回 HTTP 200、业务码 20001、success=false，无订单数据 |
| HTTP01 | 订单 1，发布者 4，状态 0/0/0，runnerId 为空。1 次 GET，HTTP 200、业务码 200，659 ms |
| 模拟支付 | 支付流水 1，订单进入 1/1/1。两个推荐均在抢单前提交 |
| HTTP05 | 双线程、不同令牌和请求号，同一订单，两条样本开始时间相差 1 ms。用户 5 成功，HTTP 200、业务码 200，1,676 ms。用户 6 正常拒绝，HTTP 200、业务码 10001，“订单已被接走或状态已发生变化”，1,733 ms |
| 独立连接 | 订单 1、胜者 5，十个断言全部为 1。订单状态 2/1/1、version=2，资金归属 5、冻结 10.00、version=1。报价已用，成功支付一笔。接单日志一条，5/6 累计 1/0、推荐状态 3/4。创建、支付、接单各一条成功快照，败者无已提交的抢单占位。创建 ETA、超时、接单 ETA 各一条 |

[脱敏登录与业务记录](../../logs/performance/phase7/a0-20261214-111443-001/http.jsonl) · [HTTP01 JTL](../../logs/performance/phase7/a0-20261214-111443-001/HTTP01.jtl) · [HTTP05 JTL](../../logs/performance/phase7/a0-20261214-111443-001/HTTP05.jtl) · [SQL](../../logs/performance/phase7/a0-20261214-111443-001/verify.sql) · [断言](../../logs/performance/phase7/a0-20261214-111443-001/checks.tsv) · [明细](../../logs/performance/phase7/a0-20261214-111443-001/details.tsv)

HTTP05 的两条 JTL 均 success=true 表示符合预期，其中只有一个成功交易。服务端 HTTP 计时器也把两个请求记作 HTTP 200。仪表盘必须按业务码及订单落库计数区分交易、拒绝和异常。启动时间接近无法证明读取到同一旧版本或等待同一把锁。

### 监控快照

| 数据 | 冒烟前 | 冒烟后 |
|---|---:|---:|
| Windows 可用 MiB / CPU 采样 | 4,213 / 11% | 4,207 / 11% |
| 后端工作集 MiB | 454 | 450 |
| 客机可用 MiB / 已用交换 MiB | 2,446 / 0 | 2,430 / 0 |
| MySQL / Redis 容器 MiB | 411.3 / 3.352 | 414.4 / 3.379 |
| Tomcat busy / current / max | 1 / 10 / 200 | 1 / 10 / 200 |
| Hikari active / idle / pending / max | 0 / 5 / 0 / 20 | 0 / 5 / 0 / 20 |
| JVM 已用堆 MiB / 累计 G1 Young 暂停次数 | 约 96 / 1 | 约 141 / 1 |
| Redis 处理命令累计 / 驱逐数 | 124 / 0 | 235 / 0 |
| Outbox 待发布数 / payload 字节 | 0 / 0 | 3 / 428 |

健康 UP，Hikari 获取连接超时累计 0。MySQL 库的 data_length + index_length 估计值前后均为 10,731,520 字节，分配页统计无法反映每条写入。独立实例自启动至业务复核后累计 Com_select 275、Com_insert 37、Com_update 20、行锁等待 1，包含建库、探针和首次失败等，不能归因于单条 HTTP。Redis 命令数也含探针。采样时刻包含监控本身，不能推断峰值或瓶颈。HTML 中的小样本速率和分位数不用于容量判断。

[宿主机](../../logs/performance/phase7/a0-20261214-111443-001/host.csv) · [客机前](../../logs/performance/phase7/a0-20261214-111443-001/guest-before.txt) · [客机后](../../logs/performance/phase7/a0-20261214-111443-001/guest-after.txt) · [Prometheus 前](../../logs/performance/phase7/a0-20261214-111443-001/before.prom) · [Prometheus 后](../../logs/performance/phase7/a0-20261214-111443-001/after.prom)

### 启停及复现

在后端根目录用 PowerShell 7.2+，配置 JAVA_HOME、mvn、mysql.exe 和本机已有的 Maven 离线依赖。使用有效专用授权，重复执行授权脚本不会延长旧授权。到期后须在客机控制台核对并撤销过期公钥，再按上文交互登记。不要在命令行填写密码。脚本按本机实际 JMeter 目录设置默认路径，可用 -JMeterHome 指定。

首次创建专用环境才执行以下两条。本机已完成，复用时跳过。创建检查预期无同名资源，不能用它判断已创建环境是否正常。初始化中断时保留现场，禁止清库重来。

```powershell
./scripts/performance/Invoke-Guest.ps1 create
./scripts/performance/Invoke-Guest.ps1 schema
```

下次复测需要先满足 Windows 至少 2,048 MiB、客机至少 1,792 MiB、Docker 盘至少 5 GiB 的保护条件。若需再次暂停原容器，先重新核对依赖并取得授权。启动脚本不会自动停止其他服务。

```powershell
./scripts/performance/Invoke-Guest.ps1 start
./scripts/performance/Invoke-Guest.ps1 status
./scripts/performance/Invoke-A0.ps1 Check
./scripts/performance/Invoke-A0.ps1 Smoke
$run = (Get-ChildItem logs/performance/phase7/a0-* -Directory | Sort-Object Name -Descending | Select-Object -First 1).FullName
Get-Content "$run/http.jsonl","$run/checks.tsv","$run/details.tsv"
./scripts/performance/Export-A0Report.ps1 -Run $run
./scripts/performance/Invoke-Guest.ps1 stop
```

启动器运行 mvn -o test-compile，复用既有 Surefire 的 java.class.path。缺少报告时运行 AiOrderSlotResolverTest 取得测试类路径。依赖变更或移动目录后应更新该报告。每次启动建立独立证据目录，Check 和 Smoke 结束时自动关闭 JVM 和隧道。需手动检查时用 Serve 代替 Smoke，在另一窗口执行下面的命令。Serve 最长 15 分钟，仅用于检查，实际登录由 Smoke 为每次运行生成。复核历史数据时使用对应成功目录中的只读 verify.sql、details.sql，脚本已通过独立 mysql.exe 运行两份 SQL。不要将凭据或未脱敏响应写入证据。

```powershell
Invoke-RestMethod http://127.0.0.1:8088/actuator/health -NoProxy
(Invoke-WebRequest http://127.0.0.1:8088/actuator/prometheus -NoProxy).Content
# 使用 Serve 输出的本次路径
New-Item -ItemType File -Path '<本次 Serve 目录>/stop'
```

本次已验证独立容器停止、重新启动和 Check。[重启后检查](../../logs/performance/phase7/a0-20261214-111752-907/index.tsv) 显示容器端口 3306、会话 +08:00、唯一索引单列 idempotent_key，UUID 未变，Redis 仍有 6 个合成令牌，健康 UP。最终两个压测容器 Exit 0，保留卷、网络及账号。原五个服务均按 ID 恢复。Broker 和 NameServer 暂停时退出码 137、OOMKilled=false，无法确认优雅退出。恢复后 broker-a 已注册，七个业务组均无积压，两个历史主题 maxOffset 集合与停止前相同，AI 健康检查通过。开发 MySQL、Redis 仍 healthy，Nginx 运行，三者重启计数均为 0。客机恢复后采样可用 1,633 MiB，低于重启门槛。[恢复记录](../../logs/performance/phase7/restore-health.txt)

### Phase 7.3 建议，未执行

1. 重新确定服务窗口和资源预算。先对比 SSH 与经批准的受限直连，保持数据规模、连接池、CPU 配额、预热和时长一致。若只能转发，结论限定为该拓扑。固定合成用户、订单和待发布事件初始量，单独记录数据库增长。
2. 先做 HTTP01 与列表纯读预热，再用新订单测下单、支付、独立订单接单和单订单热点竞争，最后验证混合负载。先 1、10，再按资源逐档评估 50、100 及以上。每档先短试，再决定持续时间。明确交易 TPS、原响应重放、正常拒绝、HTTP 故障和系统异常的分母。
3. 同步采集目标及实际发送速率、P50/P95/P99、JMeter 与后端独立 CPU/堆/GC、Tomcat、Hikari、VM 交换、Docker CPU 限流、MySQL 语句和锁等待差值、Redis 延迟。发现一致性失败立即停止。持续排队、交换、客户端发压不足、错误率明显上升或吞吐不增而尾延迟上升时暂停升级，保留失败样本。未实施 Redis 前置竞争、限流或其他优化。

## Phase 7.1 复核与暂停条件

### 专用 SSH 登录与服务影响检查

在后端目录用 Windows PowerShell 执行一次以下命令。密码仅在 SSH 的本机提示中输入。旧的交互检查只授权单次连接。

```powershell
.\scripts\performance\Enable-PerformanceSsh.ps1
```

脚本使用专用 known_hosts 核对控制台指纹。Ed25519 私钥在当前 Windows 用户的 LocalAppData 下，由用户专属 ACL 保护，不设交互口令。客机端仅追加对应公钥，使用客机 UTC 时钟设定 8 小时有效期，来源为 VMnet8 的 192.168.89.1，允许的本地转发目的地为客机回环 3307、6380。密钥能以 runner 身份执行远程命令，runner 具备 Docker 操作权限。到期后该授权行失效，重复运行保留原有效期。需要提前撤销时，在客机控制台用 `nano ~/.ssh/authorized_keys` 找到本次追加的 campus-perf-phase7 公钥，核对对应公钥后仅移除该行。

安装成功后会自动调用以下检查。即使资源不足，已成功取得的 SSH 会话检查和采样仍保存在 logs/performance/phase7 下。

```powershell
.\scripts\performance\Test-PerformanceReadiness.ps1 -InspectServices
```

2026-12-14 10:46:25 与 10:47:50 采样中 Windows 分别可用 1,214 MiB、917 MiB，8088、13307、16380 均无监听冲突。专用密钥本地权限验证成功，当时客机认证待完成。以下容量估算仍来自先前客机快照。实际可释放量取决于共享页和工作负载。[复测记录](../../logs/performance/phase7/readiness-20261214-104747-844.json)

| 候选服务 | 历史内存 | 依赖和影响 |
|---|---:|---|
| rocketmq-dashboard | 326 MiB | MQ 管理与监控，需访问 NameServer 和 Broker；优先评估单独停此容器 |
| rocketmq-broker | 795.8 MiB | 依赖 NameServer 注册与路由，停止会中断收发、延迟投递与重试 |
| rocketmq-namesrv | 235.2 MiB | 提供路由发现；需确认 Broker、管理台与其他客户端无使用需求 |
| campus-ollama | 151.9 MiB | 项目配置中的嵌入模型服务，其他模型调用也可能受影响 |
| campus-qdrant | 89.6 MiB | 向量检索与写入，和 Ollama 同属 AI 业务依赖 |

检查 Compose 项目及依赖标签、自动删除标识、网络和分时连接快照。AutoRemove 为真时禁止停止。有活动连接时先确认来源。短时无连接不能排除离线项目和定时任务。每次停止前确认所选容器无人使用并获得授权。保持开发 MySQL、Redis、Nginx 运行。

仅恢复本次实际暂停且此前处于运行状态的容器。若暂停 MQ 全组，先启动 NameServer，检查 9876 及服务就绪后启动 Broker，确认注册完成后启动 Dashboard。下列命令供按需选用。

```bash
docker start rocketmq-namesrv
docker start rocketmq-broker
docker start rocketmq-dashboard
docker start campus-ollama
docker start campus-qdrant
docker ps --format 'table {{.Names}}\t{{.Status}}\t{{.Ports}}'
free -m
```

### 先前控制台快照和只读检查

用户提供的客机控制台记录显示 2 vCPU、内存 3.8 GiB、可用 1.5 GiB、Swap 使用 0、根分区可用 40 GiB。现有 8 个容器均在运行，开发 mysql:8.0 与 redis:7.2 标记 healthy，RocketMQ 5.3.2 Broker 和 NameServer 在运行。客机监听清单没有 3307、6380。Windows 复查 8088、13307、16380 未占用。上述结果只描述采样时刻。

Windows SSH 握手与 Git OpenSSH 获取的 ED25519 公钥均匹配控制台指纹。专用信任文件在 %LOCALAPPDATA%\CampusRunner\Performance\known_hosts。严格校验通过，runner 非交互账号认证失败，未取得远程会话。10:37:32 的 Windows 可用内存为 1,008 MiB。两个容器合计上限 1,216 MiB，按客机约 1.5 GiB 可用估算，仅余约 320 MiB 缓冲。当时未创建容器、卷或网络，未启动后端和真实 HTTP 测试。[只读复核结果](../../logs/performance/phase7/readiness-20261214-103730-558.json)

先保存工作并释放 Windows 非必要应用占用。建议宿主机可用至少 2,048 MiB，优先留出 3 GiB。客机需重新确认 MemAvailable 至少 1,792 MiB。若持续不足，建议后续维护窗口把虚拟机内存调整至 6 GiB，提前给 Windows 留足额外 2 GiB。涉及虚拟机关机或开发服务中断的操作需要单独安排。当前授权要求保护开发容器。

在后端目录的交互式 PowerShell 运行以下命令。SSH 需要密码时仅在本机终端输入。脚本会重新核对主机指纹、账号、客机名、两端内存、Docker 存储、端口及新建资源命名冲突，输出不含凭据的 JSON。交互密码只用于该次连接，后续自动化仍需可复用的安全登录方式。ready=true 仅表示本次创建前检查通过。

```powershell
.\scripts\performance\Test-PerformanceReadiness.ps1 -Interactive
```

## Phase 7.2 HTTP05 离线准备

[双跑腿员计划](../../performance/jmeter/HTTP05-smoke.jmx) 使用两个线程、同一待接单订单、两个不同跑腿员 ID、Token 和 requestId。启动器在实例及夹具校验通过后，向 JMeter 子进程注入 CAMPUS_PERF_READY、CAMPUS_PERF_ORDER_ID、CAMPUS_PERF_OWNER_ID，以及以 CAMPUS_PERF_RUNNER_A 或 CAMPUS_PERF_RUNNER_B 开头的 _ID、_TOKEN、_REQUEST 变量。运行时应关闭请求头、请求体和响应体持久化。

两个请求通过 5 秒有界同步点发起。成功要求返回本人和目标订单，订单、支付、资金状态为 2/1/1。正常拒绝要求 HTTP 200、success=false、业务码 10001 且消息精确匹配“订单已被其他跑腿员接走”或“订单已被接走或状态已发生变化”。[JTL 判定脚本](../../scripts/performance/Test-AcceptSamples.ps1) 要求两条样本恰好一胜一拒，身份各一次。[独立 SQL](../../scripts/performance/Verify-Http05.sql) 要求在专用连接上绑定订单、发布者、两名跑腿员、本次胜者请求号和两人抢单前计数。必须返回恰好一行、订单和胜者匹配、全部断言为 1。实测结果见下方。

## 创建前只读检查记录

从后端根目录在 PowerShell 运行。主机脚本检查 VMware 返回的 IP 与预期地址，再对指定端口做 TCP 握手。JMeter 版本探针使用独立临时日志。

```powershell
.\scripts\performance\Inspect-Host.ps1
Get-Content -Raw .\scripts\performance\Inspect-Guest.sh | Set-Clipboard
```

在 Linux 虚拟机终端先输入下行并回车，然后粘贴上面复制的脚本，最后另起一行输入 GUEST 并回车。若已能访问项目文件，直接在客机的后端根目录执行 `bash scripts/performance/Inspect-Guest.sh` 即可。

```bash
bash <<'GUEST'
```

回传当前用户名、主机公钥指纹、CPU、内存、磁盘、监听端口和 Docker 摘要。允许隐去不相关的镜像或容器名称。脚本只读取静态信息与一次资源快照，未读取环境变量、凭据或容器完整配置。Docker 权限不足时保留错误信息。Windows OpenSSH 严格校验发现本机最初尚无该主机的已知公钥，需通过客机控制台核对指纹，后续登录可使用用户已有的受信任 SSH 会话或单独授权的密钥。

| 项目 | 已确认的结果 |
|---|---|
| 宿主机 | Windows 11 家庭版，i9-14900HX，24 核 32 线程。可见 16,108 MiB 内存，早期采样约 1 GiB 可用，10:04:38 采样为 2,520 MiB。C、D 盘空闲 13.83、326.65 GiB |
| 工具 | JDK 21.0.10 位于 D:\Develop\Environments\jdk21，Maven 3.9.15 位于 D:\Develop\Environments\apache-maven-3.9.15。JMeter 5.6.3 位于 D:\Softwares\apache-jmeter-5.6.3，CLI 已运行，使用绝对路径 |
| 虚拟机 | VMware NAT，VMX 配置 2 vCPU、4096 MiB，VMware Tools 返回 192.168.89.128。22、3306、6379、9876、10911 可连接，3307、6380 超时。宿主机所查端口中仅 3306 在监听，8088 可作候选 |
| 创建前待核验 | 客机实际可用内存、Docker 镜像和映射、卷与网络重名、数据库及 MQ 运行状态、数据库会话隔离级别。端口通只能证明 TCP 握手成功 |

[主机原始采样](../../logs/performance/phase7/host-20261214-100438.json) · [启动保护 JTL](../../logs/performance/phase7/guard-20261214-100550.jtl) · [JMeter 日志](../../logs/performance/phase7/guard-20261214-100550.log)

## 已有配置与启动风险

- [基础配置](../../src/main/resources/application.yml) 的默认 Profile 为 dev、默认端口 8080，MQ 默认指向虚拟机 9876。local 指向虚拟机开发 MySQL 3306 与 Redis 6379，开启 Flyway、SQL 控制台输出和 debug 日志。performance 必须独立启动，禁止把凭据、敏感 SQL 参数、请求头、完整登录响应或个人数据写入日志。当前结构快照 SHA-256 与第一阶段一致，含 DROP TABLE。初始化须沿用已核验的纯建表提取规则，在新实例的空白专库执行，禁用历史迁移重放。
- [POM](../../pom.xml) 含 Spring Boot 3.5.14、Actuator、Micrometer Prometheus 和 Sa-Token Redis。Boot 本地依赖管理版本为 Tomcat 10.1.54、HikariCP 6.3.3、Micrometer 1.15.11。项目未显式覆盖的 Boot 元数据默认值为 Tomcat 最大线程 200、最少空闲 10、最大连接 8192、accept-count 100，Spring JMX 和 Tomcat MBean 注册默认关闭。local 的 Hikari 最大 20、最少空闲 5、获取连接超时 30 秒。JDK 空启动探针为 G1，初始堆约 252 MiB、最大约 4027 MiB。以上为原有配置或默认值。
- performance 仅在回环地址开放 health 和 prometheus，采集 /actuator/health 与 /actuator/prometheus。启动后核对 HTTP 计时器、Tomcat busy/current、Hikari active/idle/pending、堆与 GC，必要的 Tomcat MBean 注册只在 performance 启用。用同一时间窗关联宿主机、后端与 JMeter 进程 CPU/内存、VM 及 docker stats、MySQL 语句计数与锁等待差值、Redis INFO 和客户端延迟。统计时剔除监控与夹具请求。
- [派单消费者](../../src/main/java/com/campus/runner/modules/dispatch/mq/DispatchAutoConsumer.java) 与 ETA 消费者直接注册监听器，[延迟消息适配器](../../src/main/java/com/campus/runner/modules/timeout/mq/RocketMqDelayMessagePublisher.java) 注入 RocketMQTemplate。单独关闭超时开关无法证明全应用脱离 Broker。采用测试源集内的独立启动入口隔离 MQ 自动配置、监听器、真实发送适配器、发布扫描和非交易定时任务，保留本地 Outbox 和任务事务。若依赖注入需要发送替身，意外调用直接报告失败，禁止伪造已发送。A0 只测同步 HTTP 业务与本地落库，不覆盖异步处理能力、真实 Broker 或其背景负载。

## 已授权的冒烟资源与隔离方案

1. 先核验客机 MemAvailable、交换压力、Docker 根目录空间和端口，以及现有数据库、Redis 与 MQ 的资源占用。建议冒烟前客机至少有 1.75 GiB 可用内存、Docker 目录至少 5 GiB 可用，宿主机至少有 2 GiB 可用。若不足，先报告实测差额，再决定资源调整。2 vCPU 与 4 GiB 需要与开发容器共享，当前预算只用于冒烟。
2. 采用 Docker CLI 和独立标签、网络 campus_perf_net、两个命名卷，MySQL 上限 0.75 CPU / 1 GiB，Redis 上限 0.25 CPU / 192 MiB，Redis 数据上限 96 MiB，采用 noeviction。优先使用已安装且版本匹配的镜像，记录镜像内容 ID。任何重名的容器、卷或网络需核验专属标记，未知资源直接停止操作。日常停止按名称、专属标签、网络和卷定位。
3. 仅在客机回环映射 3307 和 6380，经已核验 SSH 从 Windows 127.0.0.1:13307、16380 转发，避免与本机旧测试实例的 3307 混用。转发也是计时路径的一部分，需记录其 CPU 成本。独立库 campus_runner_perf，初始化账号和应用最小权限账号分开，Redis 使用独立 ACL 身份和随机标记。密码使用本地保护文件或进程环境，排除 Git 和命令行明文。
4. 每次启动前检查 Windows 端口、转发进程、容器标签、卷名、MySQL server_uuid、DATABASE()、CURRENT_USER()、@@port、@@SESSION.transaction_isolation、唯一索引与 Redis 实例标记。记录容器内端口和外层端口映射。校验 RR 与预期一致，任何缺失或串库均阻止启动。应用只监听 127.0.0.1:8088，建议后端 -Xms256m -Xmx768m、JMeter -Xms64m -Xmx256m，保留项目 local 的 Hikari 20/5 和 Tomcat 默认值。启动后核验实际参数，按 PID、命令行和启动时间识别本次后端。
5. 复用 OrderFixture 的类别、地点、报价和跑腿员资料构造规则。使用专用微信 code 换取对应的合成 openid，走原 AppAuthController、AppAuthServiceImpl、Sa-Token 和独立 Redis。dev 的 MockWxLoginClient 固定返回同一 openid，local/prod 的 WechatWxLoginClient 调用外部微信，均不直接套用。只在 performance 测试源集中提供受控的 code2Session 替身。每个合成用户独立登录，按 userId 核验，避免原夹具的线程内模拟登录。令牌仅在本次受控进程使用。

## HTTP 合约与单请求验收

URL 前缀为 `http://127.0.0.1:8088/app-api/v1`。登录请求使用 JSON，后续请求通过 `Authorization: Bearer <该用户的令牌>` 认证。检查真实 HTTP 状态与 `Result` 的 code、success、data，失败按业务码、消息与数据库终态分类。成功包装含 code=200、success=true、message、data、traceId。

| 操作 | 方法与相对路径 | 参数及必要断言 |
|---|---|---|
| 登录 | POST /auth/wx-login | JSON 必填 code，可选 nickname、avatarUrl。读取 data.token、data.userId，校验用户相互独立 |
| HTTP01 订单详情 | GET /orders/{orderId} | 发布者读取自己的新订单。校验 orderId、userId、orderStatus/payStatus/fundStatus 为 0/0/0 和空 runnerId |
| HTTP02 待接单大厅 | GET /runner/order-hall?pageNo=1&pageSize=10 | 有效且允许接单的认证跑腿员，同校区、已支付、资金冻结、待接单且非本人发布。可筛 categoryId、pickupLocationId、deliveryLocationId、beginTime、endTime。pageSize 上限 100 |
| HTTP03/04 创建 | POST /orders | 使用下方模板，各 ID 从同一用户的夹具和有效报价读取。独立请求用独立报价；重放复用整份请求体 |
| 模拟支付 | POST /orders/{orderId}/mock-pay | JSON 仅需 requestId，订单所有者调用，查一笔成功支付和一条冻结资金 |
| HTTP05/06 抢单 | POST /runner/orders/{orderId}/accept | JSON 仅需 requestId，长度 8–64。核对 runnerId 为用户主键。热点轮一单一赢家，独立订单轮每人一张新单 |
| HTTP07 混合 | 组合上述入口 | 新订单依次建单、支付、接单，分别标记查询、业务拒绝、系统异常与提交成功数 |

建单模板中的变量在发包前必须替换，ID 使用数值类型。

```json
{
  "requestId": "${requestId}",
  "categoryId": ${categoryId},
  "priceQuoteId": ${priceQuoteId},
  "pickupLocationId": ${pickupLocationId},
  "pickupAddressDetail": "Pickup building",
  "deliveryLocationId": ${deliveryLocationId},
  "deliveryAddressDetail": "Test building",
  "contactName": "Fixture",
  "contactPhone": "13800000000",
  "itemDescription": "Test parcel"
}
```

[认证拦截器](../../src/main/java/com/campus/runner/config/SaTokenConfig.java) · [登录](../../src/main/java/com/campus/runner/modules/auth/controller/app/AppAuthController.java) · [订单](../../src/main/java/com/campus/runner/modules/order/controller/AppOrderController.java) · [大厅](../../src/main/java/com/campus/runner/modules/order/controller/AppRunnerOrderHallController.java) · [接单](../../src/main/java/com/campus/runner/modules/order/controller/AppRunnerOrderController.java)

首轮先串行准备合法身份、报价和待支付订单，单独核验写入副作用，再由 [HTTP01 JMX](../../performance/jmeter/HTTP01-smoke.jmx) 发起一次真实 GET。后续单次支付、大厅、接单各自独立核验。独立 mysql 客户端按订单号及业务键复核报价、成功快照、订单与资金归属、日志、跑腿员统计、ETA 和超时事件。A0 保留 FOR SHARE、FORCE INDEX、Version 与多状态条件更新。

早期仅运行了缺失凭证时的保护路径，JMeter CLI 载入成功，唯一一条失败记录为本地输入检查，HTTP01 样本数为 0。正式运行需先由启动器完成实例身份与夹具核验，再向子进程传入环境标记、测试身份和订单 ID。通过条件是恰好一条 HTTP01 样本、业务断言成功和独立 SQL 一致。单样本无法给出容量或可靠分位数。正式并发档位、预热、停压条件及高负载执行另行确认。


