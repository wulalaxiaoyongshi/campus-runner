[CmdletBinding()]
param([Parameter(Mandatory)][string]$OutputDirectory,
      [ValidateSet('ac04','diagnostic','production','regression','matrix','taskProbe','taskRegression','taskLocal','eventContract')][string]$Batch='diagnostic',[string]$Project='.')
$ErrorActionPreference='Stop'
$out=New-Item -Type Directory $OutputDirectory -ErrorAction Stop
$launcher=Join-Path $PSScriptRoot 'TestMySQL.ps1'
& $launcher Start
try {
    . $launcher Identity | Out-File "$out/identity.txt"
    $credential=Get-Secret root
    Assert-Instance root $credential $schema
    $original=Invoke-Sql 'SELECT @@global.innodb_print_all_deadlocks' root $credential $schema
    if($original -notin '0','1'){throw 'Unexpected logging flag'}
    $errorFile=Join-Path $state 'mysql.err'
    $offset=(Get-Item $errorFile).Length
    try {
        Invoke-Sql 'SET GLOBAL innodb_print_all_deadlocks=ON' root $credential $schema | Out-Null
        $on=Invoke-Sql 'SELECT @@global.innodb_print_all_deadlocks' root $credential $schema
        "original=$original current=$on errorLogByteOffset=$offset" | Out-File "$out/window.txt"
        if($on -ne '1'){throw 'Deadlock logging unavailable'}
        Invoke-Sql @"
SELECT VERSION(),DATABASE(),@@port,@@SESSION.transaction_isolation,@@log_error,@@log_error_verbosity;
SHOW CREATE TABLE order_timeout_task;
SHOW INDEX FROM outbox_event;
SHOW CREATE TABLE idempotent_record;
SHOW INDEX FROM idempotent_record;
SELECT process_status,count(*) FROM idempotent_record GROUP BY process_status;
SELECT index_name,count_read,count_write FROM performance_schema.table_io_waits_summary_by_index_usage WHERE object_schema=DATABASE() AND object_name='idempotent_record';
EXPLAIN UPDATE idempotent_record SET process_status=1,response_body='{}',update_user=8929,update_time=NOW(3) WHERE idempotent_key='RUNNER_ORDER:ACCEPT:8929:1622:0b1a0dae-56ce-4e59-9d14-1159996a94f0' AND process_status=0 AND deleted=0;
EXPLAIN SELECT * FROM idempotent_record WHERE deleted=0 AND process_status=0 ORDER BY id DESC LIMIT 20;
"@ root $credential $schema | Out-File -Encoding utf8 "$out/metadata.txt"
        & $launcher Deadlock | Out-File -Encoding utf8 "$out/latest-before.txt"
        & $launcher Env
        $filter=switch($Batch){ac04{'-Dtest=OrderAcceptConcurrencyIntegrationTest#ac04'} diagnostic{'-Dtest=AcceptCrossTableDeadlockTest'} production{'-Dtest=ProductionAcceptPlanTest'} matrix{'-Dtest=OrderAcceptConcurrencyIntegrationTest#ac04'} regression{$null}}
        if($Batch -eq 'taskProbe'){$filter='-Dtest=TimeoutInsertControlTest'}
        if($Batch -eq 'taskLocal'){$filter='-Dtest=Phase74LocalOrdersIT'}
        if($Batch -eq 'eventContract'){$filter='-Dtest=OutboxCreationTest'}
        if($Batch -eq 'taskRegression'){$filter='-Dtest=TimeoutCreationTest,TimeoutInsertControlTest,OrderIdempotencyIntegrationTest#id05+id06'}
        $options=@($filter | Where-Object {$_})
        $started=Get-Date
        if($Batch -eq 'matrix'){$options+='-Daccept.formal=true'}
        mvn -f (Join-Path $Project pom.xml) @options test *> "$out/maven.log"
        $rc=$LASTEXITCODE
        Get-ChildItem (Join-Path $Project target/surefire-reports) -File | Where-Object LastWriteTime -ge $started | Copy-Item -Destination $out
        if($Batch -eq 'matrix'){
            & (Join-Path $PSScriptRoot 'Export-AcceptEvidence.ps1') -MavenLog "$out/maven.log" -OutputDirectory "$out/ledger" -ReportSystemOutcomes
        }
        & $launcher Deadlock | Out-File -Encoding utf8 "$out/latest-after.txt"
        Get-Content "$out/maven.log" -Tail 9
    } finally {
        Invoke-Sql "SET GLOBAL innodb_print_all_deadlocks=$original" root $credential $schema | Out-Null
        $restored=Invoke-Sql 'SELECT @@global.innodb_print_all_deadlocks' root $credential $schema
        "restored=$restored" | Add-Content "$out/window.txt"
        $stream=[IO.File]::Open($errorFile,'Open','Read','ReadWrite')
        try {
            [void]$stream.Seek($offset,'Begin')
            $delta=[IO.File]::Create("$out/mysql-window.log")
            try {$stream.CopyTo($delta)} finally {$delta.Dispose()}
        } finally {$stream.Dispose()}
        if($restored -ne $original){throw 'Log setting restoration failed'}
    }
} finally {
    & $launcher Stop
    $listeners=@(Get-NetTCPConnection -State Listen)
    $service=Get-Service MySQL80
    if($service.Status -ne 'Running' -or 3306 -notin $listeners.LocalPort -or 3307 -in $listeners.LocalPort){throw 'Unexpected final listeners'}
    '3307 stopped; MySQL80 Running; 3306 listening' | Out-File "$out/shutdown.txt"
}
exit $rc
