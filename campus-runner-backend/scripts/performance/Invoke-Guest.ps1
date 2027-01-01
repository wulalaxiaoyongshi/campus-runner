[CmdletBinding()]
param([ValidateSet('create','start','stop','status','schema')][string]$Action='status',[switch]$QueueCache)
$ErrorActionPreference='Stop'
$base=Join-Path $env:LOCALAPPDATA 'CampusRunner\Performance'
$key=Join-Path $base 'phase7-identity\id_ed25519'
$known=Join-Path $base 'known_hosts'
$sshOptions=@('-F','none','-T','-i',$key,'-o','IdentitiesOnly=yes','-o','StrictHostKeyChecking=yes','-o','BatchMode=yes','-o','HostKeyAlgorithms=ssh-ed25519','-o','ConnectTimeout=5','-o','UpdateHostKeys=no','-o',"UserKnownHostsFile=$known")
$guest='runner@192.168.89.128'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$logs="$root/logs/performance/phase7"
if (!(Test-Path $logs)) { $null=New-Item -ItemType Directory -Path $logs }
function Invoke-A0Remote([string]$mode) {
    $inputScript="set -- $mode`n"
    if ($QueueCache) {
        if ($mode -in 'create','schema'){throw 'Queue cache cannot initialize existing DB'}
        $inputScript+="queue_cache=1`n"
    }
    if ($mode -eq 'schema') {
        $snapshot="$root/campus_runner_schema.sql"
        if ((Get-FileHash $snapshot).Hash -ne '8AFEE48CAEB727C3E96EBE25E75E497B39D3D957BAC52B3574CE23F9DDAE9473'){throw 'Snapshot hash mismatch'}
        $tables=[regex]::Matches([IO.File]::ReadAllText($snapshot),'(?ms)^CREATE TABLE \x60([a-z0-9_]+)\x60\s*\(.*?^\) ENGINE = InnoDB[^\r\n]*;(?=\r?$)')
        if ($tables.Count -ne 101){ throw 'Missing reviewed tables' }
        $sql=($tables.Value -replace '(?im)^(\) ENGINE = InnoDB.*?) AUTO_INCREMENT = \d+', '$1') -join "`n"
        $sql+="`n"+[IO.File]::ReadAllText("$root/scripts/testing/timeout-rule.sql")
        $inputScript+='ddl='+[Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($sql))+"`n"
    }
    $inputScript+=Get-Content -Raw "$PSScriptRoot/Guest-A0.sh"
    $inputScript.Replace("`r",'') | ssh.exe @sshOptions $guest "tr -d '\r' | bash -o pipefail"
    if ($LASTEXITCODE){ throw "Guest operation failed ($mode)" }
}
if ($MyInvocation.InvocationName -ne '.') {
    if ($Action -eq 'create'){ & "$PSScriptRoot/Test-PerformanceReadiness.ps1" }
    if ($Action -eq 'start'){
        if ((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory -lt 2097152){throw 'Host memory low'}
        ssh.exe @sshOptions $guest 'test $(awk ''/MemAvailable/ {print $2}'' /proc/meminfo) -ge 1835008 && test $(df -Pm $(docker info --format "{{.DockerRootDir}}") | awk ''NR==2 {print $4}'') -ge 5120'
        if ($LASTEXITCODE){ throw 'Check guest memory or SSH' }
    }
    Invoke-A0Remote $Action | Tee-Object -FilePath "$logs/$Action-$(Get-Date -Format yyyyMMdd-HHmmss-fff).txt"
}
