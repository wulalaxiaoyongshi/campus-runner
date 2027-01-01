[CmdletBinding()]
param([Parameter(Mandatory)][ValidateSet('Start','Stop','Identity','InitSchema','OrderAccess','CancelAccess','AcceptAccess','PaymentTimeoutAccess','TimeoutAdminAccess','Deadlock','Check','Env','Query')][string]$Action)
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$state = Join-Path $env:LOCALAPPDATA 'CampusRunner\OrderConsistencyMySQL'
$data = Join-Path $state 'data'
$ini = Join-Path $state 'my.ini'
$pidFile = Join-Path $state 'mysql.pid'
$ready = Join-Path $state 'provisioned'
$dump = Join-Path $repo 'campus_runner_schema.sql'
$fingerprint = '8AFEE48CAEB727C3E96EBE25E75E497B39D3D957BAC52B3574CE23F9DDAE9473'
$schema = 'campus_runner_test'
$app = 'campus_tx_test'
$utf8 = New-Object System.Text.UTF8Encoding($false)
$mysql = (Get-Command mysql.exe -CommandType Application).Source
$server = Join-Path (Split-Path $mysql) 'mysqld.exe'
$port = 3307
$core = "'idempotent_record','campus_order','payment_record','order_fund_record','runner_profile','price_quote','order_timeout_rule','order_timeout_task','outbox_event','mq_consume_record','order_status_log'"

function Get-Secret([string]$name, [switch]$Create) {
    $path = Join-Path $state "$name.dpapi"
    if (!(Test-Path -LiteralPath $path)) {
        if (!$Create) { throw "Missing Windows user credential: $path" }
        $bytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
        $secure = ConvertTo-SecureString ([Convert]::ToBase64String($bytes)) -AsPlainText -Force
        [IO.File]::WriteAllText($path, ($secure | ConvertFrom-SecureString))
    }
    $secure = ConvertTo-SecureString ([IO.File]::ReadAllText($path))
    return ([Net.NetworkCredential]::new('', $secure)).Password
}

# SQL goes over stdin; credentials never appear in process arguments.
function Invoke-Sql([string]$sql, [string]$user, [string]$password, [string]$db='', [string]$memory='') {
    if ($user -eq 'root' -and !$memory) { $memory = 'CampusTxAdmin' + (Get-InstanceId) }
    $transport = if ($memory) { "--protocol=MEMORY --shared-memory-base-name=$memory" } else { "--protocol=TCP --host=127.0.0.1 --port=$port" }
    $info = New-Object Diagnostics.ProcessStartInfo
    $info.FileName = $mysql
    $info.Arguments = "--no-defaults $transport --user=$user --batch --skip-column-names --raw --default-character-set=utf8mb4 --connect-timeout=2 $db"
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardInput = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $info.StandardOutputEncoding = $utf8
    $info.StandardErrorEncoding = $utf8
    $info.EnvironmentVariables['MYSQL_PWD'] = $password
    $info.EnvironmentVariables['MYSQL_TEST_LOGIN_FILE'] = (Join-Path $state 'no-login-path')
    $proc = [Diagnostics.Process]::Start($info)
    try {
        $stdout = $proc.StandardOutput.ReadToEndAsync()
        $stderr = $proc.StandardError.ReadToEndAsync()
        $payload = $utf8.GetBytes($sql + [Environment]::NewLine)
        $proc.StandardInput.BaseStream.Write($payload,0,$payload.Length)
        $proc.StandardInput.Close()
        $proc.WaitForExit()
        if ($proc.ExitCode -ne 0) {
            $err = $stderr.Result
            if ($sql -match '(?i)IDENTIFIED BY') { $err = [regex]::Match($err,'ERROR \d+ \([A-Z0-9]+\)').Value }
            throw "mysql failed ($($proc.ExitCode)): $err"
        }
        return $stdout.Result.TrimEnd()
    } finally { $proc.Dispose() }
}

function Get-InstanceId {
    $line = Select-String -LiteralPath (Join-Path $data 'auto.cnf') -Pattern '^server-uuid=([a-fA-F0-9-]{36})$'
    if (!$line) { throw 'Missing instance UUID' }
    $line.Matches[0].Groups[1].Value
}
function Assert-Instance([string]$user,[string]$pass,[string]$db='', [string]$memory='') {
    $values = (Invoke-Sql 'SELECT @@server_uuid, @@datadir, @@port, IFNULL(DATABASE(),"-"), @@bind_address' $user $pass $db $memory) -split "\t"
    $actual = [IO.Path]::GetFullPath($values[1]).TrimEnd('\','/')
    if ($values[0] -ne (Get-InstanceId) -or $actual -ne $data -or (!$memory -and $values[2] -ne "$port") -or ($db -and $values[3] -ne $db) -or $values[4] -ne '127.0.0.1') { throw 'Refusing unexpected database identity' }
}
function Get-TestProcess {
    if (!(Test-Path $pidFile)) { return }
    $processId = [int]([IO.File]::ReadAllText($pidFile).Trim())
    $process = Get-Process -Id $processId -ErrorAction SilentlyContinue
    if ($process -and $process.Path -ne $server) { throw 'Unexpected PID file owner' }
    return $process
}
function Wait-Ready($process,[string]$pass,[string]$memory='') {
    for ($i=0; $i -lt 60; $i++) {
        if ($process.HasExited) { throw "Test mysqld exited. Inspect $state\mysql.err" }
        try { Assert-Instance root $pass '' $memory; return } catch { $lastError = $_ }
        Start-Sleep -Milliseconds 500
    }
    throw "Test instance readiness failed: $lastError"
}
function Start-TestServer([string[]]$extra=@()) {
    Start-Process -FilePath $server -ArgumentList (@("--defaults-file=`"$ini`"") + $extra) -WindowStyle Hidden -PassThru
}
function Initialize-Instance {
    if (!(Test-Path $state)) { [void](New-Item -ItemType Directory -Force $state) }
    $pathSql = $state.Replace('\','/')
    $settings = @"
[mysqld]
datadir="$pathSql/data"
pid-file="$pathSql/mysql.pid"
log-error="$pathSql/mysql.err"
bind-address=127.0.0.1
port=3307
mysqlx=OFF
skip-log-bin
skip-name-resolve
general-log=OFF
slow-query-log=OFF
character-set-server=utf8mb4
collation-server=utf8mb4_0900_ai_ci
"@
    if (Test-Path $ini) {
        if ([IO.File]::ReadAllText($ini) -ne $settings) { throw 'Unexpected contents of private my.ini' }
    } else { [IO.File]::WriteAllText($ini,$settings,$utf8) }
    if (!(Test-Path $data)) {
        if (Test-Path $ready) { throw 'Provisioned data directory is missing; refusing reinitialization' }
        & $server "--defaults-file=$ini" --initialize-insecure
        if ($LASTEXITCODE -ne 0) { throw "Initialize failed. See $state\mysql.err" }
    }
    if (!(Test-Path (Join-Path $data 'auto.cnf'))) { throw 'Incomplete data directory; inspect it before recovery' }
    if (Test-Path $ready) {
        if ([IO.File]::ReadAllText($ready) -ne (Get-InstanceId)) { throw 'Provisioned UUID mismatch' }
        return
    }
    if (Get-TestProcess) { throw 'Unfinished bootstrap process; inspect before restarting' }
    $rootPass = Get-Secret root -Create
    $testPass = Get-Secret tester -Create
    $memory = 'CampusTx' + [Guid]::NewGuid().ToString('N')
    $boot = Start-TestServer @('--skip-networking','--shared-memory',"--shared-memory-base-name=$memory")
    # Recovery after password was set but the marker was not persisted.
    $login = ''
    for ($i=0; $i -lt 60; $i++) {
        if ($boot.HasExited) { throw "Bootstrap exited: $state\mysql.err" }
        try { Assert-Instance root '' '' $memory; break } catch {}
        try { Assert-Instance root $rootPass '' $memory; $login=$rootPass; break } catch {}
        Start-Sleep -Milliseconds 500
    }
    Assert-Instance root $login '' $memory
    [void](Invoke-Sql "ALTER USER 'root'@'localhost' IDENTIFIED BY '$rootPass';" root $login '' $memory)
    [void](Invoke-Sql "CREATE DATABASE IF NOT EXISTS $schema CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS '$app'@'127.0.0.1' IDENTIFIED BY '$testPass';" root $rootPass '' $memory)
    [void](Invoke-Sql 'SHUTDOWN' root $rootPass '' $memory)
    if (!$boot.WaitForExit(30000)) { throw 'Bootstrap shutdown timeout' }
    [IO.File]::WriteAllText($ready,(Get-InstanceId))
}
function Get-SnapshotTables {
    if ((Get-FileHash -LiteralPath $dump).Hash -ne $fingerprint) { throw 'Snapshot hash mismatch; audit the replacement before importing' }
    $source = [IO.File]::ReadAllText($dump)
    $tables = [ordered]@{}
    foreach ($match in [regex]::Matches($source,'(?ms)^CREATE TABLE \x60([a-z0-9_]+)\x60\s*\(.*?^\) ENGINE = InnoDB[^\r\n]*;(?=\r?$)')) {
        $ddl = $match.Value -replace '(?im)^(\) ENGINE = InnoDB.*?) AUTO_INCREMENT = \d+', '$1'
        $tables.Add($match.Groups[1].Value,$ddl)
    }
    if ($tables.Count -ne 101) { throw 'Expected 101 reviewed InnoDB table definitions' }
    $tables
}
function Initialize-Schema($rootPass) {
    $tables = Get-SnapshotTables
    Assert-Instance root $rootPass $schema
    $existing = (Invoke-Sql 'SHOW TABLES' root $rootPass $schema) -split '\r?\n' | Where-Object { $_ }
    if (@($existing | Where-Object { !$tables.Contains($_) }).Count) { throw 'Unexpected tables in private schema' }
    $ddl = @($tables.Keys | Where-Object { $_ -notin $existing } | ForEach-Object { $tables[$_] })
    if ($ddl.Count) { [void](Invoke-Sql ($ddl -join [Environment]::NewLine) root $rootPass $schema) }
    $seed = [IO.File]::ReadAllText((Join-Path $PSScriptRoot 'timeout-rule.sql'))
    [void](Invoke-Sql $seed root $rootPass $schema)
    $matched = Invoke-Sql "SELECT COUNT(*) FROM order_timeout_rule WHERE rule_code='WAIT_PAY_AUTO_CLOSE'
      AND deleted=0 AND trigger_order_status=0 AND trigger_pay_status=0 AND trigger_fund_status=0
      AND timeout_minutes=15 AND rule_status=1 AND timeout_action=1 AND max_retry_count=5" root $rootPass $schema
    if ($matched -ne '1') { throw 'Existing wait-pay rule differs; preserved for inspection' }
    # In database-level GRANTs an underscore is a wildcard unless partial_revokes is enabled.
    $grantedDb = if ((Invoke-Sql 'SELECT @@partial_revokes' root $rootPass) -eq '1') { $schema } else { $schema.Replace('_','\_') }
    [void](Invoke-Sql "GRANT SELECT ON ``$grantedDb``.* TO '$app'@'127.0.0.1';
GRANT INSERT, UPDATE ON $schema.idempotent_record TO '$app'@'127.0.0.1';" root $rootPass)
    if ($grantedDb -ne $schema -and (Invoke-Sql "SELECT COUNT(*) FROM mysql.db WHERE Db='$schema' AND User='$app' AND Host='127.0.0.1' AND Select_priv='Y'" root $rootPass) -eq '1') {
        [void](Invoke-Sql "REVOKE SELECT ON $schema.* FROM '$app'@'127.0.0.1'" root $rootPass)
    }
    Write-Output "Created $($ddl.Count) tables; expected total $($tables.Count)."
}
# Serialize lifecycle operations across PowerShell processes.
$mutex = New-Object Threading.Mutex($false,'Local\CampusRunnerTxMySQL3307')
$locked = $false
try {
    try { $locked = $mutex.WaitOne(0) } catch [Threading.AbandonedMutexException] { $locked=$true }
    if (!$locked) { throw 'Another test instance management command is active' }
    if ($Action -eq 'Start') {
        if (!(Get-TestProcess) -and 3307 -in [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners().Port) { throw 'Port 3307 is occupied' }
        Initialize-Instance
        $rootPass = Get-Secret root
        $proc = Get-TestProcess
        if (!$proc) { $proc = Start-TestServer @('--shared-memory',("--shared-memory-base-name=CampusTxAdmin" + (Get-InstanceId))) }
        Wait-Ready $proc $rootPass
        Write-Output "Ready 127.0.0.1:3307 PID=$((Get-TestProcess).Id) UUID=$(Get-InstanceId)"
    } elseif ($Action -eq 'Stop') {
        $proc = Get-TestProcess
        if ($proc) {
            $pass = Get-Secret root
            Assert-Instance root $pass
            [void](Invoke-Sql 'SHUTDOWN' root $pass)
            if (!$proc.WaitForExit(30000)) { throw 'Shutdown timeout' }
        }
        Write-Output 'Private test instance stopped.'
    } elseif ($Action -eq 'Identity') {
        $pass = Get-Secret root
        Assert-Instance root $pass $schema
        Invoke-Sql 'SELECT VERSION(),DATABASE(),@@port,@@datadir,@@server_uuid,@@bind_address' root $pass $schema
    } elseif ($Action -eq 'Deadlock') {
        $pass = Get-Secret root
        Assert-Instance root $pass $schema
        $status = Invoke-Sql 'SHOW ENGINE INNODB STATUS' root $pass $schema
        [regex]::Match($status,'(?s)LATEST DETECTED DEADLOCK.*?WE ROLL BACK TRANSACTION \(\d+\)').Value
    } elseif ($Action -eq 'OrderAccess') {
        $pass = Get-Secret root
        Assert-Instance root $pass $schema
        foreach ($table in 'sys_user','category','campus_location_dict','order_status_log','payment_record','order_fund_record') {
            [void](Invoke-Sql "GRANT INSERT ON $schema.$table TO '$app'@'127.0.0.1'" root $pass)
        }
        foreach ($table in 'campus_order','price_quote','order_timeout_task','outbox_event') {
            [void](Invoke-Sql "GRANT INSERT,UPDATE ON $schema.$table TO '$app'@'127.0.0.1'" root $pass)
        }
        foreach ($table in 'data_locks','data_lock_waits','threads') {
            [void](Invoke-Sql "GRANT SELECT ON performance_schema.$table TO '$app'@'127.0.0.1'" root $pass)
        }
    } elseif ($Action -eq 'CancelAccess') {
        $pass = Get-Secret root
        Assert-Instance root $pass $schema
        foreach ($table in 'order_cancel_request','refund_record') {
            [void](Invoke-Sql "GRANT INSERT ON $schema.$table TO '$app'@'127.0.0.1'" root $pass)
        }
    } elseif ($Action -eq 'TimeoutAdminAccess') {
        $pass = Get-Secret root
        Assert-Instance root $pass $schema
        foreach ($table in 'admin_user','admin_operation_log') {
            [void](Invoke-Sql "GRANT INSERT ON $schema.$table TO '$app'@'127.0.0.1'" root $pass)
        }
    } elseif ($Action -eq 'PaymentTimeoutAccess') {
        $pass = Get-Secret root
        Assert-Instance root $pass $schema
        foreach ($table in 'mq_consume_record','business_alert') {
            [void](Invoke-Sql "GRANT INSERT,UPDATE ON $schema.$table TO '$app'@'127.0.0.1'" root $pass)
        }
    } elseif ($Action -eq 'AcceptAccess') {
        $pass = Get-Secret root
        Assert-Instance root $pass $schema
        [void](Invoke-Sql 'CREATE TABLE IF NOT EXISTS it_accept_control (id CHAR(36) PRIMARY KEY, version INT NOT NULL DEFAULT 0, status INT NOT NULL DEFAULT 1, runner_id BIGINT NULL, pay_status INT NOT NULL DEFAULT 1, fund_status INT NOT NULL DEFAULT 1, note INT NOT NULL DEFAULT 0) ENGINE=InnoDB' root $pass $schema)
        foreach ($table in 'runner_profile','runner_order_recommendation','it_accept_control') {
            [void](Invoke-Sql "GRANT INSERT,UPDATE ON $schema.$table TO '$app'@'127.0.0.1'" root $pass)
        }
        [void](Invoke-Sql "GRANT UPDATE ON $schema.order_fund_record TO '$app'@'127.0.0.1'" root $pass)
    } elseif ($Action -eq 'InitSchema') { Initialize-Schema (Get-Secret root) }
    else {
        $pass = Get-Secret tester
        Assert-Instance $app $pass $schema
        if ($Action -eq 'Env') {
            $env:TX_TEST_MYSQL_PASSWORD = $pass
            Write-Output 'Test credential loaded into this PowerShell process.'
        } elseif ($Action -eq 'Query') {
            Invoke-Sql "SELECT idempotent_key,process_status,response_body FROM idempotent_record WHERE idempotent_key LIKE 'smoke:%' ORDER BY id;" $app $pass $schema
        } else {
            Invoke-Sql "SELECT VERSION(),DATABASE(),@@port,@@datadir,@@server_uuid,@@SESSION.transaction_isolation,CURRENT_USER();
SHOW CREATE TABLE idempotent_record;
SHOW INDEX FROM idempotent_record;
SELECT table_name,engine FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name IN ($core) ORDER BY table_name;
SELECT table_name,index_name,GROUP_CONCAT(column_name ORDER BY seq_in_index) FROM information_schema.statistics WHERE table_schema=DATABASE() AND non_unique=0 AND table_name IN ($core) GROUP BY table_name,index_name ORDER BY table_name,index_name;
SELECT COUNT(*) AS tables_total FROM information_schema.tables WHERE table_schema=DATABASE();
SELECT rule_code,timeout_minutes,timeout_action,rule_status FROM order_timeout_rule;
SELECT 'sys_user/orders/payments/funds/flyway_history',(SELECT COUNT(*) FROM sys_user),(SELECT COUNT(*) FROM campus_order),(SELECT COUNT(*) FROM payment_record),(SELECT COUNT(*) FROM order_fund_record),(SELECT COUNT(*) FROM flyway_schema_history);
SHOW GRANTS;" $app $pass $schema
        }
    }
} finally { if ($locked) { $mutex.ReleaseMutex() }; $mutex.Dispose() }
