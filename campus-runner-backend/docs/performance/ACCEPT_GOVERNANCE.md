# 校园跑跑 · 抢单准入预审与故障契约

最终收尾沿用以下架构。试点值以 [受控配置](../../scripts/performance/accept-pilot.yml) 和 [手册](ACCEPT_RUNBOOK.md) 为准，未修改运行环境。

## 交易准入的有界等待 · 2026-12-16

快速失败的代价在不同订单上最明显。旧试验 100 名跑腿员各抢独立订单，8 个许可被首批占用，另外 92 次在事务前直接拒绝。即使补发一次，仍剩 38 张订单。B1 仅在持有订单资格后给独立交易留出等待机会。历史结果见 [原报告](ACCEPT_RESULTS.md)，配置以 [操作手册](ACCEPT_RUNBOOK.md) 为准。

**试点决策**　[实测](ACCEPT_RESULTS.md)支持保留 8 执行、92 等待、8000 ms。独立百单三轮均有 92 人等候，276 次等待中 30 次实际超过 5 秒，最长约 5.70 秒，完整 HTTP 最大值 6.924 秒。没有必要增加交易许可。按首批同时到达且尚无交易完成估算，32、64 等待位只能同时容纳 40、72 个持锁请求。实际完成数还与抵达顺序和释放速度有关。因资源保护没有执行两档 HTTP 对照，也未完成相同背景的 B0 复测。当前选择有容量和时延依据，未验证为全局最优。

**面试追问**　为什么不把交易许可直接提高到 100？8 笔交易并行时，排队者占用 Servlet 线程和订单资格，但不在接单事务中等待连接。混合独立百单的 Tomcat 忙线程采样峰值 104，Hikari 活跃峰值 10、等待峰值 0。提高执行并发会让更多请求直接争用同一个 20 连接池。同单则由 RLock 先淘汰竞争者，三轮 300 次 HTTP 仅开启 3 次接单事务。锁过期后仍以 MySQL 条件更新及事务结果为准。若用户等待过久，先看真实成交延迟、等待时间和普通业务延迟，不能只看拒绝很快的整体 P95。

### 从 HTTP 到提交

1. [AcceptTraffic](../../src/main/java/com/campus/runner/modules/order/admission/AcceptTraffic.java) 的 MVC 拦截器统计整个请求，包含认证、排队、事务和响应处理。Sa-Token 和 LoginUserContext 绑定身份，Controller 验证参数。用户规则在门面执行，单用户 2 次/秒。入口参数为 150 QPS、128 在途，orderId 参数限流关闭。所有阈值按单 JVM 计算。
2. [AcceptAdmission](../../src/main/java/com/campus/runner/modules/order/admission/AcceptAdmission.java) 拒绝已有活动事务的调用。订单级 RLock 仍为零等待、固定 30 秒租约、每次尝试独立 owner。未获同单锁即返回竞争中，不申请交易许可或等待位。锁竞争成功也不代表下单者具备接单权限。
3. B0 用原有的非公平立即获取。B1 用公平执行信号量的 `tryAcquire(0, MILLISECONDS)`，让已排队者优先。无空位时才非阻塞申请第二个信号量的等待名额，满则拒绝。有名额才做一次定时等待。公平性针对 JDK 信号量的入队次序，不能保证按 HTTP 发起时间严格排序。
4. 离开等待时在 finally 归还名额。拿到许可的等待者在事务前复核 `isHeldByThreadAsync(owner)` 和本次尝试耗时。竞争 Redis 两次探测分别计入熔断，排队本身不计为 Redis 慢调用。验证失败关闭入口，禁止放流至数据库。校验后仍可能发生停顿或过期，MySQL 继续裁决。
5. Controller 提供的回调通过 [AppRunnerOrderServiceImpl.acceptOrder](../../src/main/java/com/campus/runner/modules/order/service/impl/AppRunnerOrderServiceImpl.java) 的独立 Spring 代理开启事务。此时才借交易连接并校验资格。MANDATORY 幂等、摘要、共享锁定读、唯一索引提示、订单 Version 及多状态条件、资金、接单日志、统计、推荐和 Outbox 全部沿用原逻辑。事务返回或抛出后只归还已取得的执行许可。最外层始终按原 owner 解锁，中断时暂存并恢复标记。已提交的交易不会因释放失败改成失败。
6. 同步 Servlet 等待占用工作线程。8 执行加 92 等待只是准入上界。128 在途与 Tomcat 200、Hikari 20 均不构成硬分区，入站解析、鉴权、后台任务和其他业务仍共享资源。接单资格在事务内检查，合法登录但无资格的用户仍可短暂占位，保留用户流控。

### 边界与观测

|情况|结果和处理|
|---|---|
|等待位已满 / 等待超时 / 中断|48007 / 48008 / 48009，均未开始交易，不写幂等终态。先刷新，客户端不自动补发。|
|同单竞争或排队后资格失效|48001，禁止推断其他人已成交。依赖异常或熔断为 48004。认证或缓存 Redis 连接失败仍为 48006。|
|频率过高 / 入口在途过高 / B0 无许可|48002 / 48003 / 48003。计数按 reason 区分。|
|交易前订单已改变|真实业务校验拒绝，事务回滚。重复成功键重放原快照，摘要冲突拒绝。|
|应用停机、连接断开或 48005|同步 Servlet 无法可靠感知客户端离线。数据库可能已提交。先查归属和状态，原身份、原参数、原 requestId 核对快照。重新 POST 未提交的键仍可能执行交易。无服务端自动重试。|
|释放超时或旧 owner 已失效|按 owner 释放，失败记 accept.unlock.failed，依靠有限 TTL 回收，不使用强制删除。|

小程序 utils/request.js 超时 10 秒，管理员 Vue 的 REQUEST_TIMEOUT 为 60 秒，JMeter 连接及响应超时为 3 和 12 秒。虚拟机 Nginx 有效配置未检出显式 proxy_read_timeout 等覆盖，实验直连 8088。同步 Controller 未设置整笔交易硬超时，Hikari 借连接及 Redis 命令有独立预算。按旧样本首批平均 583 ms 粗估，百单末批约等 12 × 583 ms。3 秒或 5 秒可能截断尾部，10 秒会用尽小程序预算，因此试点采用 8 秒。8 秒加三次 600 ms 网络预算已达 9.8 秒，尚未计入认证、交易及响应，不能保证所有请求 10 秒内完成。30 秒租约也不能覆盖无界数据库停顿。

Prometheus 观察 accept_queue_depth、accept_queue_wait_seconds_count / sum、accept_permits_available 和 accept_blocked_total。等待计时器仅含进入等待的请求，逐请求耗时来自性能 Profile 的 DEBUG 日志，使用订单号对应批次。深度在占到名额时读取，可能错过极短瞬时峰值。采样线程数也仅是观测值。生产不开明细日志。

## 历史收尾复核（快速失败 B0）

|调用位置|职责和故障范围|
|---|---|
|AcceptTraffic.preHandle / afterCompletion|固定入口资源，先拒绝过载，再由 SaTokenConfig、LoginUserContextInterceptor 认证并绑定身份。参数流控另在门面执行。|
|AppRunnerOrderController.acceptOrder → AcceptAdmission.execute / compete|拦截器放行后按用户控制，非阻塞尝试同单锁，然后申请 Semaphore。竞争、忙碌、限流和竞争组件故障均不调用交易。|
|AppRunnerOrderServiceImpl.java 第 303 行和第 349 行|经过 Spring 事务代理，检查真实用户和接单资格、构造摘要，调用 IdempotentService.execute 和 doAcceptOrder，更新订单和资金，写日志与事件。失败整体回滚。|
|IdempotentService.java 第 74、98 行|新执行写成功快照，重复走共享锁定读。IdempotentRecordMapper.markSuccess 仍使用指定唯一索引。|
|AppRunnerOrderServiceImpl.java 第 608 行|仅开启批处理时走 DispatchRecommendationLifecycleServiceImpl.afterRunnerAcceptedBatch。MANDATORY 强制参与已有交易，不能自行提交。|
|AcceptAdmission.release / AdmissionConfiguration.acceptLimits|交易代理退出才归还许可、释放锁。解锁失败不改写成功结果。仅受保护的接单 Handler 直接抛出 RedisConnectionFailureException 时按 48006 映射，其余请求沿用原异常处理。|

**推荐范围。** 按订单查推荐行。胜者沿用原根据推荐主键与未删除条件更新为已接单的语义，包括曾忽略推荐后从大厅主动接单。该分支原本就不要求旧状态为有效，不能将“保护并发修改”泛化到胜者所有历史状态。非胜者只对原来有效或已点击者发起分组 UPDATE，还在 SQL 内复核订单、ID、未删除、状态，避免覆盖期间变成已忽略的记录。每条写入递增版本。权限仍在入口和业务 Service 检查，推荐命中不产生接单资格。

**缓存窗口。** AppDispatchServiceImpl.normalizeRecommendationQuery 对无效 limit 默认 10，上限 50。DispatchCacheService.evictRecommendationPages 只删除本单关联用户的 1–50 档推荐列表，分批限制命令大小，同一用户其他订单的列表可能同时失效并重建。订单候选缓存与派单锁按原逻辑清理。缓存删除中途失败时异常向外传播，已删除的部分不能被 MySQL 回滚。缓存未命中会回源，提交前回填的旧推荐可能暂时可见，默认 TTL 60 秒，刷新可绕过列表缓存。仍由 MySQL 拒绝已成交订单。没有把缓存和数据库描述为原子提交，也未增加后台修复任务。

**客户端。** 本次未改动客户端。小程序 services/runner-order.js 的 acceptOrder 由 runner-order-hall 推荐与大厅两个入口调用，ensureAcceptRequestId 在当前页面按订单保留原键，成功后清理，异常后刷新。页面销毁、主动取消或切换订单不能保证原键还在。Vue 管理端未检出该接单 POST。当前 UI 继续人工重试，以下只在受控 HTTP 客户端验证。

1. 同一次操作只允许原身份、订单、参数及 requestId 重试至多一次。仅 48001 / 48003 可候选，竞争中优先刷新，已经成交直接停止。单次尝试加入 1100–3100 ms 均匀随机延迟，遵守单用户 2 次/秒。多页面共享同一身份仍可能触发用户流控。
2. 10001 已被其他人接走、校验错误、权限拒绝、48002、48004、48006 不做自动补发。HTTP 超时或 48005 进入待确认，不猜测失败，不更换请求号。先查询我的接单和业务状态，已归属本人可手动原键获取持久化结果，明确他人成交立即结束。暂时无法确认时保留原键等待用户确认，不在后台循环。没有新增只读快照接口，原键 POST 对未提交请求仍可能执行交易。
3. 只计新增真实归属。受控客户端的第一次 JMeter 批次结束后先独立核验，再由 Python 并发客户端使用同一批会话和请求键模拟抖动。总时间包含首批尾部、JMeter 退出、独立核验和第二次 HTTP 的开销。不能外推小程序端到端耗时。

## 实施前核对

2026-12-15。只治理 POST /app-api/v1/runner/orders/{orderId}/accept。现有 Nginx 不在 Windows 本机 HTTP 压测链路，暂不改开发代理。真实部署可在入口按路径设连接保护，保留客户端 IP 和登录头，并单独统计代理拒绝。

SaTokenConfig 注册 SaInterceptor.checkLogin 和 LoginUserContextInterceptor，后者从 StpKit.APP 写入并清理线程身份。AppRunnerOrderController 验证正数订单和 8–64 字符 requestId。AppRunnerOrderServiceImpl.acceptOrder 的 @Transactional 代理开始本地事务，常规 Hikari 数据源此时借连接。getCurrentRunnerContext(true) 查账号、认证、profile 状态及接单开关。getExistingOrder 后按用户、订单、请求构造键，摘要含操作、runnerId、orderId。IdempotentService.execute 要求 MANDATORY，重复走 FOR SHARE 核对作用域和摘要并重放。doAcceptOrder 支持本人已接单换键，其他人已接走则拒绝。条件更新同时要求 Version、待接单、已支付、冻结、未绑定和非本人。资金绑定、接单数、状态日志、ETA Outbox、派单推荐与 FORCE INDEX 成功快照同事务。afterOrderAssigned 还会删除推荐缓存和派单锁，这些外部操作不能被 SQL 回滚。

### 最小改动

* Maven 实树 Spring Boot 3.5.14、Lettuce 6.6.0、Netty 4.1.132、Sa-Token 1.45.0，原无 Redisson 或 Sentinel。使用 [Redisson 3.52.0](https://github.com/redisson/redisson/releases/tag/redisson-3.52.0) 核心客户端与 [Sentinel 1.8.10](https://github.com/alibaba/Sentinel/releases/tag/1.8.10) 核心和参数模块，沿用 Boot 依赖管理。独立 Redis 客户端仅用于抢单，原 Lettuce、模板和会话不替换。参考 [锁与租约](https://redisson.pro/docs/data-and-services/locks-and-synchronizers/)、[参数流控](https://sentinelguard.io/zh-cn/docs/parameter-flow-control.html)、[资源规则](https://sentinelguard.io/zh-cn/docs/basic-api-resource-rule.html)。
* MVC 精确匹配接单 HandlerMethod，先做 Sentinel 固定资源入口 QPS / 在途控制，认证成功后按真实用户、可选订单参数控制。入口拒绝不执行业务，放行绝不能代替认证。独立门面在 Controller 和事务代理之间，按订单非阻塞申请 RLock，再 tryAcquire JVM 许可，代理返回或抛出后 finally 释放。无双重交易队列。开关默认关闭。单 JVM 规则、许可均不会跨实例汇总。多实例总预算需分摊。
* 不新增成交缓存，不单独抢先读库。所有成功重放、同键摘要校验、换键业务分支仍经准入后原事务执行。暂态拒绝不落幂等表。完整资格检查留在原事务，避免每个被拒者提前借连接，代价是认证但无资格的用户可能短暂占位。按身份限频，成功和权限最终均由原业务裁决。DispatchCacheService.tryAcquireDispatchLock 仅供派单，不共用其键和直接删除逻辑。
* 小程序 runner-order-hall 两个入口通过 ensureAcceptRequestId 调用，成功才走接单成功 UI。Vue 管理端未发现该 POST 的调用。保持 HTTP 200 与 Result 结构，新增可区分业务码，不自动重试。有限重试实验只在受控客户端进行。

### 故障与验收矩阵

|故障或场景|预期处理|核验|
|---|---|---|
|同单、多单、过载|锁忙返回竞争中，B0 许可不足快速返回，B1 按等待预算准入，流控单独计数|独立 SQL 查每单最多一名胜者，正常单热点恰好一人，报告拒绝分布|
|进程消失、长暂停、解锁失败|固定有限租约，每次独立 owner，旧 owner 不删新锁，已提交结果不改判|过期重获、错误 owner 解锁、提交后故障和恢复|
|Redis 超时、返回未知、断连|不直通数据库，显式竞争组件不可用，有限租约回收，Sentinel 熔断；认证存储故障单独识别|超时、重启、恢复及事务计数|
|回滚、提交状态未知|退出代理后释放资源，未知不猜测提交，恢复后同键重新进入受保护的原幂等路径，不自动重试|注入、快照与回滚复核|
|重放、冲突、恶意占位|真实用户、固定资源参数、原事务资格和摘要检查|同键、换键、异用户、无资格、超频|
|后台任务与正常业务争用|Semaphore 只限制抢单事务，无法硬隔离连接|查询与支付哨兵，Hikari、锁等待、事务计数与 SQL 对齐|
|客户端风暴|竞争中、已成交、过载分开，同键有限退避加抖动|统计首次请求和后续尝试，保护拒绝不得算成功|

A0 全关，A1 仅订单锁，A2 入口和许可，A3 全开。先核对同一逻辑快照、Hikari 20、Tomcat 200、SSH 及容器配额。保留 7.4 的停止边界和原始错误。只在百人指标和资源允许时扩展，不把线程数、累计请求当作瞬时并发。

## 落地方案和试点配置

[实验数据和限制](ACCEPT_RESULTS.md) · [复现手册](ACCEPT_RUNBOOK.md)

下列为单实例小流量候选值，未写入开发环境。配置后重启生效。默认 lock、sentinel、semaphore、batch-recommendations 均关闭，AdmissionProperties 的初始 qps 和 inflight 是 100 和 64。若要退回 A0 同时关闭四项。启用前确认单机 Redis 地址、端口、DB、凭据、ACL 对锁命令的支持，配置走现有 Spring RedisProperties。禁止让多个环境共用同一 Redis DB。当前不支持通过 URL、Cluster、Sentinel 哨兵或 TLS bundle 启动锁客户端。

```yaml
campus:
  accept:
    sentinel: true
    qps: 150
    inflight: 128
    user-rate: 2
    order-rate: 0
    breaker: true
    slow-ms: 300
    lock: true
    timeout-ms: 600
    lease-ms: 30000
    semaphore: true
    permits: 8
    batch-recommendations: true
```

* AcceptTraffic 在 MVC 顺序 -100 统计 campus.accept.http，afterCompletion 收尾。它只能保护命中 Controller 的请求，无法保护更早的网络连接和请求解析。campus.accept.actor 用用户 ID 和订单 ID 两个固定参数位置，0 关闭对应规则。Sentinel 统计按 JVM 管理，限制值是流控规则，不能代替精确控制进入交易的 Semaphore。
* AcceptAdmission.execute 在拿连接前调用 compete。campus.accept.lock 在 B0 覆盖申请锁的调用，在 B1 另覆盖持有者复核，5 秒至少 10 次后评估异常比例 50% 和慢调用比例 70%，熔断窗口 3 秒。锁忙是正常竞争。熔断不覆盖登录存储、推荐缓存或释放操作。未给现有 Lettuce 增加全局超时或重试。Redisson 启动时 Redis 故障可能阻止整个应用启动，启动前需健康检查。
* Redisson 使用独立客户端，连接池 2–12、订阅池 1–2、工作和 Netty 线程各 2，命令内部重试次数 0。campus:accept:v1:{orderId} 按单隔离。tryLockAsync 的等待参数为 0，调用方仍需等一次有界网络结果。显式 30 秒租约，无自动续租。owner 为客户端身份和每次尝试的递增序号，防止线程复用导致意外重入。unlockAsync 依靠 owner 校验，禁止直接 DEL。失联时可能有迟到加锁或暂时未释放的锁，靠 TTL 回收，期间可返回竞争中。租约期满后原事务仍可能在执行，MySQL 条件更新继续裁决。该设计不提供绝对互斥或栅栏令牌。
* 旧版 B0 非阻塞 tryAcquire 失败立即进入释放锁的 finally。B1 等待规则见顶部。只有成功取得许可才在事务代理退出后归还。共有 20 个连接且抢单至多并行 8 笔，其他入口仍可竞争全部连接。禁止从已开始的事务中调用受保护门面。直接在其他 Service 调用原 Service 不受 HTTP 门面限流。
* 48001 竞争中，48002 请求过频，48003 在途或交易许可耗尽，48004 竞争 Redis 调用失败或熔断，48005 事务结果待确认，48006 已启用准入的接单接口发生 Spring Redis 连接失败。48006 可能来自会话或业务缓存，不代表所有 Redis 异常都可精确定位。原 10001 必须结合消息才能判断已接走。成功响应仍由原 Controller 包装。临时拒绝无幂等快照。
* 对 TransactionSystemException 返回待确认。其他异常保留原异常处理。由用户核对订单或恢复后使用原键再次通过同样的准入和幂等流程。没有自动重试或旁路查库。网络超时也可能已提交。客户端应保留原键和参数、限制次数并加退避抖动。现有小程序未增加重试风暴。身份认证后仍需由数据库验证资格，未新增权限缓存。
* 监控 accept.blocked 按 reason 区分流控、锁忙、许可、熔断和异常，accept.permits.available、accept.unlock.failed、accept.transaction.unknown 和 accept.session.or.cache.unavailable 配合 Hikari 借连接、SQL 和实际胜者延迟告警。不要添加用户或订单 ID 标签。生产建议先看误拒、资格占用、异常和混合负载，再调额度。若 Redis 抖动，保留入口和许可保护，不可直接全量放入 MySQL。
