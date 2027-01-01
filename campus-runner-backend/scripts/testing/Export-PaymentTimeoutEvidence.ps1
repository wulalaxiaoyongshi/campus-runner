[CmdletBinding()]
param([Parameter(Mandatory)][string]$MavenLog,[Parameter(Mandatory)][string]$OutputDirectory)
$ErrorActionPreference='Stop'
& (Join-Path $PSScriptRoot 'TestMySQL.ps1') Env
$d=New-Item -ItemType Directory $OutputDirectory -ErrorAction Stop
$items=@(foreach($line in [IO.File]::ReadLines((Resolve-Path $MavenLog))){
    if($line -match '^ROUND mode=(payFirst|closeFirst|race) order=(\d+) task=(\d+) pay=(\w+) consumeSuccess=(\w+) skipped=(\w+) closed=(\w+) '){
        [pscustomobject]@{mode=$Matches[1];order=[long]$Matches[2];task=[long]$Matches[3];pay=$Matches[4];success=$Matches[5];skipped=$Matches[6];closed=$Matches[7]}
    }
})
$items | Export-Csv (Join-Path $d 'requests.csv')
if(!$items.Count){throw 'No completed rounds in log; retain Maven errors.'}
$ids=($items.order | Sort-Object -Unique) -join ','
$query=Get-Content -Raw -Encoding utf8 (Join-Path $PSScriptRoot '../../src/test/resources/payment-timeout-ledger.sql')
$previous=$env:MYSQL_PWD
try {
    $env:MYSQL_PWD=$env:TX_TEST_MYSQL_PASSWORD
    $argsForMySQL=@('--no-defaults','--protocol=TCP','--host=127.0.0.1','--port=3307','--user=campus_tx_test','--database=campus_runner_test','--batch')
    $data="$query WHERE o.id IN ($ids) ORDER BY o.id" | mysql.exe @argsForMySQL
    if($LASTEXITCODE){throw 'Ledger query failed'}
    $rows=@($data | ConvertFrom-Csv -Delimiter "`t")
    $rows | Export-Csv (Join-Path $d 'orders.csv')
    $data="SELECT o.id,o.user_id,o.price_quote_id,t.task_no,e.mq_keys,m.consume_key,m.consume_status FROM campus_order o JOIN order_timeout_task t ON t.order_id=o.id JOIN outbox_event e ON e.id=t.outbox_event_id JOIN mq_consume_record m ON m.biz_id=t.id AND m.biz_type='ORDER_TIMEOUT_TASK' WHERE o.id IN ($ids) ORDER BY o.id" | mysql.exe @argsForMySQL
    if($LASTEXITCODE){throw 'Identity query failed'}
    $participants=@($data | ConvertFrom-Csv -Delimiter "`t")
    $participants | Export-Csv (Join-Path $d 'keys.csv')
} finally {$env:MYSQL_PWD=$previous}
if($rows.Count -ne $items.Count -or $participants.Count -ne $items.Count){throw 'Missing or duplicate order/task/message'}
foreach($field in 'id','user_id','price_quote_id','task_no','mq_keys','consume_key'){
    if(@($participants.$field | Sort-Object -Unique).Count -ne $items.Count){throw "Non-independent fixtures: $field"}
}
$byOrder=@{}
foreach($r in $rows){$byOrder[[long]$r.order_id]=$r}
foreach($i in $items){
    $r=$byOrder[$i.order]
    $paid=$r.order_status -eq '1'
    $value=[int]$paid
    if([long]$r.task_id -ne $i.task -or $i.success -ne 'true' -or ($i.pay -eq 'paid') -ne $paid -or
        ($i.closed -eq 'true') -eq $paid -or ($i.skipped -eq 'true') -ne $paid){throw "Response mismatch $($i.order)"}
    if($paid){$expected=@(1,1,1,6)}else{$expected=@(10,3,4,2)}
    $actual=@([int]$r.order_status,[int]$r.pay_status,[int]$r.fund_status,[int]$r.task_status)
    if(($actual -join '/') -ne ($expected -join '/')){throw "Illegal state $($i.order)"}
    foreach($col in 'payments','good_payments','funds','good_funds','pay_logs','pay_keys'){if([int]$r.$col -ne $value){throw "$col mismatch $($i.order)"}}
    foreach($col in 'close_logs','system_closes'){if([int]$r.$col -ne (1-$value)){throw "$col mismatch $($i.order)"}}
    foreach($col in 'version','consumptions','successful_consumptions','eta_events','timeout_events'){if([int]$r.$col -ne 1){throw "$col mismatch $($i.order)"}}
    foreach($col in 'alerts','retry_count','failed_consumptions'){if([int]$r.$col -ne 0){throw "$col mismatch $($i.order)"}}
}
$summary=foreach($group in ($items | Group-Object mode)){
    $wins=@($group.Group | Where-Object pay -eq 'paid').Count
    [pscustomobject]@{mode=$group.Name;rounds=$group.Count;paid=$wins;closed=$group.Count-$wins;rejected=$group.Count-$wins;safeSkipped=$wins}
}
$summary | Export-Csv (Join-Path $d 'summary.csv')
$summary | Format-Table
"Verified $($rows.Count) independent orders."
