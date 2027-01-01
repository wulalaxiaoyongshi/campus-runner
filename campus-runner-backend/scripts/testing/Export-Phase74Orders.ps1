[CmdletBinding()]
param([Parameter(Mandatory)][string]$Evidence,[Parameter(Mandatory)][string]$OutputDirectory)
$ErrorActionPreference='Stop'
$entries=foreach($arm in 'local1','local2'){
    foreach($line in Get-Content -LiteralPath "$Evidence/$arm/maven.log"){
        if($line -match '^LOCAL n=(2|10|20) key=APP_ORDER:CREATE:(\d+):([a-f0-9-]{36}) (?:quote=(\d+) order=(\d+) verified|errno=(1213))$'){
            $n=$Matches[1];$uid=$Matches[2];$req=$Matches[3];$qid=[long]$Matches[4];$oid=[long]$Matches[5]
            "SELECT '$arm' arm,$n workers,$uid uid,'$req' req,$qid qid,$oid oid"
        }
    }
}
if($entries.Count -ne 64){throw 'Expected two complete local runs'}
$out=New-Item -ItemType Directory -Path $OutputDirectory -ErrorAction Stop
$query=@"
START TRANSACTION READ ONLY;
WITH input AS ($($entries -join " UNION ALL`n"))
SELECT x.arm,x.workers,x.uid,x.oid,p.id,
 IF(x.oid=0,p.status=1 AND p.used_order_id IS NULL AND p.version=0,
    p.id=x.qid AND p.status=3 AND p.used_order_id=x.oid AND p.version=1),
 (SELECT COUNT(*)=(x.oid>0) AND COUNT(*)=COUNT(IF(o.id=x.oid AND o.user_id=x.uid AND o.request_id=x.req
    AND o.price_quote_id=p.id AND o.order_status=0 AND o.pay_status=0 AND o.fund_status=0 AND o.version=0,1,NULL))
    FROM campus_order o WHERE o.user_id=x.uid OR o.price_quote_id=p.id),
 (SELECT COUNT(*)=(x.oid>0) AND COUNT(*)=COUNT(IF(i.process_status=1 AND
    i.response_body->>'$.orderId'=CAST(x.oid AS CHAR),1,NULL)) FROM idempotent_record i
    WHERE i.idempotent_key=CONCAT('APP_ORDER:CREATE:',x.uid,':',x.req)),
 (SELECT COUNT(*)=(x.oid>0) AND COUNT(*)=COUNT(IF(t.order_id=x.oid AND t.deleted=0 AND t.task_status=0
    AND t.rule_code='WAIT_PAY_AUTO_CLOSE' AND t.outbox_event_id=e.id AND e.event_status=0,1,NULL))
    FROM order_timeout_task t LEFT JOIN outbox_event e ON e.aggregate_id=t.id AND e.event_type='ORDER_TIMEOUT_CREATED'
    WHERE t.user_id=x.uid),
 (SELECT COUNT(*)=(x.oid>0) FROM order_status_log WHERE operator_id=x.uid AND event_type=1),
 (SELECT COUNT(*)=(x.oid>0) FROM outbox_event WHERE event_type='ETA_ORDER_RECALCULATE'
    AND event_payload->>'$.triggerType'='ORDER_CREATED' AND event_payload->>'$.operatorId'=CAST(x.uid AS CHAR)
    AND (x.oid=0 OR aggregate_id=x.oid)),
 (SELECT COUNT(*)=(x.oid>0) FROM outbox_event WHERE event_type='ORDER_TIMEOUT_CREATED'
    AND event_payload->>'$.userId'=CAST(x.uid AS CHAR) AND (x.oid=0 OR event_payload->>'$.orderId'=CAST(x.oid AS CHAR)))
 FROM input x LEFT JOIN price_quote p ON p.user_id=x.uid ORDER BY x.arm,x.workers,x.uid;
COMMIT;
"@
$query | Set-Content "$out/check.sql"
$launcher=Join-Path $PSScriptRoot TestMySQL.ps1
& $launcher Start
try {
    . $launcher Identity | Out-File "$out/identity.txt"
    $credential=Get-Secret tester
    Assert-Instance $app $credential $schema
    $rows=(Invoke-Sql $query $app $credential $schema) -split "\r?\n"
    $rows | Set-Content "$out/check.tsv"
    $bad=@($rows | Where-Object { $_ -notmatch '^(local[12])\t\d+\t\d+\t\d+\t\d+(\t1){7}$' })
    "rows=$($rows.Count) invalid=$($bad.Count)" | Tee-Object -FilePath "$out/result.txt"
    if($rows.Count -ne 64 -or $bad.Count){throw 'Independent audit failed'}
} finally {
    & $launcher Stop
    $listeners=Get-NetTCPConnection -State Listen
    if((Get-Service MySQL80).Status -ne 'Running' -or 3306 -notin $listeners.LocalPort -or 3307 -in $listeners.LocalPort){throw 'Check final listeners'}
    '3307 stopped; MySQL80 running; 3306 listening' | Set-Content "$out/shutdown.txt"
}
