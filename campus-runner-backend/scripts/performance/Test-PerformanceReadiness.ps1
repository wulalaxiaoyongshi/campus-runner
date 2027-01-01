[CmdletBinding()]
param([switch]$Interactive, [switch]$InspectServices)

$ErrorActionPreference = 'Stop'
$guest = '192.168.89.128'
$expected = 'SHA256:KV2oZMh1muf4dLa50E/Bey3MKrK/bkyDXhc1mttnh7A'
$state = Join-Path $env:LOCALAPPDATA 'CampusRunner\Performance'
$knownHosts = Join-Path $state 'known_hosts'
$evidence = Join-Path $PSScriptRoot '..\..\logs\performance\phase7'
$null = New-Item -ItemType Directory -Path $state,$evidence -Force
$report = Join-Path $evidence ('readiness-' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff') + '.json')
$os = Get-CimInstance Win32_OperatingSystem
$available = [math]::Floor($os.FreePhysicalMemory / 1024)
$ports = @(Get-NetTCPConnection -State Listen |
    Where-Object LocalPort -in 8088,13307,16380 |
    Select-Object -ExpandProperty LocalPort -Unique)
$sample = [ordered]@{
    sampledAt = (Get-Date).ToString('o')
    hostFreeMiB = $available
    hostPortsInUse = $ports
    hostKeyVerified = $false
    sshAuthenticated = $false
    ready = $false
}

try {
    # Match the fingerprint supplied from the guest console before trusting the public key.
    $scan = Join-Path $env:ProgramFiles 'Git\usr\bin\ssh-keyscan.exe'
    $key = @(& $scan -T 5 -t ed25519 $guest 2>$null |
        Where-Object { $_ -match '^192\.168\.89\.128 ssh-ed25519 [A-Za-z0-9+/=]+$' })
    if ($LASTEXITCODE -ne 0 -or $key.Count -ne 1) { throw 'Guest ED25519 key unavailable.' }
    $fp = $key[0] | ssh-keygen.exe -lf -
    if ($LASTEXITCODE -ne 0 -or ($fp -split '\s+')[1] -cne $expected) {
        throw 'Guest fingerprint mismatch. Check the VMware console.'
    }
    if (!(Test-Path -LiteralPath $knownHosts)) {
        $key[0] | Out-File -FilePath $knownHosts -NoClobber -Encoding ascii
    }
    if ((Get-Content -LiteralPath $knownHosts -Raw).Trim() -cne $key[0]) {
        throw 'Unexpected local host key file. No entry was replaced.'
    }
    $sample.hostKeyVerified = $true
    $sshOptions = @('-T','-o','StrictHostKeyChecking=yes','-o','UpdateHostKeys=no',
        '-o','HostKeyAlgorithms=ssh-ed25519','-o','ConnectTimeout=5','-o','ClearAllForwardings=yes',
        '-o',('UserKnownHostsFile="' + $knownHosts.Replace('\','/') + '"'))
    $identity = Join-Path $state 'phase7-identity\id_ed25519'
    if (Test-Path -LiteralPath $identity) {
        $sshOptions += @('-i',$identity,'-o','IdentitiesOnly=yes')
    }
    if (!$Interactive) { $sshOptions += @('-o','BatchMode=yes') }
    $inspect = @'
set -eu
test "$(id -un)" = runner
test "$(hostname)" = campus-runner-server
awk '/^MemAvailable:/ {print "guestFreeMiB=" int($2/1024)}' /proc/meminfo
root=$(docker info --format '{{.DockerRootDir}}')
df -Pm "$root" | awk 'NR == 2 {print "dockerFreeMiB=" $4}'
ss -H -lnt | awk '$4 ~ /:(3307|6380)$/ {n++} END {print "guestPortConflicts=" n+0}'
docker ps -a --format '{{.Names}}' | awk '/^campus_perf_/ {n++} END {print "existingContainers=" n+0}'
docker volume ls --format '{{.Name}}' | awk '/^campus_perf_/ {n++} END {print "existingVolumes=" n+0}'
docker network ls --format '{{.Name}}' | awk '/^campus_perf_/ {n++} END {print "existingNetworks=" n+0}'
'@
    $remote = $inspect.Replace("`r",'') | & ssh.exe @sshOptions "runner@$guest" "tr -d '\r' | bash -o pipefail"
    if ($LASTEXITCODE -ne 0) { throw 'SSH login or guest inspection failed. Run Enable-PerformanceSsh.ps1 locally to enroll the dedicated key.' }
    $sample.sshAuthenticated = $true
    foreach ($name in 'guestFreeMiB','dockerFreeMiB','guestPortConflicts','existingContainers','existingVolumes','existingNetworks') {
        $values = @($remote | Where-Object { $_ -match "^$name=[0-9]+$" })
        if ($values.Count -ne 1) { throw "Missing or ambiguous guest metric: $name" }
        $sample[$name] = [long]($values[0].Split('=')[1])
    }
    if ($InspectServices) {
        $inspection = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'Inspect-ServiceUsage.sh')
        $inventory = $inspection.Replace("`r",'') | & ssh.exe @sshOptions "runner@$guest" "tr -d '\r' | bash -o pipefail"
        if ($LASTEXITCODE -ne 0) { throw 'Service inventory incomplete.' }
        $inventory | Out-File -Encoding utf8 -FilePath ($report + '.services.txt') -NoClobber
        $inventory
    }
    $sample.ready = $available -ge 2048 -and $ports.Count -eq 0 -and
        $sample.guestFreeMiB -ge 1792 -and $sample.dockerFreeMiB -ge 5120 -and
        $sample.guestPortConflicts -eq 0 -and $sample.existingContainers -eq 0 -and
        $sample.existingVolumes -eq 0 -and $sample.existingNetworks -eq 0
} finally {
    $sample | ConvertTo-Json | Out-File -Encoding utf8 -FilePath $report -NoClobber
    [pscustomobject]$sample | Format-List
    Write-Output "Report: $report"
}
if (!$sample.ready) { throw 'Creation paused. Check memory, storage and name/port conflicts.' }
