[CmdletBinding()]
param([Parameter(Mandatory)][string]$MavenLog,[Parameter(Mandatory)][string]$OutputDirectory)
$ErrorActionPreference='Stop'
& (Join-Path $PSScriptRoot 'TestMySQL.ps1') Env
$out=New-Item -ItemType Directory -Path $OutputDirectory -ErrorAction Stop
$rounds=@(foreach($line in [IO.File]::ReadLines((Resolve-Path $MavenLog))){
    if($line -match '^OB_ROUND mode=(\w+) round=(\d+) order=(\d+) task=(\d+) event=(\d+) attempts=(\d+) receipts=(\d+) status=(\d+) elapsedUs=(\d+)$'){
        [pscustomobject]@{mode=$Matches[1];round=[int]$Matches[2];order=[long]$Matches[3];task=[long]$Matches[4];
           event=[long]$Matches[5];attempts=[int]$Matches[6];receipts=[int]$Matches[7];status=[int]$Matches[8];elapsedUs=[long]$Matches[9]}
    }
})
$rounds | ConvertTo-Json | Set-Content -Encoding utf8 "$out/rounds.json"
if($rounds.Count -ne 300 -or @($rounds.order | Sort-Object -Unique).Count -ne 300){throw 'Incomplete round set'}
$ids=$rounds.order -join ','
$sql=Get-Content -Raw -Encoding utf8 (Join-Path $PSScriptRoot '../../src/test/resources/payment-timeout-ledger.sql')
$opts=@('--no-defaults','--protocol=TCP','--host=127.0.0.1','--port=3307','--user=campus_tx_test','--database=campus_runner_test','--batch')
function Read-Rows([string]$query){
    $raw=$query | mysql.exe @opts
    if($LASTEXITCODE){throw 'mysql read failed'}
    $raw | ConvertFrom-Csv -Delimiter "`t"
}
$previous=$env:MYSQL_PWD
try {
    $env:MYSQL_PWD=$env:TX_TEST_MYSQL_PASSWORD
    $identity=Read-Rows 'SELECT VERSION() ver,DATABASE() db,@@port port,@@server_uuid uuid,@@SESSION.transaction_isolation isolation'
    if($identity.port -ne '3307' -or $identity.db -ne 'campus_runner_test' -or $identity.isolation -ne 'REPEATABLE-READ'){throw 'Unexpected identity'}
    $identity | ConvertTo-Json | Set-Content -Encoding utf8 "$out/identity.json"
    $states=@(Read-Rows "$sql WHERE o.id IN ($ids) ORDER BY o.id")
    $events=@(Read-Rows "SELECT t.order_id,t.id task,e.id event,e.mq_keys,e.event_key,e.event_status,e.retry_count,e.max_retry_count,e.version,e.published_time,e.fail_reason,e.rocketmq_message_id FROM order_timeout_task t JOIN outbox_event e ON e.id=t.outbox_event_id AND e.aggregate_id=t.id WHERE t.order_id IN ($ids) ORDER BY t.order_id")
    $consumes=@(Read-Rows "SELECT t.order_id,m.biz_id,m.consume_key,m.message_id,m.consume_status FROM mq_consume_record m JOIN order_timeout_task t ON t.id=m.biz_id WHERE m.biz_type='ORDER_TIMEOUT_TASK' AND t.order_id IN ($ids) ORDER BY t.order_id,m.id")
} finally {$env:MYSQL_PWD=$previous}
$states | ConvertTo-Json | Set-Content -Encoding utf8 "$out/orders.json"
$events | ConvertTo-Json | Set-Content -Encoding utf8 "$out/events.json"
$consumes | ConvertTo-Json | Set-Content -Encoding utf8 "$out/consumptions.json"
if($states.Count -ne 300 -or $events.Count -ne 300){throw 'Lost order or event'}
$byOrder=@{};foreach($s in $states){$byOrder[[long]$s.order_id]=$s}
$byEvent=@{};foreach($e in $events){$byEvent[[long]$e.event]=$e}
$summary=foreach($g in ($rounds | Group-Object mode)){
    $sends=0;$receipts=0;$published=0;$dead=0;$duplicates=0;$paid=0;$closed=0;$retry=0;$recoveries=0
    $target=switch($g.Name){normal{30} dead{20} default{50}}
    if($g.Count -ne $target){throw "Missing rounds $($g.Name)"}
    foreach($r in $g.Group){
        $s=$byOrder[$r.order];$e=$byEvent[$r.event]
        if(!$s -or !$e -or $e.task -ne $r.task -or $s.task_id -ne $r.task -or $e.event_status -ne $r.status -or $e.order_id -ne $r.order){throw "Identity mismatch $($r.order)"}
        $nPaid=[int]($s.order_status -eq '1');$nClosed=[int]($s.order_status -eq '10')
        $nDead=[int]($e.event_status -eq '3')
        $published += [int]($e.event_status -eq '1')
        if($nDead -ne [int]($r.mode -eq 'dead') -or $nClosed+$nPaid+$nDead -ne 1 -or $nPaid -gt [int]($r.mode -eq 'payment')){throw "Unexpected terminal $($r.order)"}
        if([int]$s.close_logs -ne $nClosed -or [int]$s.good_payments -ne $nPaid -or [int]$s.good_funds -ne $nPaid -or [int]$s.payments -ne $nPaid -or [int]$s.funds -ne $nPaid){throw "Side effect mismatch $($r.order)"}
        $expectedKeys=if($nDead){0}elseif($r.mode -eq 'duplicate'){2}else{1}
        $taskStatus=if($nDead){0}elseif($nPaid){6}else{2}
        if([int]$s.consumptions -ne $expectedKeys -or [int]$s.successful_consumptions -ne $expectedKeys -or [int]$s.task_status -ne $taskStatus -or [int]$s.timeout_events -ne 1 -or [int]$s.eta_events -ne 1){throw "Task mismatch $($r.order)"}
        $sends+=$r.attempts;$receipts+=$r.receipts;$duplicates += [Math]::Max(0,$r.receipts-1);$dead+=$nDead
        $retry += [int]$e.retry_count;$paid+=$nPaid;$closed+=$nClosed
        if($r.attempts -gt 1 -and $e.event_status -eq '1'){$recoveries++}
    }
    $times=@($g.Group.elapsedUs|Sort-Object)
    [pscustomobject]@{mode=$g.Name;rounds=$g.Count;attempts=$sends;receipts=$receipts;published=$published;dead=$dead;
        recordedPublishFailures=$retry;recovered=$recoveries;extraReceipts=$duplicates;paid=$paid;closed=$closed;
        avgUs=[math]::Round(($times|Measure-Object -Average).Average);p95Us=$times[[int][math]::Ceiling($times.Count*.95)-1]}
}
$summary | ConvertTo-Json | Set-Content -Encoding utf8 "$out/summary.json"
$summary | Format-Table -AutoSize
