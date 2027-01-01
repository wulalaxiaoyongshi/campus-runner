# 校园跑跑交易一致性实验操作与复核手册

## Phase 6 从归档复核最终结果

从后端根目录打开 PowerShell。以下命令只读取本机持久归档，无需启动 MySQL、IDEA 或 Maven。早期阶段的持久副本位于 `logs/transaction-evidence/pre-phase3`，后续目录与实验阶段同名。完整复现某个场景时，再使用相应阶段的运行说明。

**复算完整 Maven 回归。** 遍历最后一次无筛选回归的每个测试类 XML；错误、断言失败和跳过分别累计。预期输出为 23 份报告、129 项测试，后三项均为 0。

```powershell
$archive = 'logs/transaction-evidence'
$final = Join-Path $archive 'phase5-deadlock/final-fix'
$xmlFiles = @(Get-ChildItem "$final/L1-regression/TEST-*.xml")
$totals = [ordered]@{ reports=$xmlFiles.Count; tests=0; failures=0; errors=0; skipped=0 }
foreach ($file in $xmlFiles) {
    $suite = ([xml](Get-Content -LiteralPath $file.FullName -Raw)).testsuite
    foreach ($field in 'tests','failures','errors','skipped') {
        $totals[$field] += [int]$suite.GetAttribute($field)
    }
}
[pscustomobject]$totals
```

**复算自然竞争。** 读取 160 行已与独立 mysql.exe 查询核对过的订单记录。每组应有 80 轮和 6,100 个请求。L0 的成功、正常拒绝、死锁分别为 80、5,985、35；L1 为 80、6,020、0。检查单轮时，用同一 order 对照相应目录 ledger 中的 samples.csv、orders.csv 和 profiles.csv。

```powershell
Import-Csv "$final/verified-rounds.csv" | Group-Object arm | ForEach-Object {
    $result = [ordered]@{ arm=$_.Name; rounds=$_.Count }
    foreach ($field in 'size','success','rejected','deadlock','lockTimeout','poolTimeout','other','fundOwnerMismatch') {
        $result[$field] = ($_.Group | Measure-Object -Property $field -Sum).Sum
    }
    [pscustomobject]$result
} | Format-Table
```

**追查历史失败。** 从原失败批次的 Maven 摘要读到具体用例，再按订单或事件 ID 查询同一批次的锁图和独立 SQL。PAY08 查订单 371，Phase 5.1 的 AC04 查 1622，Phase 5.2 的自然复现查 1729。测试替身记录的消息 ID 只能与模拟接收日志关联。[PAY08 查库结果](../../logs/transaction-evidence/phase4/pay08-independent.tsv) · [1622 的锁图](../../logs/transaction-evidence/phase5-fix/ac04-recheck/before.txt) · [1729 的独立日志窗口](../../logs/transaction-evidence/phase5-deadlock/natural/mysql-window.log)

## Phase 1 环境与冒烟操作

从后端目录操作，使用同一 Windows 用户。需要 MySQL 8.0.46 的 mysql.exe 和同目录 mysqld.exe、JDK 21、Maven。启动器使用用户目录和 3307，无需注册系统服务。操作记录中已实际执行启动、停止、重启、重复初始化和终端测试。以下 IDEA 操作供本地复现。

## 1. 准备与启动

```powershell
Set-Location 'D:\Develop\Projects\campus-runner\campus-runner-backend'
Get-Command mysql.exe,mysqld.exe,mvn
java -version
mvn -version
Get-FileHash .\campus_runner_schema.sql -Algorithm SHA256
netstat -ano -p tcp | Select-String ':330[67]\s'
& .\scripts\testing\TestMySQL.ps1 Start
& .\scripts\testing\TestMySQL.ps1 Identity
```

将原始结构文件保留在后端根目录。它被 Git 忽略，必须自行在另一台机器上提供已核验的同一文件。当前指纹见 TEST_REPORT.md。若 3307 被其他进程占用，Start 将停止并报告冲突，请先确认该进程用途。

首次 Start 在 `%LOCALAPPDATA%\CampusRunner\OrderConsistencyMySQL` 生成 my.ini 和 data 子目录。mysqld 的首个参数 `--defaults-file` 指向该文件；`--initialize-insecure` 只初始化新的私有数据目录。首次设置口令时开启随机命名的 Windows 共享内存、关闭 TCP。日常模式开启本机专属管理通道，TCP 仅绑定 127.0.0.1:3307，MySQL X 插件关闭。

启动器随机生成两组凭据，以当前 Windows 用户的 DPAPI 加密保存在该用户的私有运行目录。管理密码只用于该实例的本地操作；子 mysql.exe 通过进程环境取得口令。Java 只取得低权限账号的口令。不要打印环境变量或将密码添加到 IDEA 项目文件。保留 data、provisioned 和两个 dpapi 文件；若目录损坏或用户已变更，按错误诊断，脚本不会自动删除重建。MySQL 日志为该目录下的 mysql.err。

## 2. 导入及核验

```powershell
& .\scripts\testing\TestMySQL.ps1 InitSchema
& .\scripts\testing\TestMySQL.ps1 Check
```

InitSchema 校验 SHA-256 后，从原件在内存提取 101 个既定 InnoDB 建表语句，剔除导出的表级自增起始值，仅补缺表。原件中的 DROP、连接设置、导出工具头信息都不会传给 mysql。按已审核快照内的建表顺序执行，单个外键的目标表已先创建。仅补建缺失的 WAIT_PAY_AUTO_CLOSE 规则；关键策略不符时保留现有行并报错。已有同名表不会被覆盖。若此前有人手改测试库，应重新核对 Check 输出与导出 DDL；InitSchema 并非表结构升级工具。

测试上下文不加载主应用或 Flyway 自动配置。快照包含最终表结构，但没有迁移历史行或历史业务种子。直接跑全部历史会再次添加已有列和索引。此次实验证明快照法可用，历史迁移在空库的可重放性仍待单独处理。

| SQL 或元数据 | 读到什么 | 如何判断 |
|---|---|---|
| VERSION()、DATABASE()、@@port | 运行中服务端版本、默认库、端口 | 本次为 8.0.46、campus_runner_test、3307 |
| @@datadir、@@server_uuid、@@bind_address、CURRENT_USER() | 私有数据目录、实例身份、监听和实际命中账号 | UUID 与本机 provisioned/data/auto.cnf 对应；TCP 测试账号为 campus_tx_test@127.0.0.1 |
| @@SESSION.transaction_isolation | 该连接实际采用的隔离级别 | 后续解释快照读和锁定读时使用实测值 |
| SHOW CREATE TABLE idempotent_record | 服务端规范化后的列、索引、引擎和排序规则 | 关注键长、非空、响应存储和逻辑删除字段 |
| SHOW INDEX FROM idempotent_record | Non_unique、Key_name、Seq_in_index、Column_name 等 | 查 uk_idempotent_key，非唯一标志为 0，只有一条第 1 列记录 |
| information_schema.tables/statistics | 交易表引擎、索引及其有序列 | 用表名过滤，不能仅按可能重复的索引名判断归属 |
| 规则与行数 SELECT、SHOW GRANTS | 规则是否启用、业务表初始数据、测试账号授权 | 唯一启用的待支付规则；本阶段用户、订单、支付、资金和历史行数均为 0 |

## 3. 用 PowerShell 运行

```powershell
& .\scripts\testing\TestMySQL.ps1 Env
mvn "-Dtest=TransactionEnvironmentSmokeTest" test
if ($LASTEXITCODE -ne 0) { throw 'Maven test failed' }
```

Env 验证连接后将 TX_TEST_MYSQL_PASSWORD 注入**当前 PowerShell 进程**。新终端需要重新执行 Env。不要用另起进程的 `powershell -File ... Env` 给当前终端设变量。Maven 的 test 生命周期编译项目并由 Surefire 执行指定类。成功标志是 6 tests、0 failures、0 errors、0 skipped 和 BUILD SUCCESS。测试只加载 application-test.yml；连接地址及账号在测试配置类内固定。缺少凭据、额外激活其他 profile 或实例身份不匹配会导致上下文启动失败。

## 4. 用 IntelliJ IDEA 运行

1. 在 IDEA 选 JDK 21 为项目 SDK 和 Maven 的运行 JDK，以 Maven 项目导入后端 pom.xml。
2. 最简单的方式是在 IDEA Terminal 选择 PowerShell，执行上节的 Env 和 Maven 命令。每个 Terminal 窗口单独加载变量。
3. 若要使用 JUnit 绿色运行按钮，先正常关闭全部 IDEA 实例。从已经运行 Env 的 PowerShell 启动 IDEA，让 IDE 和 JUnit 进程继承变量。若没有 idea64.exe 的 PATH 命令，使用实际安装路径。
   
   ```powershell
   & .\scripts\testing\TestMySQL.ps1 Env
   & 'C:\实际安装目录\bin\idea64.exe' (Get-Location).Path
   ```
   
4. 打开 `src/test/java/com/campus/runner/testing/TransactionEnvironmentSmokeTest.java`，在类名旁运行全部六项。JUnit 运行配置选择后端模块、JDK 21；移除已有的 dev/local/prod profile 设置。测试类自带 test profile。已打开的 IDEA 进程不会因为在 Terminal 中执行 Env 而改变其父进程环境。
5. JUnit 面板查看六项断言和标准输出；需要生成下节的 Surefire 文件时，通过 Maven 运行。无需运行主启动类、管理端、小程序、Redis 或 RocketMQ。

## 5. 复核数据库与报告

```powershell
& .\scripts\testing\TestMySQL.ps1 Query
Get-Content .\target\surefire-reports\com.campus.runner.testing.TransactionEnvironmentSmokeTest.txt
[xml]$report = Get-Content -Raw .\target\surefire-reports\TEST-com.campus.runner.testing.TransactionEnvironmentSmokeTest.xml
$report.testsuite | Select-Object tests,failures,errors,skipped,time
```

Query 使用另一个 mysql.exe 进程执行 SELECT，按 smoke: 前缀显示测试键、状态和 JSON。一次完整运行增加三条成功记录，对应 03、04、06。05 的具体键在运行日志中可查，最终查询应没有该键。06 的同一键先回滚后成功，因此其最终状态为 1。Query 按历史累计显示，不会清空之前的轮次。

需要查看某次失败键时，可临时将同一凭据传给命令行客户端，固定 TCP 地址及测试库名。将占位符替换为当前轮日志中的完整键。

```powershell
& .\scripts\testing\TestMySQL.ps1 Env
$env:MYSQL_PWD = $env:TX_TEST_MYSQL_PASSWORD
try {
    mysql --no-defaults --protocol=TCP --host=127.0.0.1 --port=3307 --user=campus_tx_test --database=campus_runner_test --execute="SELECT COUNT(*) FROM idempotent_record WHERE idempotent_key='smoke:05:本轮UUID'"
} finally {
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
}
```

本次的两份 Maven 完整日志、MySQL 元数据和独立查询快照在 target/transaction-test-evidence。target 是构建目录，执行 Maven clean 会移除这些运行证据；需要长期保留时先备份到个人实验目录。数据库数据目录独立于 target。

## 6. 停止与下次使用

```powershell
& .\scripts\testing\TestMySQL.ps1 Stop
Remove-Item Env:TX_TEST_MYSQL_PASSWORD -ErrorAction SilentlyContinue
netstat -ano -p tcp | Select-String ':330[67]\s'
```

Stop 在验证实例身份后执行 SQL SHUTDOWN 并等待进程退出。3307 停止监听，原 MySQL80 服务可继续运行。下次执行 Start、Identity、Env 即可复用数据。不要操作服务管理器里的 MySQL80。若报认证失败，先确认 Windows 用户、DPAPI 文件、私有配置和实例 UUID，再查 mysql.err；不要改用开发库账号。

## 第二阶段 · 运行真实下单与模拟支付测试

在后端目录使用上文同一个独立实例和原账户。OrderAccess 通过已认证的专属共享内存连接核验 UUID，再授权夹具及生产 Mapper 写入的指定表，以及 performance_schema 三张锁观测表的 SELECT。仅需执行一次，重复执行安全。

```powershell
& ./scripts/testing/TestMySQL.ps1 Start
& ./scripts/testing/TestMySQL.ps1 Identity
& ./scripts/testing/TestMySQL.ps1 OrderAccess
& ./scripts/testing/TestMySQL.ps1 Check
& ./scripts/testing/TestMySQL.ps1 Env
mvn "-Dtest=OrderIdempotencyIntegrationTest#id01" test
mvn "-Dtest=OrderIdempotencyIntegrationTest#id02" test
mvn "-Dtest=TransactionEnvironmentSmokeTest,OrderIdempotencyIntegrationTest" test
```

单场景可把 id01 换成 id03 到 id09。IDEA 可在继承 Env 的进程中选中 OrderIdempotencyIntegrationTest 类或独立方法运行，JDK 和 Maven 模块设置沿用第一阶段。ID02 由 JUnit 自动展开四个规模，失败时查看每轮 counts 和最底层 MySQL 错误。重跑会生成新数据，死锁次数随调度变化。以下命令在 Maven 退出后、停止实例前执行。

```powershell
& ./scripts/testing/TestMySQL.ps1 Deadlock
$env:MYSQL_PWD = $env:TX_TEST_MYSQL_PASSWORD
try {
    Get-Content -Raw ./scripts/testing/order-test-ledger.sql | mysql --no-defaults --protocol=TCP --host=127.0.0.1 --port=3307 --user=campus_tx_test --database=campus_runner_test --batch
} finally {
    Remove-Item Env:MYSQL_PWD
    & ./scripts/testing/TestMySQL.ps1 Stop
}
Get-Content target/surefire-reports/com.campus.runner.testing.OrderIdempotencyIntegrationTest.txt
```

按日志中的 requestId、order ID 与 task ID 对照 ledger。回滚场景可查 `SELECT * FROM campus_order WHERE id=90`、`SELECT * FROM order_timeout_task WHERE id=89`（这两个数字只对应本次最终轮 ID05）。任务事件的 aggregate_id 是任务 ID，ETA 的 aggregate_id 是订单 ID。等待关系是瞬时数据，需在 id09 内抓取，证据见日志 observed 行。

## Phase 2.1 在 PowerShell 和 IDEA 复现

从后端根目录执行。先用 Start、Identity、Env 校验并加载原 3307 实例。原证据目录 target/transaction-test-evidence/phase2-fix/baseline 已保留第二阶段失败报告、锁图、测试源文件、原通用幂等源码、工作区状态及已跟踪文件的 diff。A0/project 是已保存的完整原方案实验副本，从该副本运行可避免改动工作区生产 SQL。target 为本地临时目录，clean 会删除其中证据。

```powershell
& ./scripts/testing/TestMySQL.ps1 Start
& ./scripts/testing/TestMySQL.ps1 Identity
& ./scripts/testing/TestMySQL.ps1 Env
$root = 'target/transaction-test-evidence/phase2-fix'
mvn -f "$root/A0/project/pom.xml" "-Dtest=OrderIdempotencyIntegrationTest#id02" "-Dorder.extraRounds=10" test
& ./scripts/testing/TestMySQL.ps1 Deadlock
mvn "-Dtest=OrderIdempotencyIntegrationTest#id02" "-Dorder.extraRounds=10" test
mvn "-Dtest=TransactionEnvironmentSmokeTest,OrderIdempotencyIntegrationTest,IdempotentLockRegressionTest" test
& ./scripts/testing/TestMySQL.ps1 Deadlock
& ./scripts/testing/TestMySQL.ps1 Stop
```

A0 返回非零时查看每个 ROUND 和失败断言，继续单独执行 A1。未指定 order.extraRounds 时仍只运行原 ID02 的 2、10、50、100。IDEA 使用前述继承 Env 的启动方法，单独打开 A0/project/pom.xml 作为原方案项目，在两个项目分别运行 id02；在 JUnit 配置 VM options 填入 `-Dorder.extraRounds=10`。在 A1 项目分别运行 IdempotentLockRegressionTest、原 id09 和 id03 即可复核 FIX01–05。两个项目应串行使用同一测试实例。可用 Maven 面板执行同一组命令生成 Surefire XML。

ROUND 每轮列出请求号、成功回放或首次成功总数、最终失败、1213、锁等待/池超时、其他异常、重复副作用、重试次数、总耗时、平均与 P95 毫秒。单请求从起跑后调用 create(f) 前计至返回或抛错，包含 Sa-Token 请求上下文、连接池等待、真实 Service、事务提交或回滚，含失败样本。P95 为按耗时排序的第 ceil(0.95×n) 个值。wallMs 从释放起跑闩锁至收集所有结果并关闭线程池，含异常处理和首条异常栈输出。夹具准备及事后 SQL 核验在计时范围外。对照没有重试退避或 HTTP 传输。

## 第三阶段 · 抢单、回滚与正式矩阵

从后端根目录打开 PowerShell，使用前述 JDK 21 和 Maven 环境。预存备份位于 `logs/transaction-evidence/pre-phase3`。其 index.csv 包含来源、阶段、工作区 HEAD 和 SHA-256。该目录在 Git 忽略范围内。复现时使用新输出目录。

```powershell
& ./scripts/testing/TestMySQL.ps1 Start
& ./scripts/testing/TestMySQL.ps1 Identity
& ./scripts/testing/TestMySQL.ps1 OrderAccess
& ./scripts/testing/TestMySQL.ps1 AcceptAccess
& ./scripts/testing/TestMySQL.ps1 Check
& ./scripts/testing/TestMySQL.ps1 Env
mvn "-Dtest=OrderAcceptConcurrencyIntegrationTest#ac01" test
mvn "-Dtest=OrderAcceptConcurrencyIntegrationTest#ac02+ac03+ac04+ac05+ac06+ac07+ac08" test
mvn "-Dtest=AcceptConditionControlTest" test
$d = "target/transaction-test-evidence/phase3/replay-$(Get-Date -Format yyyyMMdd-HHmmss)"
New-Item -ItemType Directory $d -ErrorAction Stop
mvn "-Dtest=OrderAcceptConcurrencyIntegrationTest#ac04" "-Daccept.formal=true" test *> "$d/formal.log"
if ($LASTEXITCODE) { throw "查看 $d/formal.log" }
Copy-Item target/surefire-reports/*OrderAcceptConcurrencyIntegrationTest* $d
& ./scripts/testing/Export-AcceptEvidence.ps1 -MavenLog "$d/formal.log" -OutputDirectory "$d/ledger"
mvn test *> "$d/regression.log"
$rc=$LASTEXITCODE
Copy-Item target/surefire-reports "$d/surefire" -Recurse
Copy-Item $d "logs/transaction-evidence/$(Split-Path $d -Leaf)" -Recurse
& ./scripts/testing/TestMySQL.ps1 Stop
Get-Service MySQL80
netstat -ano -p tcp | Select-String ':330[67]\s'
if ($rc) { throw "完整回归有失败，查看 $d/regression.log" }
```

`AcceptAccess` 在校验 UUID、端口和库后创建机制对照表并授予指定表权限。80 轮实验会留下独立测试数据。复核脚本从 Maven 日志取出本次订单号和每人的初始值，通过新的 mysql.exe 连接执行 SELECT，导出 orders.csv、profiles.csv、samples.csv、rounds.csv、latency.csv。发现缺单、计数或归属不符时脚本报错。请保留失败目录并为下一次运行选择新目录。`latency.csv` 中每个规模的 wallMs 为该规模各轮的墙钟时间之和，分类行共享该值。

IDEA 中用已加载 Env 的 PowerShell 启动 IDE，选择后端模块和 JDK 21，运行 OrderAcceptConcurrencyIntegrationTest 的类名或方法旁的 JUnit 入口，以及 AcceptConditionControlTest 类。正式矩阵只选择 ac04，JUnit 的 VM options 填 `-Daccept.formal=true`。不设置时是 3 个规模各一轮。生成 Surefire 报告时使用 IDEA Maven 面板或 Terminal。FIX01/02 自然主键诊断可独立执行 `mvn "-Dtest=IdempotentLockRegressionTest" "-Dlocks.naturalPrimary=true" test`，保留可能出现的屏障超时。

在绑定到 127.0.0.1:3307/campus_runner_test 的数据库工具中，按日志替换订单号。以下以正式轮次的首单为例。

```sql
SET @oid=195;
SELECT id,runner_id,order_status,pay_status,fund_status,version FROM campus_order WHERE id=@oid;
SELECT order_id,runner_id,fund_status,version FROM order_fund_record WHERE order_id=@oid;
SELECT operator_id,from_status,to_status FROM order_status_log WHERE order_id=@oid AND event_type=3;
SELECT event_payload FROM outbox_event WHERE aggregate_id=@oid AND event_type='ETA_ORDER_RECALCULATE';
SELECT idempotent_key,process_status,response_body FROM idempotent_record WHERE biz_id=@oid AND idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%';
SELECT r.runner_id,r.recommend_status,p.total_orders FROM runner_order_recommendation r JOIN runner_profile p ON p.user_id=r.runner_id WHERE r.order_id=@oid;
```

## Phase 4 在 PowerShell 和 IDEA 复现

在后端目录、同一 Windows 账户下执行。下列命令为每次运行建立新目录，避免覆盖验收样本；仅为 3307 测试库开放消费记录与告警表 INSERT/UPDATE。沿用前期账号在其余测试表上的权限。

```powershell
& ./scripts/testing/TestMySQL.ps1 Start
& ./scripts/testing/TestMySQL.ps1 Identity
& ./scripts/testing/TestMySQL.ps1 PaymentTimeoutAccess
& ./scripts/testing/TestMySQL.ps1 Check
& ./scripts/testing/TestMySQL.ps1 Env
$d = New-Item -ItemType Directory ("logs/transaction-evidence/phase4-replay-" + (Get-Date -Format yyyyMMdd-HHmmss)) -ErrorAction Stop
try {
    mvn "-Dtest=PaymentTimeoutRaceIntegrationTest#pay04" test
    mvn "-Dtest=PaymentTimeoutRaceIntegrationTest#pay01+pay02+pay03" "-Dpayment.formal=true" test *> "$d/formal.log"
    if ($LASTEXITCODE) { throw "检查 formal.log" }
    Copy-Item target/surefire-reports/*PaymentTimeoutRaceIntegrationTest* $d
    & ./scripts/testing/Export-PaymentTimeoutEvidence.ps1 -MavenLog "$d/formal.log" -OutputDirectory "$d/ledger"
    mvn "-Dtest=PaymentTimeoutRaceIntegrationTest#pay08" test *> "$d/pay08.log"
    $earlyExit=$LASTEXITCODE
    Copy-Item target/surefire-reports "$d/pay08-surefire" -Recurse
    mvn test *> "$d/regression.log"
    $fullExit=$LASTEXITCODE
    Copy-Item target/surefire-reports "$d/regression-surefire" -Recurse
    "PAY08 exit=$earlyExit; full exit=$fullExit"
} finally {
    & ./scripts/testing/TestMySQL.ps1 Stop
    Get-Service MySQL80
    netstat -ano -p tcp | Select-String ':330[67]\s'
}
```

修复前 PAY08 和完整回归应可见 Maven 的非零退出码。要运行全部阶段专项可单独用 `mvn "-Dtest=PaymentTimeoutRaceIntegrationTest" test`。IDEA 从已运行 Env 的 PowerShell 启动，沿用 JDK 21、后端模块和 test profile，打开该类并点击各方法旁的 JUnit 运行按钮。默认 PAY01/02/03 各一轮，PAY04/05 各两项。正式矩阵用 Maven 命令选择前三个方法；JUnit 单方法可在 VM options 中增加 `-Dpayment.formal=true`。在 PAY04 的输出定位 BEFORE_UPDATE、UPDATE_RESULT 和 RETURN_STATE；在 PAY08 查看 EARLY、DUE_REPLAY 和两个 LEDGER。

在停止前，用连接到 127.0.0.1:3307/campus_runner_test 的数据库工具核验。换成本轮日志的订单 ID。完整多表查询保存在 src/test/resources/payment-timeout-ledger.sql，在末尾添加 WHERE o.id=本轮订单号即可。以下可单独确认订单 371 的到期和消费情况。

```sql
SELECT VERSION(),DATABASE(),@@port,@@SESSION.transaction_isolation;
SELECT o.id,o.order_status,o.pay_status,o.fund_status,o.version,
       t.id AS task_id,t.task_status,t.timeout_time,t.timeout_time <= NOW(3) AS due,
       m.consume_key,m.message_id,m.consume_status,m.success_time
FROM campus_order o JOIN order_timeout_task t ON t.order_id=o.id
LEFT JOIN mq_consume_record m ON m.biz_id=t.id AND m.biz_type='ORDER_TIMEOUT_TASK'
WHERE o.id=371;
SELECT event_type,operator_type,operator_id FROM order_status_log WHERE order_id=371;
```

正式实验复核脚本从实际日志提取订单号，使用新的 mysql.exe 进程读取 orders.csv 和 keys.csv 所含字段，并按每轮请求结果比对。凭据只在进程环境中使用。原始 Surefire XML 可在 logs/transaction-evidence/phase4 对应批次找到。

## Phase 4.1 在 PowerShell、IDEA 与 SQL 客户端复现

从后端根目录使用前述 JDK 21 和 Maven。沿用已配置的 3307 实例；TimeoutAdminAccess 只为两个测试表添加 INSERT 权限，用来创建合成的非超级管理员和记录操作日志。命令把新的输出保存在单独的目录中。

```powershell
& ./scripts/testing/TestMySQL.ps1 Start
try {
    & ./scripts/testing/TestMySQL.ps1 Identity
    & ./scripts/testing/TestMySQL.ps1 TimeoutAdminAccess
    & ./scripts/testing/TestMySQL.ps1 Env
    $d = New-Item -ItemType Directory ("logs/transaction-evidence/replay-41-" + (Get-Date -Format yyyyMMdd-HHmmss))
    $d0 = "logs/transaction-evidence/phase4-fix/D0-project/pom.xml"
    mvn -f $d0 "-Dtest=PaymentTimeoutRaceIntegrationTest#pf01" test *> "$d/D0.log"
    if ($LASTEXITCODE) { throw 'D0 diagnostics failed' }
    mvn "-Dtest=PaymentTimeoutRaceIntegrationTest#pf02+pf03+pf04+pf05+pf06" "-Dtimeout.fixFormal=true" test *> "$d/D1.log"
    if ($LASTEXITCODE) { throw 'D1 matrix failed' }
    & ./scripts/testing/Export-TimeoutRecoveryEvidence.ps1 -D0Log "$d/D0.log" -D1Log "$d/D1.log" -OutputDirectory "$d/ledger"
    mvn "-Dtest=PaymentTimeoutRaceIntegrationTest#pay01+pay02+pay03" "-Dpayment.formal=true" test *> "$d/payment.log"
    if ($LASTEXITCODE) { throw 'Payment matrix failed' }
    & ./scripts/testing/Export-PaymentTimeoutEvidence.ps1 -MavenLog "$d/payment.log" -OutputDirectory "$d/payment-ledger"
    mvn test *> "$d/regression.log"
    $rc = $LASTEXITCODE
    Copy-Item target/surefire-reports "$d/surefire" -Recurse
    if ($rc) { throw 'Check the archived Surefire reports' }
} finally {
    & ./scripts/testing/TestMySQL.ps1 Stop
    Get-Service MySQL80
    netstat -ano -p tcp | Select-String ':330[67]\s'
}
```

IDEA 从已运行 Env 的 PowerShell 启动。D1 在后端模块运行 PaymentTimeoutRaceIntegrationTest 的 pay08、pf02–06、pf08–10、tolerance、adminRecovery、legacyWaitingSuccess、competingScanners，以及 TimeoutRestartIntegrationTest.pf07。JUnit VM options 的 `-Dtimeout.fixFormal=true` 只用于 PF02–06 的 30 轮设置。D0 用单独的 IDEA 窗口打开已归档的 D0-project/pom.xml；运行该副本中的 pf01 会验证历史现象，运行该副本的 pay08 会保留原业务失败断言。

在已绑定 3307 的数据库客户端执行以下查询，以本轮日志的 taskId 代入。PF05 的发送失败、退避、恢复是中间状态，须结合对应 Maven 日志读取。

```sql
SELECT VERSION(),DATABASE(),@@port,@@SESSION.transaction_isolation;
SET @task=554;
SELECT t.id,t.order_id,t.timeout_time,t.task_status,t.retry_count,e.id,e.event_key,e.mq_keys,
       e.event_status,e.next_retry_time,e.published_time,e.retry_count AS publish_retries
FROM order_timeout_task t JOIN outbox_event e ON e.id=t.outbox_event_id WHERE t.id=@task;
SELECT consume_key,message_id,consume_status FROM mq_consume_record
WHERE biz_type='ORDER_TIMEOUT_TASK' AND biz_id=@task;
SELECT l.order_id,l.create_time,t.timeout_time FROM order_status_log l
JOIN order_timeout_task t ON t.order_id=l.order_id WHERE t.id=@task AND l.event_type=11;
```

## Phase 5 · Outbox 测试与独立复核

从后端模块根目录、同一 Windows 用户启动 PowerShell。每次使用新证据目录。脚本 Env 从原专用实例加载凭据；IDEA 已在其他进程运行时，先退出，或在本地临时 Run Configuration 安全注入专用环境，避免凭据写到版本控制。

```powershell
$d=New-Item -ItemType Directory ("logs/transaction-evidence/outbox-replay-"+(Get-Date -Format yyyyMMdd-HHmmss))
function Invoke-OutboxBatch([string]$name,[string[]]$options) {
    $batch=New-Item -ItemType Directory (Join-Path $d $name)
    $since=Get-Date
    mvn @options test *> "$batch/maven.log"
    $rc=$LASTEXITCODE
    Get-ChildItem target/surefire-reports -File | Where-Object LastWriteTime -ge $since | Copy-Item -Destination $batch
    if($rc){throw "See $batch/maven.log"}
}
& ./scripts/testing/TestMySQL.ps1 Start
try {
    & ./scripts/testing/TestMySQL.ps1 Identity
    & ./scripts/testing/TestMySQL.ps1 Check
    & ./scripts/testing/TestMySQL.ps1 Env
    Invoke-OutboxBatch ob01 @('-Dtest=OutboxReliabilityIntegrationTest#ob01')
    Invoke-OutboxBatch focused @('-Dtest=OutboxReliabilityIntegrationTest,TimeoutRestartIntegrationTest#ob04RestartAfterSendFailure')
    Invoke-OutboxBatch formal @('-Dtest=OutboxReliabilityIntegrationTest#faultMatrix','-Doutbox.formal=true')
    & ./scripts/testing/Export-OutboxEvidence.ps1 -MavenLog "$d/formal/maven.log" -OutputDirectory "$d/ledger"
    Invoke-OutboxBatch regression @()
} finally {
    & ./scripts/testing/TestMySQL.ps1 Stop
    Get-Service MySQL80
    netstat -ano -p tcp | Select-String ':330[67]\s'
}
```

IDEA 使用 JDK 21、后端模块 classpath，从运行过 Env 的终端打开项目。在测试类左侧运行单个 OB 方法；faultMatrix 默认各一轮，在 JUnit VM options 设置 `-Doutbox.formal=true` 后各组展开至 300 轮。重启场景选择 TimeoutRestartIntegrationTest.ob04RestartAfterSendFailure。查询连接固定为 127.0.0.1:3307 / campus_runner_test。将下面的 @oid 换成本次 OB_ROUND 的 order，OB_ROLLBACK 则按其 event 查询。锁等待只在运行中的同步窗口存在，事后查归档 OB_LOCK。

```sql
SELECT VERSION(), DATABASE(), @@port, @@SESSION.transaction_isolation;
SET @oid=1069;
SELECT t.id,t.task_status,e.id,e.event_key,e.mq_keys,e.event_status,e.retry_count,e.max_retry_count,
       e.next_retry_time,e.fail_reason,e.version,e.rocketmq_message_id
FROM order_timeout_task t JOIN outbox_event e ON e.id=t.outbox_event_id WHERE t.order_id=@oid;
SELECT m.consume_key,m.message_id,m.consume_status FROM mq_consume_record m
JOIN order_timeout_task t ON t.id=m.biz_id WHERE t.order_id=@oid AND m.biz_type='ORDER_TIMEOUT_TASK';
SELECT o.order_status,o.version,(SELECT COUNT(*) FROM order_status_log l WHERE l.order_id=o.id AND l.event_type=11) closes,
       (SELECT COUNT(*) FROM payment_record p WHERE p.order_id=o.id) payments,
       (SELECT COUNT(*) FROM order_fund_record f WHERE f.order_id=o.id) funds FROM campus_order o WHERE o.id=@oid;
```

### 真实 Broker 独立实验方案（待确认）

宿主 PATH 未找到 docker、mqnamesrv、mqbroker，未发现 Docker 服务或常见安装位置的 Desktop，检查的本地 MQ 端口没有监听。可见已有项目 VM 文件，未启动、连接或修改该 VM。当前项目实际使用 rocketmq-spring 2.3.6、经典 Java 客户端 5.3.2，生产发送适配器调用 syncSendDeliverTimeMills。生产配置提供开发 NameServer 默认地址。后续实验需要单独的本地隔离 Linux 环境或获准使用的容器运行时，进程、内存、独立磁盘目录和端口均需另行安排。

1. 在新隔离环境内使用已核验发行包的 RocketMQ 5.x，限制网络只允许实验应用和管理员访问。独立 store、日志与 brokerName；关闭自动建 Topic，确认 timerWheelEnable，设置正确的可达通告地址。可以在完全隔离的网络内部使用 9876/10911，避免将其暴露至开发网。先运行 `sh bin/mqnamesrv`，再运行 `sh bin/mqbroker -n <实验NameServer>:9876 -c <实验broker.conf>`；如选用 Local Proxy 模式加 `--enable-proxy` 并隔离其端口。用 `sh bin/mqadmin clusterList -n <实验NameServer>:9876` 核对唯一集群。实际发行版的启动参数、存储目录与可用资源须在安装前核实。[官方部署说明](https://rocketmq.apache.org/docs/deploymentOperations/01deploy/)
2. 建独立 DELAY 类型 Topic、唯一生产者组和集群消费组，例如以随机实验批次为后缀。用该版本 mqadmin updateTopic（属性 +message.type=DELAY）、updateSubGroup、topicRoute 核对配置。启动单用途 Spring 集成上下文，显式注入实验 NameServer、Topic、Tag、生产者和监听组。发消息前逐行校验**已持久化事件的 mq_topic**，为独立合成规则指定实验 Topic。仅修改监听器配置无法改写已落库的目标。限制扫描到实验事件，阻断到开发 NameServer 的网络；DB 仍走原测试身份验证。
3. 校准实验机时钟，按适配器的业务时区计算毫秒截止时间；记录 eventId、keys、发送开始、SendResult、Broker storeTimestamp、监听入口、消费提交时刻。比较目标与实际到达时间，并独立检查 3 秒业务容差。[官方延迟消息说明](https://rocketmq.apache.org/docs/featureBehavior/02delaymessage/)
4. 对正常完成和安全跳过分别核对 group offset、监听次数、消费键和终态；用专用监听边界只在首轮抛异常，观察同组后续 reconsumeTimes、消息键及消费次数。再用单独消息持续抛错，记录实际重试上限、每次间隔、进入 %DLQ%<group> 的消息和检索结果。业务 Service 返回 false 时现有监听器通常正常返回，应单列该组。使用 consumerProgress 和按键查询交叉验证。[官方消费重试说明](https://rocketmq.apache.org/docs/featureBehavior/10consumerretrypolicy/)
5. 仅停止专用 Broker；观察发送超时、事务释放及 FAILED，恢复该 Broker 后等实际退避时间，核对数据库与真实消费。再用 OB07 的 beforeCommit 探针配真实发送，保存两个实际 SendResult、按键查询与监听日志。先验证两次消息实际可见，再检查一条系统关单日志。单独归档 broker 版本、配置、实测重投、死信与耗时；本阶段的替身统计只作为对照。

安装、修改系统环境和启动上述额外服务均待用户确认。

## Phase 5.1 · 独立复现

使用上一节同一后端模块、PowerShell、JDK 21。先确认原实例 UUID、3307 和 campus_runner_test。新建输出目录保留每次的控制台与 Surefire 原件；独立副本的报告在副本自己的 target 下。

```powershell
$d=New-Item -Type Directory ("logs/transaction-evidence/os-replay-"+(Get-Date -Format yyyyMMdd-HHmmss))
$baseline='logs/transaction-evidence/phase5-fix/S0-project'
function Run-OS([string]$name,[string]$project,[string[]]$options) {
    $batch=New-Item -Type Directory (Join-Path $d $name)
    $since=Get-Date
    mvn -f "$project/pom.xml" @options test *> "$batch/maven.log"
    $rc=$LASTEXITCODE
    Get-ChildItem "$project/target/surefire-reports" -File | Where-Object LastWriteTime -ge $since | Copy-Item -Destination $batch
    if($rc){throw "See $batch/maven.log"}
}
& ./scripts/testing/TestMySQL.ps1 Start
try {
    & ./scripts/testing/TestMySQL.ps1 Identity
    & ./scripts/testing/TestMySQL.ps1 Check
    & ./scripts/testing/TestMySQL.ps1 Env
    Run-OS S0 $baseline @('-Dtest=OutboxSendStatusIntegrationTest#statusThenRecovery,OutboxReliabilityIntegrationTest#nonOkSendStatusDiagnostic','-Doutbox.statusRounds=20')
    Run-OS S1 . @('-Dtest=OutboxSendStatusIntegrationTest,OutboxReliabilityIntegrationTest#ob02AndOb03+earlyConsumerWaitsForInFlightPublisher+nonOkSendStatusDiagnostic,TimeoutRestartIntegrationTest,PaymentTimeoutRaceIntegrationTest#pf02+pf03+pf04+pf05+pf06','-Doutbox.statusRounds=20')
    Run-OS pool . @('-Dtest=OutboxPoolOccupancyIntegrationTest')
    Run-OS regression . @()
} finally {
    & ./scripts/testing/TestMySQL.ps1 Stop
    Get-Service MySQL80
    netstat -ano -p tcp | Select-String ':330[67]\s'
}
```

IDEA 从已执行 Env 的 PowerShell 启动，单独打开 S0 副本的 pom 或当前后端模块。在 JUnit 配置运行 OutboxSendStatusIntegrationTest，VM options 填 `-Doutbox.statusRounds=20`。资源档运行 OutboxPoolOccupancyIntegrationTest.poolOccupation。按 OS_ROUND 的 event/task/order 找同轮 OS_FAILURE 和 OB_RECEIPT；在 3307 的 SQL 客户端执行 phase5-fix/verify.sql 可查询此次归档的 120 笔终态。复现新批次时用新事件 ID 替换 IN 清单。中间状态在事件恢复后会被覆盖，应结合 OS_FAILURE 查看 fail_reason、next_retry_time 和第一次模拟接收 ID。AC04 失败后先运行 TestMySQL.ps1 Deadlock 留存最新图，再执行 `mvn "-Dtest=OrderAcceptConcurrencyIntegrationTest#ac04" test`。

真实 Broker 仍按 Phase 5 的隔离方案另行验证。在独立环境记录实际客户端与服务端版本、同步或异步刷盘、主从或其他复制模式及要求的确认副本数。核验 Timer 消息、消费组重试次数、间隔和 Broker DLQ；将四种状态与 Broker 日志、可查询消息和重启后是否仍可读关联。监听器对部分 Service 失败只记日志并正常返回，须实际核对 offset、ACK、重投与任务补偿。项目客户端配置无法推导实际 Broker 持久化策略。

## Phase 5.2 · Windows 复现

在后端根目录运行。每个批次用新目录保存 Maven 日志、Surefire、DDL/索引、状态分布、执行计划、最新死锁图与本窗口新增错误日志。脚本先通过原启动器确认 3307 身份，使用该实例私有管理通道临时开启 innodb_print_all_deadlocks，finally 恢复原值、停止实例并检查 3306。

```powershell
$run="logs/transaction-evidence/phase5-deadlock/replay-"+(Get-Date -Format yyyyMMdd-HHmmss)
& ./scripts/testing/Test-AcceptDeadlock.ps1 -Batch ac04 -OutputDirectory "$run/natural"
# 有死锁时本批返回非零，保留该报告，再独立运行对照。
& ./scripts/testing/Test-AcceptDeadlock.ps1 -Batch diagnostic -OutputDirectory "$run/controlled"
& ./scripts/testing/Test-AcceptDeadlock.ps1 -Batch regression -OutputDirectory "$run/regression"
```

IDEA 可从执行过 TestMySQL.ps1 Start、Identity、Env 的 PowerShell 打开后端模块，运行 AcceptCrossTableDeadlockTest.sameOrder，结束执行 Stop；需要全死锁日志时使用上面的包装脚本。查看 DL_SNAPSHOT 的真实绑定参数与 EXPLAIN，DL_EDGE 的双方连接、事务、索引和锁数据，DL_RESULT 的 JDBC 厂商码。mysql-window.log 从起始字节偏移读取；最新图在重启或后续死锁后可能为空或被替换，因此应按订单号、runner、时间、事务和 SQL 匹配。不要仅凭 latest-after.txt 是否存在判断本窗口发生了死锁。

## Phase 5.2 最终对照的独立复现

从后端根目录运行 PowerShell，使用新的输出目录保存每次实验。包装脚本启动及识别 3307、开启本窗口死锁记录、调用 Maven、保存 Surefire、恢复日志开关并停机。L0 矩阵出现 1213 时，Maven 将保留非零退出码。先查看原始 XML 和 ledger，再执行下一条命令。

```powershell
$run = '.\scripts\testing\Test-AcceptDeadlock.ps1'
$archive = '.\logs\transaction-evidence\phase5-deadlock\final-fix'
$trial = Join-Path $archive ('replay-' + (Get-Date -Format yyyyMMdd-HHmmss))
& $run -Project "$archive/L0-project" -Batch matrix -OutputDirectory "$trial/L0-matrix"
& $run -Project "$archive/L0-project" -Batch diagnostic -OutputDirectory "$trial/L0-controlled"
& $run -Batch matrix -OutputDirectory "$trial/L1-matrix"
& $run -Batch production -OutputDirectory "$trial/L1-controlled"
& $run -Batch regression -OutputDirectory "$trial/L1-regression"
```

matrix 调用 `mvn "-Dtest=OrderAcceptConcurrencyIntegrationTest#ac04" "-Daccept.formal=true" test`；production 运行 ProductionAcceptPlanTest；regression 执行无测试过滤的 mvn test。每组 ledger 的 rounds.csv 给出每轮分类和平均/P95，samples.csv 保存每个请求，orders.csv 与 profiles.csv 来自独立 mysql.exe。查看 DL_SNAPSHOT、DL_EDGE、DL_RESULT 可关联计划、绑定 SQL、锁模式、事务和连接编号。mysql-window.log 保存该窗口增量。先前已确认的死锁图仍在各自历史目录。

IDEA 选择 JDK 21。手工模式先依次运行 `.\scripts\testing\TestMySQL.ps1 Start`、`.\scripts\testing\TestMySQL.ps1 Identity`、`.\scripts\testing\TestMySQL.ps1 Env`，在继承该终端环境的新 IDEA 进程中打开后端 pom。运行 ProductionAcceptPlanTest 可检查无 SQL 替换的生产路径。运行 OrderAcceptConcurrencyIntegrationTest.ac04 时添加 VM option `-Daccept.formal=true`。测试结束运行 `.\scripts\testing\TestMySQL.ps1 Stop`。用 `Get-Service MySQL80` 与 `Get-NetTCPConnection -State Listen -LocalPort 3306` 核对开发服务。

数据库客户端使用测试账号连接 127.0.0.1:3307/campus_runner_test。先核对身份，再将下列变量设为本次 DL_SNAPSHOT 中的键，对比有无提示的 EXPLAIN（删除第一条 EXPLAIN 中的 FORCE INDEX 子句即可得到原 SQL 的计划）。EXPLAIN 不提交 UPDATE。逐轮对账 SQL 原文位于 scripts/testing/Export-AcceptEvidence.ps1。

```sql
SELECT DATABASE(),@@port,@@server_uuid,@@session.transaction_isolation;
SHOW INDEX FROM idempotent_record;
SET @k = '替换为本轮胜者幂等键';
EXPLAIN UPDATE idempotent_record FORCE INDEX (uk_idempotent_key)
 SET process_status=1,response_body='{}',update_user=1,update_time=NOW(3)
 WHERE idempotent_key=@k AND process_status=0 AND deleted=0;
EXPLAIN SELECT * FROM idempotent_record WHERE deleted=0 AND process_status=0 ORDER BY id DESC LIMIT 20;
SELECT id,process_status,response_body FROM idempotent_record WHERE idempotent_key=@k;
```
