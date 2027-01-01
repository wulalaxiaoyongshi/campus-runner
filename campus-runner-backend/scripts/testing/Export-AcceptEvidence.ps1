[CmdletBinding()]
param([Parameter(Mandatory)][string]$MavenLog,[Parameter(Mandatory)][string]$OutputDirectory,[switch]$ReportSystemOutcomes)
$ErrorActionPreference='Stop'
# Env verifies the private instance UUID, port, account and database.
& (Join-Path $PSScriptRoot 'TestMySQL.ps1') Env
if (Test-Path -LiteralPath $OutputDirectory) { throw 'Choose a new evidence directory' }
$dest=New-Item -ItemType Directory $OutputDirectory
$rounds=@{}
$samples=foreach ($line in [IO.File]::ReadLines((Resolve-Path $MavenLog))) {
    if ($line -match '^SAMPLE order=(\d+) runner=(\d+) request=([\w-]+) initial=(\d+) outcome=(\w+) nanos=(\d+)$') {
        [pscustomobject]@{order=[long]$Matches[1];runner=[long]$Matches[2];request=$Matches[3];initial=[int]$Matches[4];outcome=$Matches[5];nanos=[long]$Matches[6]}
    } elseif ($line -match '^AC_ROUND order=(\d+) requests=(\d+) wallNanos=(\d+)') {
        $rounds[[long]$Matches[1]]=[pscustomobject]@{size=[int]$Matches[2];wallNs=[long]$Matches[3]}
    }
}
if(!$rounds.Count -or !$samples.Count){throw 'No experiment records'}
$samples | Export-Csv (Join-Path $dest samples.csv)
$ids=($rounds.Keys | Sort-Object) -join ','
function Read-TestRows([string]$sql) {
    $rows=$sql | mysql.exe --no-defaults --protocol=TCP --host=127.0.0.1 --port=3307 --user=campus_tx_test --database=campus_runner_test --batch
    if($LASTEXITCODE){throw "MySQL client exit $LASTEXITCODE"}
    $rows | ConvertFrom-Csv -Delimiter "`t"
}
$previous=$env:MYSQL_PWD
try {
    $env:MYSQL_PWD=$env:TX_TEST_MYSQL_PASSWORD
    $orders=Read-TestRows @"
SELECT o.id AS order_id,o.runner_id,o.version,o.order_status,o.pay_status,o.fund_status,
(SELECT COUNT(*) FROM order_fund_record f WHERE f.order_id=o.id) AS funds,
(SELECT COUNT(*) FROM order_fund_record f WHERE f.order_id=o.id AND f.runner_id=o.runner_id AND f.fund_status=1 AND f.version=1) AS bound_funds,
(SELECT COUNT(*) FROM order_status_log l WHERE l.order_id=o.id AND l.event_type=3) AS logs,
(SELECT COUNT(*) FROM outbox_event e WHERE e.aggregate_id=o.id AND e.event_type='ETA_ORDER_RECALCULATE' AND JSON_UNQUOTE(JSON_EXTRACT(e.event_payload,'$.triggerType'))='ORDER_ACCEPTED') AS eta,
(SELECT COUNT(*) FROM idempotent_record k WHERE k.biz_id=o.id AND k.idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%') AS accept_keys,
(SELECT k.idempotent_key FROM idempotent_record k WHERE k.biz_id=o.id AND k.idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%' AND k.process_status=1 AND JSON_UNQUOTE(JSON_EXTRACT(k.response_body,'$.runnerId'))=o.runner_id AND JSON_UNQUOTE(JSON_EXTRACT(k.response_body,'$.orderId'))=o.id LIMIT 1) AS success_key
FROM campus_order o WHERE o.id IN ($ids) ORDER BY o.id
"@
    $profiles=Read-TestRows "SELECT r.order_id,r.runner_id,r.recommend_status,r.version,p.total_orders FROM runner_order_recommendation r JOIN runner_profile p ON p.user_id=r.runner_id WHERE r.order_id IN ($ids) ORDER BY r.order_id,r.runner_id"
} finally { $env:MYSQL_PWD=$previous }
$orders | Export-Csv (Join-Path $dest orders.csv)
$profiles | Export-Csv (Join-Path $dest profiles.csv)
function Latency($values) {
    $times=@($values | Sort-Object)
    if(!$times.Count){return}
    [pscustomobject]@{meanMs=[math]::Round(($times | Measure-Object -Average).Average/1e6,3);p95Ms=[math]::Round($times[[int][math]::Ceiling(.95*$times.Count)-1]/1e6,3)}
}
$roundStats=foreach($group in ($samples | Group-Object order)){
    $id=[long]$group.Name
    $round=$rounds[$id]
    if($group.Count -ne $round.size){throw "Incomplete samples $id"}
    $a=Latency $group.Group.nanos
    $record=[ordered]@{order=$id;size=$round.size;wallMs=$round.wallNs/1e6;meanMs=$a.meanMs;p95Ms=$a.p95Ms}
    foreach($type in 'success','rejected','deadlock','lockTimeout','poolTimeout','other'){
        $matchesOfType=@($group.Group | Where-Object outcome -eq $type)
        $record[$type]=$matchesOfType.Count
    }
    [pscustomobject]$record
}
$roundStats | Export-Csv (Join-Path $dest rounds.csv)
$population=foreach($group in ($roundStats | Group-Object size)){
    $lookup=@{}
    foreach($row in $group.Group){$lookup[$row.order]=$true}
    $subset=@($samples | Where-Object { $lookup.ContainsKey($_.order) })
    foreach($type in 'all','success','rejected'){
        $part=if($type -eq 'all'){$subset}else{$subset | Where-Object outcome -eq $type}
        $lat=Latency $part.nanos
        [pscustomobject]@{size=$group.Name;rounds=$group.Count;outcome=$type;requests=$part.Count;wallMs=($group.Group.wallMs | Measure-Object -Sum).Sum;meanMs=$lat.meanMs;p95Ms=$lat.p95Ms}
    }
}
$population | Export-Csv (Join-Path $dest latency.csv)
$profileMap=@{}
foreach($p in $profiles){$profileMap["$($p.order_id)/$($p.runner_id)"]=$p}
$orderMap=@{}
foreach($o in $orders){$orderMap[[long]$o.order_id]=$o}
if($orders.Count -ne $rounds.Count -or $profiles.Count -ne $samples.Count){throw 'Missing order or participant rows'}
foreach($s in $samples){
    $o=$orderMap[$s.order]
    $p=$profileMap["$($s.order)/$($s.runner)"]
    $won=$s.outcome -eq 'success'
    $expectedStatus=if($won){3}else{4}
    if((!$ReportSystemOutcomes -and $s.outcome -notin 'success','rejected') -or ($won -ne ($s.runner -eq [long]$o.runner_id)) -or
        !$p -or [int]$p.total_orders -ne ($s.initial+[int]$won) -or $p.version -ne '1' -or [int]$p.recommend_status -ne $expectedStatus){
        throw "Participant verification failed order=$($s.order) runner=$($s.runner)"
    }
    if($won -and $o.success_key -ne "RUNNER_ORDER:ACCEPT:$($s.runner):$($s.order):$($s.request)"){throw "Response key mismatch $($s.order)"}
}
foreach($o in $orders){
    if($o.version -ne '2' -or $o.order_status -ne '2'){throw "Order state mismatch $($o.order_id)"}
    foreach($field in 'pay_status','fund_status','funds','bound_funds','logs','eta','accept_keys'){
        if($o.$field -ne '1'){throw "Mismatch $field order=$($o.order_id)"}
    }
}
foreach($r in $roundStats){if($r.success -ne 1 -or (!$ReportSystemOutcomes -and $r.rejected -ne ($r.size-1))){throw "Unexpected results order=$($r.order)"}}
"Verified $($orders.Count) orders and $($profiles.Count) participants."
$population | Format-Table
