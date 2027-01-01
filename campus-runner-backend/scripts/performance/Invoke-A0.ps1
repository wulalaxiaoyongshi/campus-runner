#requires -Version 7.2
[CmdletBinding()]
param([ValidateSet('Check','Smoke','Serve','Probe','Pilot','Matrix','Write','Trades','Rates','Hot','HotMore','Repeat','Original74','Fixed74','Hot74','Gov74')][string]$Mode='Check',
      [ValidateSet('A0','A1','A2','A3')][string]$Arm='A0',
      [ValidateSet('hot','tune','mix','resume','extend','final','closeout','queue')][string]$Suite='hot',
      [ValidateSet(0,32,64,92)][int]$MaxWaiters=0,[ValidateRange(0,10000)][int]$WaitMs=0,
      [ValidateRange(1,19)][int]$Permits=8,[int]$Qps=100,[int]$Inflight=64,
      [ValidateSet(100,200,500,1000)][int]$MaxClients=200,
      [int]$CommandMs=600,[int]$LeaseMs=30000,[switch]$BatchRecommendations,
      [string]$JMeterHome='D:\Softwares\apache-jmeter-5.6.3',
      [switch]$Compiled)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/Invoke-Guest.ps1" -QueueCache:($Suite -eq 'queue')
Set-Location $root
$run=Join-Path $logs ("a0-"+(Get-Date -Format yyyyMMdd-HHmmss-fff))
$baseline=$Mode -notin 'Check','Smoke','Serve'
if($baseline){$run=Join-Path $logs ("baseline/"+$Mode+"-"+(Get-Date -Format yyyyMMdd-HHmmss-fff))}
$phase74=$Mode.EndsWith('74')
$schema='campus_runner_perf'
$slot='0'
$priorLog=$null
if($phase74){
    $group=if($Mode -eq 'Original74'){'A0-original'}else{'A0-fixed'}
    $run=Join-Path $logs ("phase74/$group/"+$Mode+"-"+(Get-Date -Format yyyyMMdd-HHmmss-fff))
}
$govern=$Mode -eq 'Gov74'
$queueSuite=$Suite -eq 'queue'
$closing=$Suite -in 'closeout','queue'
if($queueSuite){
    if($Permits -ne 8 -or $Inflight -ne 128 -or $Qps -ne 150 -or (($MaxWaiters -eq 0) -ne ($WaitMs -eq 0))){throw 'Expected 8/150/128 and paired wait settings'}
} elseif ($MaxWaiters -or $WaitMs){throw 'Queue controls require -Suite queue'}
if($closing -and (!$govern -or $Arm -ne 'A3' -or !$BatchRecommendations -or $Permits -notin 8,12)){throw 'Expected guarded A3 comparison'}
if($govern){
    $folder=if($queueSuite){'queue'}elseif($closing){'closeout'}else{'phase89'}
    $run=Join-Path $root ("logs/performance/$folder/"+$Arm+"-"+$Suite+"-"+(Get-Date -Format yyyyMMdd-HHmmss-fff))
}
$null=New-Item -ItemType Directory -Path $run
if($govern){[pscustomobject]@{arm=$Arm;suite=$Suite;maxWaiters=$MaxWaiters;waitMs=$WaitMs;batch=$BatchRecommendations.IsPresent;permits=$Permits;qps=$Qps;inflight=$Inflight;timeoutMs=$CommandMs;leaseMs=$LeaseMs}|ConvertTo-Json|Set-Content "$run/settings.json"}
if($govern){$BatchRecommendations.IsPresent.ToString().ToLowerInvariant()|Set-Content "$run/batch.txt"}
"Evidence $run"
function Save-LocalStats($stage){
    $os=Get-CimInstance Win32_OperatingSystem
    $free=[int]($os.FreePhysicalMemory/1024)
    $cpu=(Get-CimInstance Win32_Processor | Measure-Object LoadPercentage -Average).Average
    [pscustomobject]@{time=(Get-Date).ToString('o');stage=$stage;freeMiB=$free;cpuPercent=$cpu;
        backendRSSMiB=if($backend){[int]((Get-Process -Id $backend.Id).WorkingSet64/1MB)}} |
        Export-Csv "$run/host.csv" -Append
    if ($stage -eq 'initial' -and $free -lt 2048){throw 'Low host memory'}
}
function Start-A0Child($exe,$arguments,$vars,$name){
    $p=[Diagnostics.ProcessStartInfo]::new()
    $p.FileName=if ($exe -eq 'java.exe'){(Resolve-Path "$env:JAVA_HOME/bin/java.exe").Path}else{(Get-Command $exe).Source}
    $p.WorkingDirectory=$root
    $p.UseShellExecute=$false
    $p.CreateNoWindow=$true
    $p.RedirectStandardOutput=$true
    $p.RedirectStandardError=$true
    foreach ($arg in $arguments){ $p.ArgumentList.Add($arg) }
    foreach ($k in @($p.Environment.Keys)){
        if ($k -match '^(SPRING_|JAVA_TOOL_OPTIONS|_JAVA_OPTIONS|JDK_JAVA_OPTIONS|MYSQL_|REDIS_|CAMPUS_|A0_)'){ $null=$p.Environment.Remove($k) }
    }
    foreach($k in $vars.Keys){$p.Environment[$k]=$vars[$k]}
    if($govern -and $name -in 'spring','baseline'){
        $p.Environment['A0_BATCH']=$BatchRecommendations.IsPresent.ToString().ToLowerInvariant()
        $p.Environment['A0_MAX']=[string]$MaxClients
        foreach($item in @{ARM=$Arm;SUITE=$Suite;WAIT_MS=$WaitMs;WAITERS=$MaxWaiters;PERMITS=$Permits;QPS=$Qps;INFLIGHT=$Inflight;TIMEOUT=$CommandMs;LEASE=$LeaseMs}.GetEnumerator()){
            $p.Environment['A0_'+$item.Key]=[string]$item.Value
        }
    }
    $proc=[Diagnostics.Process]::Start($p)
    foreach($stream in 'StandardOutput','StandardError'){
        $file=[IO.File]::Create("$run/$name-$stream.log")
        $copies.Add(@($proc.$stream.BaseStream.CopyToAsync($file),$file))
    }
    return $proc
}
function Assert-A0Port($proc,$port){
    $listeners=@(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
    $listeners | Select-Object LocalAddress,LocalPort,OwningProcess,@{n='expected';e={$proc.Id}} | Export-Csv "$run/listeners.csv" -Append
    if ($proc.HasExited -or $listeners.Count -ne 1 -or $listeners[0].OwningProcess -ne $proc.Id -or $listeners[0].LocalAddress -ne '127.0.0.1'){
        throw "Unverified listener $port"
    }
}
function Invoke-A0Sql([string]$query){
    $prev=$env:MYSQL_PWD
    try {
        $env:MYSQL_PWD=$auth[1]
        $query="SET SESSION time_zone='+08:00';`n"+$query
        $rows=@($query | mysql.exe --no-defaults --protocol=TCP --host=127.0.0.1 --port=13307 --user=campus_perf --database=$schema --batch --raw --skip-column-names --default-character-set=utf8mb4 --connect-timeout=5)
        if($LASTEXITCODE){ throw 'Independent SQL failed' }
        $rows
    } finally { $env:MYSQL_PWD=$prev }
}
function Save-A0Metrics($stage){
    $metrics=(Invoke-WebRequest -NoProxy -Uri "$url/actuator/prometheus" -TimeoutSec 10).Content
    if ($metrics -is [byte[]]){$metrics=[Text.Encoding]::UTF8.GetString($metrics)}
    $metrics | Set-Content "$run/$stage.prom"
    foreach ($metric in 'tomcat_threads_busy_threads','hikaricp_connections_active','jvm_memory_used_bytes','http_server_requests_seconds_count'){
        if ($metrics -notmatch "(?m)^$metric"){ throw "Missing $metric" }
    }
    Save-LocalStats $stage
    Invoke-A0Sql "SELECT COUNT(*),COALESCE(SUM(event_status=0),0),COALESCE(SUM(OCTET_LENGTH(event_payload)),0) FROM outbox_event; SELECT SUM(data_length+index_length) FROM information_schema.tables WHERE table_schema=DATABASE();" | Set-Content "$run/$stage-size.tsv"
}
function Start-CompetitionTunnel([string]$tag){
    if(Get-NetTCPConnection -State Listen -LocalPort 16382 -ErrorAction SilentlyContinue){throw 'Occupied port 16382'}
    $child=Start-A0Child ssh.exe ($sshOptions+@('-N','-o','ExitOnForwardFailure=yes','-L','127.0.0.1:16382:127.0.0.1:6380',$guest)) @{} $tag
    try {
        for($i=0;$i -lt 30 -and !$child.HasExited;$i++){
            if((Get-NetTCPConnection -State Listen -LocalPort 16382 -ErrorAction SilentlyContinue).OwningProcess -eq $child.Id){break}
            Start-Sleep -Milliseconds 500
        }
        Assert-A0Port $child 16382
        return $child
    } catch { if(!$child.HasExited){$child.Kill()};throw }
}
$backend=$tunnel=$competition=$null
$copies=[Collections.Generic.List[object]]::new()
$url='http://127.0.0.1:8088'
try {
    Save-LocalStats initial
    if (Get-NetTCPConnection -State Listen | Where-Object LocalPort -in 8088,13307,16380){ throw 'Local port in use' }
    $cpXml='target/surefire-reports/TEST-com.campus.runner.modules.ai.support.AiOrderSlotResolverTest.xml'
    if (!(Test-Path $cpXml)){
        mvn -o -q '-Dtest=AiOrderSlotResolverTest' test
        if($LASTEXITCODE){throw 'Could not prepare Maven test classpath'}
    } elseif (!$Compiled){
        mvn -o -q test-compile
        if($LASTEXITCODE){throw 'Compilation failed'}
    }
    $cp=(([xml](Get-Content -Raw $cpXml)).testsuite.properties.property | Where-Object name -eq 'java.class.path').value
    if (!$cp.StartsWith("$root\target\test-classes;$root\target\classes;") -or ($cp.Split(';') | Where-Object {!(Test-Path -LiteralPath $_)})){ throw 'Stale Maven classpath' }
    $classes="$root/target/classes"
    if($phase74){
        if($Mode -eq 'Original74'){
            $classes="$logs/phase74/A0-original/classes"
            $actual=@(Get-ChildItem $classes -Recurse -File | Get-FileHash | ForEach-Object Hash | Sort-Object)
            if(($actual -join ',') -ne '49B01A122A86010C29E8E3DDF0DAEFC04C3B191941BAFFFDD1F3419F4F4B17F3,AFBE61CBEDADCC3DEF8DE3AD6DDDACBD3A2A8D14AEB393A366EB7D6DE94F8F93,C14CA092695DEE12F6D13D757B0F82B9AEB1DD519564E9B10C2581C948C56B46,FF941F9AA1747658318997DE233E012FBD9DE31A7B4598CD273ACF142E82C85A'){throw 'Original bytecode mismatch'}
            $cp=$classes+';'+$cp
        }
        Get-ChildItem "$classes/com/campus/runner/modules/timeout" -Recurse -File |
            Where-Object Name -in 'OrderTimeoutTaskCreateServiceImpl.class','OrderTimeoutTaskMapper.class','OutboxEventCreateServiceImpl.class','OutboxEventMapper.class' |
            Get-FileHash | Export-Csv "$run/bytecode.csv"
    }
    ('-cp "'+$cp.Replace('\','/')+'"') | Set-Content "$run/classpath.args" -Encoding utf8NoBOM
    Invoke-A0Remote status | Set-Content "$run/guest-before.txt"
    $auth=@(Invoke-A0Remote secrets)
    if($auth.Count -ne 4 -or $auth[0] -notmatch '^[a-f0-9-]{36}$' -or ($auth[1..3] -notmatch '^[a-f0-9]{48}$')){throw 'Missing A0 identity'}
    $tunnel=Start-A0Child ssh.exe ($sshOptions+@('-N','-o','ExitOnForwardFailure=yes','-o','ServerAliveInterval=15','-L','127.0.0.1:13307:127.0.0.1:3307','-L','127.0.0.1:16380:127.0.0.1:6380',$guest)) @{} 'tunnel'
    for($i=0;$i -lt 30 -and !$tunnel.HasExited;$i++){
        if((Get-NetTCPConnection -State Listen -LocalPort 13307 -ErrorAction SilentlyContinue).OwningProcess -eq $tunnel.Id){break}
        Start-Sleep -Milliseconds 500
    }
    Assert-A0Port $tunnel 13307
    Assert-A0Port $tunnel 16380
    if($closing){$competition=Start-CompetitionTunnel 'competition'}
    if($phase74){
        $suffix=@{Original74='a';Fixed74='b';Hot74='h';Gov74='h'}[$Mode]
        $schema='perf74'+[guid]::NewGuid().ToString('N').Substring(0,8)+$suffix
        $clone=Invoke-A0Remote "clone74 $schema"
        if($clone -notmatch '^([1-9]|1[0-5]) ([a-f0-9]{64})$'){throw 'Snapshot validation failed'}
        $slot=$Matches[1]
        if($govern -and $Matches[2] -ne '3942c102af2d2e19801ee2079f1782a4207b2ec95323b0ff849e40156b8da8f5'){throw 'Different snapshot'}
        "$schema $clone" | Tee-Object -FilePath "$run/snapshot.txt"
    }
    $identity=Invoke-A0Sql "SELECT @@server_uuid,DATABASE(),VERSION(),@@transaction_isolation,CURRENT_USER(),COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND engine='InnoDB';"
    $identity | Tee-Object -FilePath "$run/identity.tsv"
    if($identity -ne "$($auth[0])`t$schema`t8.0.46`tREPEATABLE-READ`tcampus_perf@%`t101"){throw 'Wrong instance'}
    $gate=Invoke-A0Sql "SELECT @@port,@@session.time_zone,COUNT(*),MAX(column_name) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='idempotent_record' AND index_name='uk_idempotent_key' AND non_unique=0 AND is_visible='YES';"
    $gate | Tee-Object -FilePath "$run/index.tsv"
    if ($gate -ne "3306`t+08:00`t1`tidempotent_key"){throw 'Index or session mismatch'}
    if($phase74){
        $info=(Invoke-A0Remote log-info) -split "`t"
        if($info.Count -ne 4 -or $info[0] -notin '0','1' -or $info[1] -notin 'stderr','' -or $info[2] -notmatch '^\d{10}$'){throw 'Unexpected MySQL error log'}
        $info -join "`t" | Set-Content "$run/mysql-before.tsv"
        $priorLog=$info[0]
        if((Invoke-A0Remote log-on) -ne '1'){throw 'Deadlock logging not enabled'}
    }
    $seed=[guid]::NewGuid().ToString('N')
    $backend=Start-A0Child java.exe @('--enable-preview','-Xms256m','-Xmx768m',"@$run/classpath.args",'com.campus.performance.PerformanceApplication') @{
        A0_DB=$auth[1];A0_CACHE=$auth[2];A0_MARK=$auth[3];A0_UUID=$auth[0];A0_SEED=$seed;A0_RUN=$run;A0_BASELINE=[string][int]$baseline
        A0_TRACE=[string][int]$phase74;A0_CLASSES=$classes
        A0_SCHEMA=$schema;A0_REDISDB=$slot
    } 'spring'
    for($i=0;$i -lt 120 -and !$backend.HasExited -and !(Test-Path "$run/ready");$i++){ Start-Sleep 1 }
    if (!(Test-Path "$run/ready")){throw 'Backend not ready; see Spring logs'}
    Assert-A0Port $backend 8088
    $health=Invoke-RestMethod -NoProxy "$url/actuator/health" -TimeoutSec 10
    $health | ConvertTo-Json | Tee-Object -FilePath "$run/health.json"
    if($health.status -ne 'UP'){throw 'Not healthy'}
    Save-A0Metrics before
    if($baseline){
        $worker=Start-A0Child python.exe @('-B','-u',"$root/scripts/performance/baseline.py",$Mode) @{
            A0_RUN=$run;A0_SEED=$seed;A0_DB=$auth[1];A0_CACHE=$auth[2];A0_UUID=$auth[0];A0_JMETER=$JMeterHome
            A0_APP=[string]$backend.Id;A0_SSH=[string]$tunnel.Id;PYTHONUTF8='1'
            A0_SCHEMA=$schema;A0_REDISDB=$slot
        } 'baseline'
        if($closing){
            $until=(Get-Date).AddMinutes(45)
            while(!$worker.WaitForExit(500) -and (Get-Date) -lt $until){
                if(Test-Path "$run/cut.request"){
                    Assert-A0Port $competition 16382
                    $competition.Kill()
                    $competition.WaitForExit()
                    $null=New-Item "$run/cut.ready" -ItemType File
                    for($i=0;$i -lt 200 -and !$worker.HasExited -and !(Test-Path "$run/reconnect.request");$i++){Start-Sleep -Milliseconds 100}
                    if(!$worker.HasExited){
                        $competition=Start-CompetitionTunnel 'reconnected'
                        $null=New-Item "$run/reconnect.ready" -ItemType File
                    }
                    break
                }
            }
            if((Get-Date) -ge $until){throw 'Closeout deadline'}
        }
        if (!$worker.WaitForExit(3300000) -or $worker.ExitCode){
            if($closing -and $worker.HasExited){
                Invoke-A0Sql (Get-Content -Raw "$PSScriptRoot/Verify-Baseline.sql") | Set-Content "$run/aborted-audit.tsv"
            }
            throw 'Baseline interrupted. Check progress and stderr in evidence directory.'
        }
        $audit=Invoke-A0Sql (Get-Content -Raw "$PSScriptRoot/Verify-Baseline.sql")
        $audit | Set-Content "$run/all-orders.tsv"
        $bad=@($audit | Where-Object {$_ -match '^(.*_mismatch|non_success_idempotency|duplicate_user_requests)\s+'})
        if ($bad.Count -ne 7 -or ($bad -notmatch '\s0$')){throw 'Whole database audit failed; inspect all-orders.tsv'}
    }
    if ($Mode -eq 'Smoke'){ . "$PSScriptRoot/Smoke-A0.ps1" }
    if ($Mode -eq 'Serve'){
        "Stop via New-Item '$run/stop' (automatic after 15 min)"
        $backend.WaitForExit()
    } else {
        Save-A0Metrics after
        Invoke-A0Remote status | Set-Content "$run/guest-after.txt"
        if($closing -and $Permits -eq 12){
            # After all SQL audits and performance windows. Synthetic non-session token,
            # no business eligibility. The competition tunnel is intentionally still up.
            $headers=@{Authorization='Bearer '+[guid]::NewGuid().ToString('N')}
            function Test-SessionErrorMapping {
                $baseUrl="$url/app-api/v1/runner/orders"
                $body=@{requestId=[guid]::NewGuid().ToString('N')} | ConvertTo-Json
                $post=Invoke-RestMethod -NoProxy -Method Post -Uri "$baseUrl/1/accept" -Headers $headers -Body $body -ContentType 'application/json' -TimeoutSec 15
                $get=Invoke-RestMethod -NoProxy -Method Get -Uri $baseUrl -Headers $headers -TimeoutSec 15
                return @{accept=$post.code;list=$get.code}
            }
            Assert-A0Port $backend 8088
            Assert-A0Port $tunnel 16380
            Assert-A0Port $competition 16382
            $before=Test-SessionErrorMapping
            if($before.accept -ne 20001 -or $before.list -ne 20001){throw 'Check unauthenticated response'}
            # Close this process's ordinary tunnel slightly earlier than normal shutdown.
            # This removes both Lettuce and SQL connectivity, so check the resolver metric.
            $tunnel.Kill()
            $tunnel.WaitForExit()
            $offline=Test-SessionErrorMapping
            $prom=(Invoke-WebRequest -NoProxy -Uri "$url/actuator/prometheus" -TimeoutSec 10).Content
            if ($prom -is [byte[]]){$prom=[Text.Encoding]::UTF8.GetString($prom)}
            $calls=@($prom -split "`n" | Where-Object {$_ -match '^accept_session_or_cache_unavailable_total '})
            @{connected=$before;disconnected=$offline;sessionMetric=$calls} | ConvertTo-Json | Set-Content "$run/session-scope.json"
            if ($offline.accept -ne 48006 -or $offline.list -ne 99999 -or !$calls){throw 'Check session failure scope'}
        }
    }
} finally {
    if ($baseline -and $worker -and !$worker.HasExited){ $worker.Kill($true); $worker.WaitForExit() }
    if ($backend -and !$backend.HasExited){
        [IO.File]::WriteAllText("$run/stop",'')
        if (!$backend.WaitForExit(45000)){ $backend.Kill(); $backend.WaitForExit() }
    }
    if ($competition -and !$competition.HasExited){$competition.Kill();$competition.WaitForExit()}
    if ($tunnel -and !$tunnel.HasExited){ $tunnel.Kill(); $tunnel.WaitForExit() }
    foreach($item in $copies){$null=$item[0].Wait(3000);$item[1].Dispose()}
    if($null -ne $priorLog){
        $restore=if($priorLog -eq '1'){'log-on'}else{'log-off'}
        if((Invoke-A0Remote $restore) -ne $priorLog){throw 'Check log setting restoration'}
        Invoke-A0Remote log-info | Set-Content "$run/mysql-after.tsv"
        $records=@(Invoke-A0Remote "log-read $($info[2])")
        [IO.File]::WriteAllLines("$run/mysql-window.log",[string[]]$records)
    }
}
