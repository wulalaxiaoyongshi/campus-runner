# Phase 7.3–7.4 · Windows 操作手册

## 先离线复核 7.4 的 HTTP 结果

在后端根目录打开 PowerShell 7。直接从 [12 月 15 日汇总](../../logs/performance/phase7/phase74/http/final/) 的清单选择三个批次，无需 SSH、启动容器或重跑测试。不可将不同日期的 latest 目录拼在一起。脚本使用 Python 断言检查正式样本、SQL 判定、测试事务计数及快照摘要，不要开启 Python 优化模式。

```powershell
$base='logs/performance/phase7/phase74/http'
$dirs=@(Get-Content "$base/final/sources.txt" -TotalCount 3)
$dest="$base/recheck-$(Get-Date -Format yyyyMMdd-HHmmss-fff)"
python.exe -B scripts/performance/report74.py $dest @dirs
if ($LASTEXITCODE) { throw '检查源目录、样本数量及核验文件' }
python.exe -B scripts/performance/review74.py $dirs[2]
Import-Csv "$dest/pooled.csv" | Format-Table arm,nClients,sent,transactions,rejected,deadlocks,errorPct,allMsp95,allMsp99
Import-Csv "$dest/resources.csv" | Where-Object stage -like 'HTTP05-*' |
    Format-Table stage,txBegin,txCommit,txRollback,activePeak,pendingPeak,acquireMs,Innodb_row_lock_waits
Import-Csv "$dest/overlay.csv" | Where-Object window -eq all | Format-Table
foreach ($d in $dirs) { Get-Content "$d/all-orders.tsv" }
```

复核重点为 HTTP03 每组 96 个真实样本、原版 80 个失败与修复版 0 个失败。逐轮比对 ledger.tsv 与 failed.tsv，三个库的七类异常都应为零。热点单轮 txBegin 等于当轮人数，txCommit 为 1，txRollback 等于拒绝数。overlay 的查询分布单独看 overlay.csv，stages.csv 中的叠加行还含 10 个写请求。resources.csv 的累计计数包含预热和监控，steady.csv 使用正式采样内的首尾点。仅保留本地受控证据，勿分享含凭据的运行目录。

## Phase 7.4 · 本机验证与独立 HTTP 对照

在后端根目录使用 PowerShell 7。不要运行 clean。下列本机命令使用专用 3307、campus_runner_test 和 Windows 当前用户的 DPAPI 凭据。实例必须由测试脚本独占，初始状态为停止。每次使用新目录，禁止以同名输出覆盖失败。

```powershell
$base = 'logs/performance/phase7/phase74'
$run = Join-Path $base ('review-' + (Get-Date -Format yyyyMMdd-HHmmss-fff))
New-Item -ItemType Directory -Path $run
foreach ($batch in 'taskProbe','taskRegression','eventContract','taskLocal','regression') {
    pwsh -NoProfile -File scripts/testing/Test-AcceptDeadlock.ps1 -Batch $batch -OutputDirectory "$run/$batch"
    if ($LASTEXITCODE) { throw "检查 $run/$batch/maven.log 和 mysql-window.log" }
}
Get-Content "$run/regression/window.txt","$run/regression/shutdown.txt"
Select-String -Path "$run/regression/maven.log" -Pattern 'tail legacy|task rollback|duplicate errno|Tests run:|BUILD '
```

脚本复用 TestMySQL.ps1 验证 UUID、数据目录和端口，仅对独立实例打开全死锁日志，最后恢复并停机。taskProbe 是旧路径负向对照和直接插入机制测试，预期有 1213。taskRegression 增加真实任务创建和 ID05/06。eventContract 测公共事件契约。taskLocal 显式运行 Phase74LocalOrdersIT，2、10、20 并发每档一轮，登录和准备在放行前完成。regression 执行无筛选的 Maven test，包含 TC01 等故意产生 1213 的实验。检查每个目录的窗口与对应 JUnit 类，不能只检索 ERROR 或仅看 SHOW ENGINE INNODB STATUS 最后一张图。

IDEA 可在项目终端执行下列命令，或直接把上述 PowerShell 脚本设为 External Tool。测试密码仅在启动进程内注入，不写进 IDEA 共享 Run Configuration。终端环境变量不会反向传给已启动的 IDEA 进程。

```powershell
# 独立复核本次保留的两组历史本地 IT。要求同一专用数据库和原始 local1、local2 日志仍存在。
pwsh -NoProfile -File scripts/testing/Export-Phase74Orders.ps1 -Evidence $base -OutputDirectory "$run/audit"
Get-Content "$run/audit/result.txt"
Get-Content "$run/audit/check.tsv" -First 5
# 离线复核历史客户端和服务端时延，不访问数据库
python.exe -B scripts/performance/review74.py "$base/A0-original/archive73"
```

audit 的 check.sql 是实际只读查询。check.tsv 前五列依次是组别、并发、用户、响应订单 ID（0 代表本次失败）、报价 ID，随后七列均应为 1。local1 为只改任务的中间版，local2 为两处都修复后的版本。脚本只接受两份完整的 32 请求日志，不混入新跑的批次。独立查询先核验真实 MySQL 身份，再使用事务只读快照。等待期间可用以下查询理解测试断言，必须连接专用 3307，结束后空结果是正常情况。

```sql
SELECT DATABASE(), @@port, @@server_uuid, @@transaction_isolation;
SHOW INDEX FROM order_timeout_task;
SHOW INDEX FROM outbox_event;
SELECT w.blocking_engine_transaction_id, w.requesting_engine_transaction_id,
       t.processlist_id, l.object_name, l.index_name, l.lock_mode, l.lock_status, l.lock_data
FROM performance_schema.data_lock_waits w
JOIN performance_schema.data_locks l ON l.engine_lock_id=w.requesting_engine_lock_id
JOIN performance_schema.threads t ON t.thread_id=w.requesting_thread_id
WHERE l.object_schema=DATABASE() AND l.object_name IN ('order_timeout_task','outbox_event');
```

### 7.4 HTTP 复现（2026-12-15，独立于本机 Maven）

后端根目录使用 PowerShell 7。保留 `logs/performance/phase7/phase74/A0-original/classes` 下四个原始类。首次拷贝前用本机清单核对 SHA-256。启动器校验原版字节码，测试入口还会核对四个类的实际加载位置。不要把单独的 Git HEAD 当成这份原版。

1. 使用固定指纹和专用账号，确认 SSH 有效期覆盖全程。检查 Windows 可用内存 ≥ 2048 MiB、客机 ≥ 1792 MiB、Docker ≥ 5 GiB、8088 / 13307 / 16380 无监听。老容器、网络、卷存在是复用的前提，不按新建环境判断资源名冲突。
2. 使用 `Inspect-ServiceUsage.sh` 和下方只读命令核对当日 IP。Dashboard 如果有其他业务依赖就先停止实验。只在已授权、确认容器 ID、AutoRemove=false、仅有内部连接后，单独暂停 Dashboard 并记录是否由本次暂停。不要按昨天的地址判断。不要停止 Broker、NameServer、Ollama、Qdrant、开发 MySQL、Redis、Nginx。
3. 复用 SSH 隧道和独立容器。每个模式只向新建的 perf74 随机库导入独立压测库的完整快照，禁用触发器导出和 DROP，重新导出比对 SHA-256。Redis 选空闲的非零逻辑库设置标识。没有空闲库就停止，不覆盖已有数据。所有模式使用同一物理 Redis，实例级内存和命令计数共享。保留卷和结果，不执行清库或重置。

```powershell
# 仅在专用密钥已过期时使用，密码在本机 SSH 提示中输入
pwsh -NoProfile -File scripts/performance/Enable-PerformanceSsh.ps1 -RenewExpired
. ./scripts/performance/Invoke-Guest.ps1
ssh.exe @sshOptions $guest 'free -m; docker ps -a; docker inspect -f "{{.Name}} {{.HostConfig.AutoRemove}} {{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}" rocketmq-dashboard rocketmq-namesrv; docker exec rocketmq-dashboard cat /proc/net/tcp /proc/net/tcp6'
Get-CimInstance Win32_OperatingSystem | Select-Object FreePhysicalMemory
Get-NetTCPConnection -State Listen | Where-Object LocalPort -in 8088,13307,16380
```

以下为本轮使用的容器 ID。前置检查通过、两个独立压测容器均为停止状态才执行。将 Dashboard 的正常退出与进程被强制结束区分，若停止超时，检查真实状态后再处理。

```powershell
$base='logs/performance/phase7/phase74'
. ./scripts/performance/Invoke-Guest.ps1
$dashboard='73434b42a0fc'
$paused=$false
$started=$false
$dirs=@()
try {
    ssh.exe @sshOptions $guest "timeout 90 docker stop --timeout -1 $dashboard"
    if ($LASTEXITCODE) { throw '检查 Dashboard 退出情况' }
    $paused=$true
    $started=$true
    pwsh -NoProfile -File scripts/performance/Invoke-Guest.ps1 start
    if ($LASTEXITCODE) { throw '未通过启动检查' }
    mvn -o -q test-compile
    if ($LASTEXITCODE) { throw '测试入口编译失败' }
    foreach ($mode in 'Original74','Fixed74','Hot74') {
        pwsh -NoProfile -File scripts/performance/Invoke-A0.ps1 -Mode $mode -Compiled
        if ($LASTEXITCODE) { throw "在 $mode 停止，保留原始样本" }
        $dir=(Get-ChildItem "$base/A0-*/$mode-*" -Directory | Sort-Object Name -Descending | Select-Object -First 1).FullName
        $dirs+=$dir
        Get-Content "$dir/snapshot.txt","$dir/all-orders.tsv","$dir/mysql-before.tsv","$dir/mysql-after.tsv"
        $hashes=@($dirs | ForEach-Object { (Get-Content "$_/snapshot.txt").Split(' ')[-1] } | Sort-Object -Unique)
        if ($hashes.Count -ne 1) { throw '快照不可比' }
    }
} finally {
    if ($started) { pwsh -NoProfile -File scripts/performance/Invoke-Guest.ps1 stop }
    if ($paused) { ssh.exe @sshOptions $guest "docker start $dashboard" }
    ssh.exe @sshOptions $guest 'docker ps -a; free -m'
}
$dest="$base/http/summary-$(Get-Date -Format yyyyMMdd-HHmmss-fff)"
python.exe -B scripts/performance/report74.py $dest @dirs
python.exe -B scripts/performance/review74.py $dirs[2]
Import-Csv "$dest/pooled.csv" | Format-Table
```

- 两组 HTTP03 每档三轮，每轮不同用户、新报价、新请求键。原组保留 JMeter 失败断言，只对可匹配 JDBC 1213 / 40001 且回滚核验通过的预期负向样本继续有限批次，其他错误、残留、修复组失败均停止。检查 ledger.tsv、failed.tsv、verify.tsv、snapshot.sql、before.tsv、after.tsv，比较创建数、失败数、数据库行数增量和七类全库复核。
- Hot74 只在修复组通过后执行。HTTP04 10 次同键，HTTP01 同一应用与订单 1→10→1 各预热 10 秒采样 30 秒。HTTP06 为 10/20，HTTP07 是 3 查询、3 建单、3 支付、3 接单的一次混合波次。HTTP05 各用新订单，10 和 50 人各 3 轮。先做 10 人，再做固定到达对照，最后做 50 人。单波最大耗时到 11 秒时停止进一步加压。资源告警、非预期异常、SQL 不一致或无法提供合法数据时保留现场停止。
- overlay-read、overlay-hot、overlay-accept 都使用 16 个查询工作线程共享计划序号，目标 10 RPS、预热 5 秒、采样 20 秒。后两组另用 10 个写线程在采样第 5 秒竞争一单或接 10 张不同订单。读取 queries.json 比较计划、实际、完成及 lag，读取 participants.tsv、counts.json 核对归属与累计数。每轮计时以 JTL 为准。不要把 JMeter JVM 启动、准备、独立 SQL 核验算入吞吐。
- 只读复核可在启动期间通过测试隧道和对应的 snapshot.txt 第一列库名执行该轮保存的 verify.sql、participants.sql 或 failed.sql。启动器已经自动用独立 mysql.exe 核验。运行时查看 progress.txt 和 samples.jsonl。异常退出先核查独立实例身份、mysql-before.tsv 与当前全局日志开关，必要时按原值恢复。停机后确认 8088、13307、16380 无遗留监听、Dashboard 和原开发服务健康。SSH 源端口和容器 ID 只用于此次环境。

## 运行前

在后端根目录使用 PowerShell 7.2+、JDK 21、Maven 3.9、JMeter 5.6.3、Python 3.14 标准库、OpenSSH 和 MySQL 8 客户端。JMeter 使用 D:\Softwares\apache-jmeter-5.6.3，路径不同请传 -JMeterHome。不要同时启动 IDE 后端或另一个压测器。旧的 Service 实验 MySQL 和开发容器都不属于本次数据库。

[首次登记与独立资源创建](PHASE7_A0.md) 仅用于初次创建。复用时直接核验专用密钥和现有容器。检查 guest 端专用授权 expiry-time，在本次所有步骤结束前应仍然有效。不要输出 authorized_keys 全文。密钥到期时需交互登记，禁止关闭主机校验。运行脚本仅需要账号已获得的日常权限。

```powershell
. ./scripts/performance/Invoke-Guest.ps1
[math]::Floor((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory/1024)
Get-NetTCPConnection -State Listen | Where-Object LocalPort -in 8088,13307,16380
ssh-keygen -lf $known
ssh.exe @sshOptions $guest 'date -u; hostname; free -m; docker ps -a --format "{{.Names}} {{.Status}}"; docker stats --no-stream --format "{{.Name}} {{.CPUPerc}} {{.MemUsage}}"'
```

创建时的 readiness 脚本要求同名资源为零，复用时应改用 start/status。启动门槛为 Windows 可用至少 2048 MiB、客机至少 1792 MiB、Docker 盘至少 5120 MiB，且没有端口冲突。本次只临时停止了 Dashboard。不要盲目停止已在使用的容器。重新执行前先确认原状态、ID、AutoRemove=false、连接均为内部依赖且有具体授权。没有授权或可用资源不足时暂停。容器停止不使用 rm、down 或 prune。

```powershell
./scripts/performance/Invoke-Guest.ps1 start
./scripts/performance/Invoke-Guest.ps1 status
mvn -o -q test-compile
```

应用在写入前验证实例标记、UUID、库名、账号、101 张表、RR、单列唯一索引和回环端口归属。受控启动入口只在测试类路径中，按运行生成独立随机前缀。角色 o 为发布者，r 为跑腿员。每个角色编号在一个运行中只登录一次，多窗口复用 Token。只将本窗口所需的 Token 传给 JMeter 子进程，禁止打开请求头或采样器数据转储。不得把原始凭据打印到终端。PowerShell 使用已生成的 Surefire 测试类路径，若类路径失效请重新运行 mvn -o "-Dtest=AiOrderSlotResolverTest" test。

## 执行

每条命令均独占 8088、13307、16380，等待上一条正常结束并检查结果再执行下一条。每次调用启动独立 JVM 和 SSH 隧道，进程在 finally 中关闭。不要并行运行。默认离线编译，使用 -Compiled 表示本次已完成 test-compile。不要对已失败的原目录二次写入。

```powershell
./scripts/performance/Invoke-A0.ps1 Probe -Compiled
./scripts/performance/Invoke-A0.ps1 Pilot -Compiled
./scripts/performance/Invoke-A0.ps1 Matrix -Compiled
./scripts/performance/Invoke-A0.ps1 Hot -Compiled
# 仅在 10 人单波数据正确、资源恢复后才执行较大单波
./scripts/performance/Invoke-A0.ps1 HotMore -Compiled
./scripts/performance/Invoke-A0.ps1 Write -Compiled
./scripts/performance/Invoke-A0.ps1 Trades -Compiled
./scripts/performance/Invoke-A0.ps1 Rates -Compiled
./scripts/performance/Invoke-A0.ps1 Repeat -Compiled
```

- Probe 新 JVM 首次详情请求、预热、连续查询，随后复用 Redis 和 JDBC 连接进行轻量测量。
- Pilot 先小规模短试。发生身份、脚本或监控问题时保留原始目录。现场曾单独执行 50 线程验证脚本修复。
- Matrix 为闭环，控制并发用户数，上一请求返回后才发下一请求。每档启动独立 JMeter CLI，预热样本保留在原始 JTL 中。不把预热、登录、报价创建、JMeter 启动时间计入正式采样。
- Rates 使用有界工作线程按绝对计划时间发包，以 JTL 时间戳计算实际发出量。线程池跟不上时会滞后，按未发数、计划偏差和窗口结束后才完成的请求数解释。它不能模拟无限到达队列。
- Write 使用新报价及新订单。不同用户按批次分配，同键重放是唯一刻意重复的创建场景。原 HTTP03 的 10 并发已出现死锁，现按降压配置运行单用户逐个建单、10 线程同键重放及大厅读取。原始计划与失败 JTL 留在 Write-20261214-151138-680。不要把降压结果当作并发建单验收。
- Trades 在计时前经真实 HTTP 提交上游数据。混合负载设一个专属建单发送线程，其他线程处理独立的读、支付和接单。短批次从首发统计到最后一条响应，包含排空，不能直接当作持续 TPS。HTTP06 接单与 HTTP07 混合各自在 P95 超过 1 秒时停止升档。
- Hot 每轮一个新订单，所有线程在发包前有界同步，按实际启动时间差报告。10001 只认可两条明确竞争消息。其他业务失败、超时和认证错误都是异常。
- HotMore 只在人工复核后执行有界 50/100 人单波。若最大响应达到 8 秒即停止，距离 JMeter 12 秒超时仍有余量。上次 50 人已达到保护线，请勿直接跳到 100 人。
- Repeat 在同一个应用进程内重复两轮 10 线程，每轮预热 30 秒、采样 120 秒。每次完整命令结束时用 Verify-Baseline.sql 核对专用库全量合成数据。该检查假设所有用户的初始接单数为零，数据仅有本专项的 0/1/2 状态。早期命令未启用全库检查，最终统一复核。归档的 audit_interruption.py 只用于本次中断的 20 个业务键，复跑不依赖历史数据。

## 现场监控与停止

```powershell
$rootA0='logs/performance/phase7/baseline'
$run=(Get-ChildItem "$rootA0/*-20*" -Directory | Where-Object Name -notlike 'report-*' | Sort-Object Name -Descending | Sort-Object CreationTime -Descending | Select-Object -First 1).FullName
Get-Content "$run/progress.txt" -Tail 12
Get-Content "$run/samples.jsonl" -Tail 1 | ConvertFrom-Json
# 紧急停止时执行，保留中断现场
# New-Item -ItemType File "$run/abort"
```

终止条件包括连续三次 Windows 可用不足 950 MiB、VM 可用不足 550 MiB、已用交换超过 100 MiB、发生驱逐，或监控失联超过 15 秒。JMeter 遇到 3 次系统异常会停止分配新请求，已发出的请求可能继续完成。窗口出现系统错误、SQL 失败时不自动重跑。发现开发服务异常也应立即停压。中途停止会有在途请求，必须另外复核。

每个窗口检查 plan.json、raw.jtl、summary.json、gc.log 以及父目录 samples.jsonl、progress.txt、Spring 日志。写入另有 verify.sql、verify.tsv、verdict.json。接单还要看 participants.sql、participants.tsv 和 counts.json。SQL 行的前三列是报价 ID、订单 ID 和预期胜者，后十列应均为 1。参与者核对推荐版本及幂等键，统计表按用户验证前后值与实际成功次数。最终 SQL 由单独 mysql.exe 进程执行。后续批次会继续改变累计统计，复核必须使用对应窗口快照。

```powershell
Get-ChildItem "$run/*/summary.json" | ForEach-Object { Get-Content $_ -Raw | ConvertFrom-Json } |
    Format-Table name,workers,sent,responses,qps,tps,p95,p99,errors
Get-ChildItem "$run/*/verdict.json" | ForEach-Object { Get-Content $_ -Raw | ConvertFrom-Json }
./scripts/performance/Export-Baseline.ps1
```

报告按运行目录单独保存在 baseline/report-时间戳。打开 index.html 查看曲线和窗口，jmeter/index.html 查看 JMeter 汇总。原始 JTL 逐窗独立保存，合并 JTL 仅保留完成窗口的主样本，按业务结果拆分标签。跨窗口包含停顿，不采用合并报告首页的总吞吐作为系统容量。

## 恢复

```powershell
Get-NetTCPConnection -State Listen | Where-Object LocalPort -in 8088,13307,16380
./scripts/performance/Invoke-Guest.ps1 stop
. ./scripts/performance/Invoke-Guest.ps1
# 仅当本次确实暂停了原 Dashboard 并核实 ID 后恢复
ssh.exe @sshOptions $guest 'docker start rocketmq-dashboard'
ssh.exe @sshOptions $guest 'docker ps -a --format "{{.ID}} {{.Names}} {{.Status}}"; free -m'
```

确认数据库、缓存和 Nginx 原容器启动时间不变。核实 Dashboard 能看到 broker-a。停止后保留独立卷。后续对照必须重新建立相同初始基数、有效报价、会话、索引与待接单分布，特别记录未发布事件。不得在增长后的库上直接宣称相同初始条件。
