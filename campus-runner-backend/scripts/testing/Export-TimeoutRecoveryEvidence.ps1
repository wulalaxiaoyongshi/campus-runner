[CmdletBinding()]
param([Parameter(Mandatory)][string]$D0Log,[Parameter(Mandatory)][string]$D1Log,[Parameter(Mandatory)][string]$OutputDirectory)
$ErrorActionPreference='Stop'
& (Join-Path $PSScriptRoot 'TestMySQL.ps1') Env
$out=New-Item -ItemType Directory $OutputDirectory -ErrorAction Stop
$all=@(foreach($group in 'D0','D1'){
    $path=if($group -eq 'D0'){$D0Log}else{$D1Log}
    $seen=0
    foreach($line in [IO.File]::ReadLines((Resolve-Path $path))){
        if($line -match '^(?:D0ROUND|FIXROUND) mode=(\w+) order=(\d+) task=(\d+) event=(\d+) (.*)$'){
            $mode=$Matches[1];$order=[long]$Matches[2];$task=[long]$Matches[3];$event=[long]$Matches[4];$rest=$Matches[5]
            $attempts=if($rest -match 'attempts=(\d+)'){[int]$Matches[1]}else{0}
            [pscustomobject]@{variant=$group;mode=$mode;order=$order;task=$task;event=$event;sendsAfterOriginal=$attempts}
            $seen++
        }
    }
    if($seen -ne 150){throw "Expected 150 completed observations from $group, found $seen"}
})
$all | Export-Csv (Join-Path $out 'rounds.csv')
$ids=($all.order | Sort-Object -Unique) -join ','
$ledger=Get-Content -Raw -Encoding utf8 (Join-Path $PSScriptRoot '../../src/test/resources/payment-timeout-ledger.sql')
$saved=$env:MYSQL_PWD
try{
    $env:MYSQL_PWD=$env:TX_TEST_MYSQL_PASSWORD
    $params=@('--no-defaults','--protocol=TCP','--host=127.0.0.1','--port=3307','--user=campus_tx_test','--database=campus_runner_test','--batch')
    $raw="$ledger WHERE o.id IN ($ids) ORDER BY o.id" | mysql.exe @params
    if($LASTEXITCODE){throw 'Database read failed'}
    $states=@($raw | ConvertFrom-Csv -Delimiter "`t")
    $states | Export-Csv (Join-Path $out 'orders.csv')
    $raw="SELECT o.id order_id,t.id task_id,e.id event_id,e.event_key,e.mq_keys,e.event_status,e.retry_count,t.timeout_time,l.create_time close_time,(l.create_time<t.timeout_time) closed_before_deadline FROM campus_order o JOIN order_timeout_task t ON t.order_id=o.id JOIN outbox_event e ON e.id=t.outbox_event_id LEFT JOIN order_status_log l ON l.order_id=o.id AND l.event_type=11 WHERE o.id IN ($ids) ORDER BY o.id" | mysql.exe @params
    if($LASTEXITCODE){throw 'Event read failed'}
    $events=@($raw | ConvertFrom-Csv -Delimiter "`t")
    $events | Export-Csv (Join-Path $out 'events.csv')
}finally{$env:MYSQL_PWD=$saved}
if($states.Count -ne 300 -or $events.Count -ne 300){throw 'Missing or duplicate ledger rows'}
$byId=@{};$byEvent=@{}
foreach($r in $states){$byId[[long]$r.order_id]=$r}
foreach($r in $events){$byEvent[[long]$r.order_id]=$r}
$summary=foreach($g in ($all | Group-Object variant,mode)){
    $close=0;$unclosed=0;$paidClosed=0;$duplicateLogs=0;$blockingKey=0;$early=0
    foreach($sample in $g.Group){
        $r=$byId[$sample.order];$e=$byEvent[$sample.order]
        if(!$r -or [long]$r.task_id -ne $sample.task -or [long]$e.event_id -ne $sample.event){throw "Mismatched identities $($sample.order)"}
        $wantPay=($sample.mode -eq 'payWhileDeferred')
        if([int]$r.good_payments -ne [int]$wantPay -or [int]$r.good_funds -ne [int]$wantPay){throw "Payment mismatch $($sample.order)"}
        if([int]$r.order_status -eq 10){$close++;if($wantPay){$paidClosed++}}elseif(!$wantPay){$unclosed++}
        if([int]$r.close_logs -gt 1){$duplicateLogs++}
        if($e.closed_before_deadline -eq '1'){$early++}
        if([int]$r.task_status -eq 0 -and [int]$r.successful_consumptions -gt 0){$blockingKey++}
    }
    [pscustomobject]@{variant=$g.Group[0].variant;mode=$g.Group[0].mode;rounds=$g.Count;expectedCloses=if($g.Group[0].mode -eq 'payWhileDeferred'){0}else{$g.Count};closed=$close;unclosedAtCheck=$unclosed;closedPaid=$paidClosed;closedEarly=$early;duplicateLogs=$duplicateLogs;waitingWithSuccessKey=$blockingKey;sendsAfterOriginal=($g.Group.sendsAfterOriginal | Measure-Object -Sum).Sum}
}
$summary | Export-Csv (Join-Path $out 'summary.csv')
$summary | Format-Table -AutoSize
