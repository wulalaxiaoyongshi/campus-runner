#requires -Version 7.2
# Exclusive to the isolated lab. Run after the last HTTP suite.
$ErrorActionPreference='Stop'
. "$PSScriptRoot/Invoke-Guest.ps1"
Set-Location $root
if(Get-NetTCPConnection -State Listen | Where-Object LocalPort -in 8088,13307,16380,16381){throw 'Experiment port busy'}
$report=New-Item -ItemType Directory "logs/performance/phase89/redis-$(Get-Date -Format yyyyMMdd-HHmmss-fff)"
$dir=$report.FullName
"Evidence $dir"
$auth=@(Invoke-A0Remote secrets)
if($auth.Count -ne 4 -or $auth[0] -ne '66a2d493-f76b-11f1-b842-f260a424db22' -or ($auth[1..3] -notmatch '^[a-f0-9]{48}$')){throw 'Identity'}
function Invoke-ExclusiveRedis([string]$action) {
    if($action -notin 'start','stop'){throw 'Forbidden action'}
    $cmd=@'
set -eu
test "$(hostname)" = campus-runner-server
test "$(id -un)" = runner
c=campus_perf_redis
test "$(docker inspect -f '{{index .Config.Labels "campus.a0"}}' $c)" = "$(cat "$HOME/.local/share/campus_perf_a0/marker")"
test "$(docker inspect -f '{{.HostConfig.NetworkMode}}:{{.HostConfig.AutoRemove}}' $c)" = campus_perf_net:false
test "$(docker inspect -f '{{.Id}}' $c | cut -c1-12)" = 80646a005bed
docker ACTION $c
docker inspect -f '{{.Name}} {{.State.Status}} {{.State.ExitCode}}' $c
'@
    $op=if($action -eq 'stop'){'stop --timeout 40'}else{'start'}
    $cmd.Replace('ACTION',$op).Replace("`r",'') | ssh.exe @sshOptions $guest "tr -d '\r' | bash -o pipefail" | Tee-Object -FilePath "$dir/container.txt" -Append
    if ($LASTEXITCODE){throw 'Check isolated Redis'}
}
$ssh=[Diagnostics.ProcessStartInfo]::new((Get-Command ssh.exe).Source)
$ssh.CreateNoWindow=$true
$ssh.UseShellExecute=$false
foreach($arg in ($sshOptions+@('-N','-o','ExitOnForwardFailure=yes','-L','127.0.0.1:16381:127.0.0.1:6380',$guest))){$ssh.ArgumentList.Add($arg)}
$tunnel=[Diagnostics.Process]::Start($ssh)
$paused=$false
$proc=$null
try {
    $deadline=(Get-Date).AddSeconds(40)
    while(!$tunnel.HasExited -and (Get-Date) -lt $deadline){
        if((Get-NetTCPConnection -State Listen -LocalPort 16381 -LocalAddress 127.0.0.1 -ErrorAction SilentlyContinue).OwningProcess -eq $tunnel.Id){break}
        Start-Sleep -Milliseconds 500
    }
    if($tunnel.HasExited -or (Get-NetTCPConnection -State Listen -LocalPort 16381 -LocalAddress 127.0.0.1).OwningProcess -ne $tunnel.Id){throw 'Tunnel'}
    $ps=[Diagnostics.ProcessStartInfo]::new((Get-Command pwsh).Source)
    $ps.UseShellExecute=$false
    $ps.CreateNoWindow=$true
    $ps.Environment['IT_REDIS']=$auth[2]
    $ps.Environment['IT_MARKER']=$auth[3]
    $ps.Environment['IT_DIR']=$dir
    $ps.ArgumentList.Add('-NoProfile')
    $ps.ArgumentList.Add('-Command')
    $ps.ArgumentList.Add('mvn -o -B -ntp "-Dtest=AcceptRedisIT" test *> "$env:IT_DIR/maven.log";exit $LASTEXITCODE')
    $proc=[Diagnostics.Process]::Start($ps)
    $deadline=(Get-Date).AddMinutes(5)
    while(!$proc.HasExited -and (Get-Date) -lt $deadline){
        if(Test-Path "$dir/stop-request"){
            $paused=$true
            Invoke-ExclusiveRedis stop
            $null=New-Item -ItemType File "$dir/offline"
            for($i=0;$i -lt 100 -and !(Test-Path "$dir/resume-request");$i++){Start-Sleep -Milliseconds 100}
            Invoke-ExclusiveRedis start
            $paused=$false
            $null=New-Item -ItemType File "$dir/online"
            break
        }
        Start-Sleep -Milliseconds 500
    }
    if(!$proc.WaitForExit(90000)){throw 'Maven timeout'}
    Get-ChildItem target/surefire-reports/*AcceptRedisIT* |Where-Object LastWriteTime -ge $report.CreationTime|Copy-Item -Destination $dir
    Get-Content "$dir/maven.log" -Tail 10
    if($proc.ExitCode){throw 'Redis integration failed'}
} finally {
    if($proc -and !$proc.HasExited){$proc.Kill($true)}
    if(!$tunnel.HasExited){$tunnel.Kill()}
    if($paused){Invoke-ExclusiveRedis start}
}
