# 抢单保护实验操作手册

## 有界等待复现与回滚

保留原 [B0 快速失败](../../scripts/performance/accept-fast.yml)，[B1 试点](../../scripts/performance/accept-pilot.yml) 使用 8 执行、92 等待、8000 ms。新配置必须成对提供 max-waiters 和 wait-ms，均为 0 恢复 B0。更换覆盖文件时撤销旧文件和环境变量，避免遗留配置。A0 关闭保护和批处理，会恢复热点无效事务和排队风险。不要在流量高峰切换。以上文件均需明确加载并重启。

### 测试顺序

在后端根目录用 PowerShell 7。先确认 Windows 可用内存至少 2048 MiB，建议超过 3 GiB。独立 MySQL 3307 的启动脚本会校验 UUID、端口、目录和监听地址。仅首次准备取消权限时执行 CancelAccess。IDEA 使用原 test 配置运行 AdmissionQueueTest 和 WaitingAdmissionDatabaseTest，真实 Redis IT 必须用独立脚本控制。

```powershell
$ErrorActionPreference = 'Stop'
$dir = "logs/performance/queue/regression-$(Get-Date -Format yyyyMMddHHmmss)"
& ./scripts/testing/TestMySQL.ps1 Start
try {
  & ./scripts/testing/TestMySQL.ps1 Identity
  & ./scripts/testing/TestMySQL.ps1 CancelAccess
} finally { & ./scripts/testing/TestMySQL.ps1 Stop }
pwsh -NoProfile -File scripts/testing/Test-AcceptDeadlock.ps1 -Batch regression -OutputDirectory $dir
if ($LASTEXITCODE) { throw '检查首次 Maven 失败报告' }
```

按下方原手册先核验 SSH、开发服务依赖及虚拟机资源。早期组仅暂停 Dashboard。复现本次 B1 要按下文检查三项开发服务，保留 Broker 和 NameServer。虚拟机启动前至少 1792 MiB 可用，确保独立端口空闲。真实 Redis 故障组使用原隔离容器，禁止与 HTTP 实验同时运行。独立容器只停止不删除。

```powershell
& ./scripts/performance/Invoke-Guest.ps1 start
try {
  & ./scripts/performance/Test-AdmissionRedis.ps1
} finally { & ./scripts/performance/Invoke-Guest.ps1 stop }
```

### B1 与 B0 队列实验

在同一台虚拟机上记录容器 ID、原始运行状态、端口、连接、计划任务与业务使用情况。确认有停用权限且无其他项目依赖，才临时停止原本运行的 rocketmq-dashboard、campus-ollama、campus-qdrant。不能仅凭没有 TCP 连接推断没有使用方。保留开发 MySQL、Redis、Nginx、Broker 和 NameServer。不改变 Swap，不停用安全检查。

```powershell
. ./scripts/performance/Invoke-Guest.ps1
ssh.exe @sshOptions $guest 'hostname; docker ps -a; free -m; cat /proc/pressure/memory; grep ^pswp /proc/vmstat; ss -tn'
# 在虚拟机终端分别使用 docker inspect 核实名称、ID、重启策略和依赖
# 仅对上面已核准的运行中容器逐个执行 docker stop --time 60 <已核对的ID>
```

复查 Windows 至少 2048 MiB、虚拟机至少 1792 MiB 可用，Docker 存储余量至少 5 GiB。启动及每次克隆前要求 Swap 占用不超过 200 MiB，memory PSI some avg10 为 0.00。若未达标，保留记录并停止启动。运行中 observe.py 对 Windows 可用低于 950 MiB、虚拟机低于 800 MiB、PSI 非零、换出页计数较初值增加、Swap 超标或 Redis 驱逐等连续三次异常停止。没有额外启动时限豁免。

队列实验使用独立压测 MySQL、双 SSH 隧道与独立 Redis 卷。首个 B0 已成功创建独立队列 Redis，后续重复使用同一专用容器及卷，禁止清空历史库。首次 -QueueCache start 要求原实验 Redis 已停止，使用同一镜像、ACL、回环端口、CPU 和内存预算。保留旧卷和全部历史 DB。每组复制一份新数据库并校验逻辑快照哈希，选择空 Redis DB。预热与每轮结束后检查 SQL 和资源，不允许并行执行下面的组别。

```powershell
& ./scripts/performance/Invoke-Guest.ps1 start -QueueCache
try {
  foreach ($slots in 92,0,32,64) {
    $ms = if ($slots) { 8000 } else { 0 }
    pwsh -NoProfile -File scripts/performance/Invoke-A0.ps1 -Mode Gov74 -Arm A3 -BatchRecommendations -Suite queue -Permits 8 -Qps 150 -Inflight 128 -MaxWaiters $slots -WaitMs $ms
    if ($LASTEXITCODE) { throw '停止后续组，保留当前 JTL、监控和 aborted-audit.tsv' }
  }
} finally { & ./scripts/performance/Invoke-Guest.ps1 stop -QueueCache }
# 下列操作离线复算已归档的本次结果。复算新实验时替换为实际的 Evidence 目录名。
$base = 'logs/performance/queue'
$runs = @('A3-queue-20261216-155216-486','A3-queue-20261216-180142-356')
python -B scripts/performance/report_queue.py $base "$base/summary-$(Get-Date -Format yyyyMMddHHmmss)" @runs
if ($LASTEXITCODE) { throw '核对目录名、JTL、计数和 SQL 核验' }
```

92、0 各计划执行一轮两人预热，然后执行单热点、十单、百单各三轮和控制、热点、十单、百单各一个混合窗口。混合窗口每次预热 5 秒、采样 20 秒，计划 10 RPS 查询和 5 笔支付。32、64 各只做一轮独立百单，观察容量拒绝。全部首发，不补发。等脚本结束并释放 Spring 日志文件句柄后离线汇总。按 run 字段区分中断与完整场次，不能跨不同背景配置直接合并。先看 checks.csv。completed=False 且 audit=True 仅表示中断后核验通过。未生成 samples.jsonl 的启动失败需另记。再看 pooled.csv、rounds.csv、latencies.csv、overlap.csv，结合每轮 plan.json、raw.jtl、start.json、end.json、participants.tsv、verify.tsv、counts.json、verdict.json 及整库七项 SQL 核验。overlap.csv 中 planned_5_to_11s 取混合窗口计划时间 [5,11) 秒，overlap_http 取与首条抢单开始至末条抢单结束有交集的请求。waitOver3s、waitOver5s 是当前配置下的实测耗时计数，不能直接当成改变超时后的失败数。

**停止与恢复**　无论完成或中断，先核对应用、JMeter 与两个 SSH 隧道退出、mysql-before.tsv 与 mysql-after.tsv 的日志开关一致、all-orders.tsv 或 aborted-audit.tsv 七项差异为零。若在克隆前退出，无业务库写入。确认独立容器停止后，在虚拟机终端按原始 ID 和名称再次核实，仅对本次临时停用的实例按 Qdrant、Ollama、Dashboard 顺序执行 `docker start <已复核的ID>`。再次确认开发服务健康及端口，异常时不继续下一组。

```powershell
. ./scripts/performance/Invoke-Guest.ps1
ssh.exe @sshOptions $guest 'docker ps -a; free -m; curl -fsS http://127.0.0.1:6333/readyz; curl -fsS http://127.0.0.1:11434/api/version; curl -fsS http://127.0.0.1:18080/cluster/list.query | grep -q broker-a && echo dashboard-ok'
Get-NetTCPConnection -State Listen | Where-Object LocalPort -in 8088,13307,16380,16382
```

本次停止于 B0 准备阶段。当前参数和证据见 [结果](ACCEPT_RESULTS.md)。本机已编译且源码、依赖和产物一致时，本次命令另传 `-Compiled`。切换源码后应重新编译。

## 试点启动与回滚

仓库新增的 [试点覆盖文件](../../scripts/performance/accept-pilot.yml) 和 [A0 覆盖文件](../../scripts/performance/accept-a0.yml) 位于 scripts 目录，不在默认 classpath 中。未向任何常驻服务下发。AdmissionProperties 中的 lock、sentinel、semaphore 以及 Service 的 batch-recommendations 默认均为 false，单独更新 jar 不会启用保护。原 prod Profile 的 Hikari 默认值为 30，试点外部文件显式钉住 20，Tomcat 工作线程上限 200。与试验环境不同的数据库或线程预算需要另行评估。

**上线前**　在已经配置好数据库、Redis、凭据和访问范围的专用试点部署上使用。先保存旧启动参数，检查命令行、系统属性和环境变量是否覆盖本文件。不得在日常开发实例上直接执行。完整 jar 与 PerformanceApplication 的外部依赖不同，禁止把合成登录适配器用于实际部署。建议先引入少量真实业务流量，确认健康及故障响应。

```powershell
# 仅在独立试点部署的 PowerShell 会话中运行，沿用其现有 Profile 和密钥注入
if (!$env:SPRING_PROFILES_ACTIVE -or !$env:CAMPUS_PILOT_JAR) { throw '未指定已配置的试点 Profile 和 jar' }
$jar = (Resolve-Path -LiteralPath $env:CAMPUS_PILOT_JAR).Path
$pilot = ([uri](Resolve-Path scripts/performance/accept-pilot.yml).Path).AbsoluteUri
$fast = ([uri](Resolve-Path scripts/performance/accept-fast.yml).Path).AbsoluteUri
$a0 = ([uri](Resolve-Path scripts/performance/accept-a0.yml).Path).AbsoluteUri
# 在原启动参数中追加以下配置，已有 additional-location 时保留原列表并将其放在最后
java -jar $jar "--spring.config.additional-location=$pilot"
```

IDEA 在专用 Run Configuration 保留原 Active profiles 和凭据，在 Program arguments 追加 `--spring.config.additional-location=file:///绝对路径/accept-pilot.yml`。启动后在受控管理网络检查 health、Prometheus、Hikari 上限及 accept_permits_available，使用两名合法用户核对接单与竞争响应，确认同键重放和实际 SQL。监控竞争拒绝、繁忙、依赖异常、胜者延迟、支付和查询尾延迟。持续出现 48004、解锁失败或异常归属时暂停引流。不要开放管理端点到公网。

**回滚**　先减少热点流量，等待在途交易结束，按单实例维护窗口停止试点。仅撤销等待时，移除覆盖等待参数的环境变量、命令行配置及试点文件引用，改用 `java -jar $jar "--spring.config.additional-location=$fast"`。确认 8 个执行许可保留、等待参数均为零、争抢第九个许可时返回 48003。B0 在分散订单突发时会再次出现大量未成交。若要撤销全部保护，再改用同目录 accept-a0.yml，保留原部署的其他参数并重新启动。示意命令为 `java -jar $jar "--spring.config.additional-location=$a0"`。确认所有保护均关闭，原有认证、幂等快照和 MySQL 条件判断仍正常。若完全恢复原部署，撤销附加文件并恢复保存的参数，包括原数据库连接预算。A0 会重新暴露热点下无效事务、慢推荐更新和连接排队，不应在高峰无流量保护回切。不要删除 Redis 数据或清除任何历史快照。

## 最终验收复现

依照下方准备步骤检查环境。只在两份空闲的独立 Redis 逻辑库、独立数据库克隆权限、SSH 有效期和内存充足时运行。历史数据不能清空。本次使用两个空槽，若无空槽，应使用另行授权的空白隔离实验环境。脚本不会复用有数据的 DB。以下流程不需要手动启动真实 jar。

```powershell
$lab='logs/performance/closeout'
$stamp=Get-Date -Format yyyyMMdd-HHmmss
pwsh -NoProfile -File scripts/testing/Test-AcceptDeadlock.ps1 -Batch regression -OutputDirectory "$lab/regression-$stamp"
if ($LASTEXITCODE) {throw '回归失败，检查 Maven 日志'}
# 按下文确认 Dashboard 依赖、开发服务状态和端口后，启动已授权的独立实例
pwsh -NoProfile -File scripts/performance/Invoke-Guest.ps1 start
if($LASTEXITCODE){throw '实例检查失败'}
foreach($permits in 8,12){
    pwsh -NoProfile -File scripts/performance/Invoke-A0.ps1 -Mode Gov74 -Arm A3 -Suite closeout -BatchRecommendations -Permits $permits -Qps 150 -Inflight 128 -CommandMs 600 -LeaseMs 30000 -Compiled
    if($LASTEXITCODE){throw '停止后续场次，核对数据库和下方恢复步骤'}
}
python.exe -B scripts/performance/report89.py $lab "$lab/stat-$stamp"
python.exe -B scripts/performance/report_closeout.py $lab "$lab/comparison-$stamp"
```

每组使用 13307 转发 MySQL、16380 转发 Lettuce、16382 单独转发同一隔离 Redis 的锁客户端。两组均为该拓扑。最后仅切断脚本拥有的 16382 隧道，确认 48004、零交易和会话可用，再恢复隧道以原身份原键发出一次请求。12 许可组仅在正式窗口及 SQL 审核全部完成后，才计划提前关闭普通隧道，比较认证存储不可用时不同 Handler 的协议。本轮触发保护，未到达此步骤。按下方手册恢复，额外确认 16382 已关闭。故障组、辅助更新对照和有限重试位于 attempts.json，不并入健康 JTL。

默认回归命令只在首次编译后使用 -Compiled。如果源码或依赖变化，先按下文刷新测试编译和类路径。脚本发生资源中断时检查 aborted-audit.tsv、原始 JTL、截止前样本、实际参与者快照，停止后续批次，不能跳过内存检查。即使发生异常也必须执行恢复段落。后续旧实验命令仅供回溯，不属于本次复现步骤。

### 已完成实验的离线复核

本机 DB14、15 已占用，不要重新启动本批。可在无 SSH、无数据库情况下用以下命令重新核对已归档文件。check_closeout.py 仅检查完整组，report_closeout.py 同时列出部分完成的场景。中断窗口的 raw.jtl 只有表头，postguard-exact.sql 和 postguard-exact.tsv 是该批独立补查证据，不能把缺失响应补成成功。

```powershell
$lab='logs/performance/closeout'
$stamp=Get-Date -Format yyyyMMdd-HHmmss
python.exe -B scripts/performance/report89.py $lab "$lab/review-$stamp"
python.exe -B scripts/performance/report_closeout.py $lab "$lab/summary-$stamp"
python.exe -B scripts/performance/check_closeout.py $lab "$lab/valid-$stamp.csv"
$rows = @(Get-Content "$lab/postguard-exact.tsv")
if ($rows.Count -ne 100 -or @($rows | Where-Object { $_ -notmatch '^\d+\s+\d+\s+[12]\s+\d+\s+\d+(\s+1){13}$' }).Count) {throw '逐单结果异常'}
$rows | Group-Object { ($_ -split '\s+')[2] } | Select-Object Name,Count
```

## 准备

Windows 后端根目录，PowerShell 7、JDK 21、Maven、Python、JMeter 5.6.3、mysql.exe。先读 [7.4 操作手册](BASELINE_GUIDE.md) 核验 SSH、容器 ID、主机内存和空闲端口。沿用独立 MySQL、Redis 和 SSH 指纹，不使用开发实例。压测中不得同时运行本地 Maven 全量测试。日志必须留在被忽略的 logs 目录，禁止共享凭据与整个本地运行目录。

```powershell
$lab='logs/performance/phase89'
$stamp=Get-Date -Format yyyyMMdd-HHmmss-fff
mvn -B -ntp org.apache.maven.plugins:maven-dependency-plugin:3.8.1:tree "-DoutputFile=$lab/deps-$stamp.txt"
mvn -B -ntp "-Dtest=AiOrderSlotResolverTest,AcceptAdmissionTest" test
if($LASTEXITCODE){throw '编译或入口单测失败'}
. ./scripts/performance/Invoke-Guest.ps1
ssh.exe @sshOptions $guest 'free -m; vmstat 1 5; cat /proc/pressure/memory; docker ps -a'
Get-CimInstance Win32_OperatingSystem | Select-Object FreePhysicalMemory
Get-NetTCPConnection -State Listen | Where-Object LocalPort -in 8088,13307,16380,16381
```

确认 Dashboard 只有预期内部连接、已获停用许可、独立容器原本停止后，按 7.4 手册记录并暂时停止 Dashboard，随后用 Invoke-Guest.ps1 start。其他开发服务保持原状。不要关闭主机公钥校验。每组建立新库，逻辑快照指纹必须匹配 7.4；每组另用一个空 Redis DB。单实例的非零 DB 只有 15 个，耗尽后脚本会安全停止，不能通过清空历史数据继续。再次复现优先选一两个必要组，完整矩阵需要另行规划新隔离环境或更多逻辑库。

## 实验顺序

每条命令运行一次。脚本会启动、检查、停止独立后端和隧道。每组结束检查 progress.txt、all-orders.tsv、verdict.json、mysql-after.tsv 后再启动下一组。业务错误、监控失联、内存压力、无可用数据或原环境受影响时停止。向正在运行的结果目录新建空文件 abort 可触发监控停压。切勿在同一台机器同时运行两组。

```powershell
function Invoke-AcceptLab {
    pwsh -NoProfile -File scripts/performance/Invoke-A0.ps1 -Mode Gov74 -Compiled @args
    if ($LASTEXITCODE) { throw '停止，核对原始响应、SQL、资源和超时后提交情况' }
}
# 四个对照，均不启用推荐批处理
Invoke-AcceptLab -Arm A0
Invoke-AcceptLab -Arm A1
Invoke-AcceptLab -Arm A2
Invoke-AcceptLab -Arm A3
# 正式组与容量许可对照
$combined=@('-Arm','A3','-BatchRecommendations','-Qps','150','-Inflight','128')
Invoke-AcceptLab @combined -Suite final
Invoke-AcceptLab @combined -Suite tune -Permits 4
Invoke-AcceptLab @combined -Suite tune -Permits 12
Invoke-AcceptLab @combined -Suite mix
# 仅在百人、混合负载和资源检查全部合格后考虑以下命令，本轮未升档
# Invoke-AcceptLab -Arm A3 -BatchRecommendations -Suite extend -MaxClients 1000 -Qps 100 -Inflight 64
```

历史 A1 在首次运行时以 11 秒为停止线，百人出现超时后未重跑。现在 hot 套件各组统一到 8 秒即停止继续加压。A0 至多到 50 人。final 在 10/50/100 人单热点、20 人分散、100 人十单、100 人百单各执行 3 轮。最后一次百单允许未成交请求在独立批次保持原键、原用户重试一次。JMeter 进程重启也会引入批次间隔，不能将此视为真实小程序重试体验。tune 各做一次热点及三次 20 人分散。mix 对照的查询为 10 RPS，预热 5 秒、正式 20 秒。五笔模拟支付计划在第 1、5、9、13、17 秒发出，百人冲击在第 5 秒。每次使用新业务数据。用户登录、建单和提前支付均在采样外，付款哨兵除外。

扩展组需先确认百人 SQL、资源和控制组，使用 -Suite extend -MaxClients 指定上限，逐级评估。标准 JVM 堆为 256–768 MiB，JMeter 64–256 MiB，Hikari 20，Tomcat 200，MySQL 0.75 核 1 GiB，Redis 0.25 核 192 MiB。不要把多个实验请求数累加为瞬时并发规模。JTL timeStamp 是采样器起点，最大重叠数只估算客户端在途，不能直接当成服务端连接数。

## 独立核验和恢复

每轮保存原始 raw.jtl、plan.json、summary.json、verify.sql/tsv、按需生成的 participants.sql/tsv 和 counts.json。查看开始和结束的 JSON 差值计算借连接时间及锁等待。samples.jsonl 约每秒一个点，短波次瞬时峰值可能漏采。出现 SocketTimeoutException，先暂停负载，通过独立连接按订单 ID 查最终归属、快照、日志，不能凭客户端响应推断已回滚，不能盲目补发。

```sql
-- 仅适用于确认 uuid、测试库名和逻辑快照之后的独立连接
SELECT @@server_uuid,DATABASE(),@@transaction_isolation;
SET @oid = 387;
SELECT o.id,o.order_status,o.runner_id,o.version,f.runner_id,f.fund_status,f.version
FROM campus_order o LEFT JOIN order_fund_record f ON f.order_id=o.id WHERE o.id=@oid;
SELECT recommend_status,version,COUNT(*) FROM runner_order_recommendation WHERE order_id=@oid GROUP BY recommend_status,version;
SELECT COUNT(*) FROM order_status_log WHERE order_id=@oid AND event_type=3;
SELECT process_status,COUNT(*) FROM idempotent_record WHERE biz_id=@oid AND idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%' GROUP BY process_status;
```

最后运行专用 Redis 故障组。只在全部 HTTP 应用和隧道已关闭、独立容器仍在运行时使用。脚本校验专用实例身份并在局部子进程设置凭据，临时停止并恢复指定独立 Redis。故障组不计入吞吐。若中断，检查独立资源及本轮暂停的 Dashboard 状态，确保最终按原状恢复。

```powershell
pwsh -NoProfile -File scripts/performance/Test-AdmissionRedis.ps1
pwsh -NoProfile -File scripts/performance/Invoke-Guest.ps1 stop
# 仅当此 Dashboard 是本次操作停止且 ID 仍匹配时恢复
. ./scripts/performance/Invoke-Guest.ps1
ssh.exe @sshOptions $guest 'test "$(docker inspect -f "{{.Name}}" 73434b42a0fc)" = "/rocketmq-dashboard" && docker start 73434b42a0fc'
ssh.exe @sshOptions $guest 'docker ps -a; free -m'
Get-NetTCPConnection -State Listen | Where-Object LocalPort -in 8088,13307,16380,16381
# Maven 运行于 Windows 独立 3307 和 campus_runner_test，启动及停机由脚本管理
pwsh -NoProfile -File scripts/testing/Test-AcceptDeadlock.ps1 -Batch regression -OutputDirectory "$lab/regression-$stamp"
python.exe -B scripts/performance/report89.py $lab "$lab/offline-$stamp"
```

IDEA 可在 Terminal 直接执行以上命令。AcceptAdmissionTest 可用 JDK 21 直接跑。真实 MySQL 用例依赖同一进程继承的独立连接变量，RedisIT 依赖停启信号和专用隧道，请使用脚本。修改依赖后必须重新执行上面生成 Surefire classpath 的命令。

### 如何看中断和复查

* 先核对 settings.json、batch.txt、identity.tsv、snapshot.txt 和每个窗口 verdict.json。runs.csv 的 allChecks=false 包括未走到自动全库检查的中断组。单独查看 A1-after-timeout.txt、mix-investigation.txt、mix-after-interruption.txt 和 late-162531/all-orders.tsv，不能把事后核查写成当时已收到 HTTP 成功响应。
* 初版 JTL 识别到的 48004 对应 unavailable，属于依赖异常。即使 JMeter 断言通过也须计入异常率。以离线 groups.csv 和 windows.csv 的 systemOrDependencyPct 为准，不能只看 summary.json 的 errors。只把 accepted 计入接单 TPS。windows.csv 按正式窗口中启动的请求分组，cohortQPS 为这批请求在本窗口结束前已完成的数量除以 20 秒，未计入前一个预热窗口的尾部响应。
* 本次 -Suite resume 专用于首轮 control 与 hot 完成后的补测。它会先执行恢复检查，再跑首轮分散接单、二三轮混合对照。它使用新快照和新后端进程，不能和原进程拼成连续负载。被内存保护中断的 overlay-hot-2 缺少 end.json，在 late-162531 单列，不进入常规汇总。audit_interrupted.py 只适用这份存档，依赖隧道 13307 和子进程测试凭据，从上一分散批次的 counts.json 取基数，中间仅有查询和支付。
* 虚拟机发生过换页后，先读 vmstat 和 /proc/pressure/memory，确认静态占用和当前换出趋势。Gov74 连续三次采样发现新增换出、内存压力、可用内存不足 800 MiB、Swap 超过 200 MiB 等即停。遇到首轮依赖异常或再次触发保护，应先解决资源问题，勿用扩展组探测极限。
* 核对生产改动可在后端目录执行 `git -C .. apply --numstat --directory=campus-runner-backend campus-runner-backend/logs/performance/phase89/production.diff`。该命令只打印统计。production.tsv 给出修改前后 SHA-256，基准来自本专项开始时的工作区，含之前所有未提交优化。
