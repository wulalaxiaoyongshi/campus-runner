[CmdletBinding()]
param([switch]$PrepareOnly,[switch]$RenewExpired)

$ErrorActionPreference = 'Stop'
$state = Join-Path $env:LOCALAPPDATA 'CampusRunner\Performance'
$known = Join-Path $state 'known_hosts'
$pin = 'SHA256:KV2oZMh1muf4dLa50E/Bey3MKrK/bkyDXhc1mttnh7A'
$lines = @(Get-Content -LiteralPath $known)
if ($lines.Count -ne 1 -or $lines[0] -notmatch '^192\.168\.89\.128 ssh-ed25519 ') {
    throw 'Run the pinned host check first.'
}
$fingerprint = $lines[0] | ssh-keygen.exe -lf -
if ($LASTEXITCODE -ne 0 -or ($fingerprint -split '\s+')[1] -cne $pin) {
    throw 'Guest identity mismatch.'
}
$folder = Join-Path $state 'phase7-identity'
if (!(Test-Path -LiteralPath $folder)) {
    $null = New-Item -ItemType Directory -Path $folder
}
if ((Get-Item -LiteralPath $folder -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) {
    throw 'Refusing a linked identity directory.'
}
$sid = [Security.Principal.WindowsIdentity]::GetCurrent().User
$principal = '*' + $sid.Value
& icacls.exe $folder /inheritance:r /grant:r "${principal}:(OI)(CI)F" | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Cannot protect key directory.' }
$key = Join-Path $folder 'id_ed25519'
if (!(Test-Path -LiteralPath $key) -and !(Test-Path -LiteralPath "$key.pub")) {
    # Pass the empty passphrase consistently across Windows PowerShell and PowerShell 7.
    $start = New-Object System.Diagnostics.ProcessStartInfo
    $start.FileName = (Get-Command ssh-keygen.exe).Source
    $start.Arguments = '-q -t ed25519 -C campus-perf-phase7 -N "" -f "' + $key + '"'
    $start.UseShellExecute = $false
    $start.CreateNoWindow = $true
    $process = [Diagnostics.Process]::Start($start)
    $process.WaitForExit()
    if ($process.ExitCode -ne 0) { throw 'Unable to generate dedicated identity.' }
}
if ((Get-Item -LiteralPath $key -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) {
    throw 'Refusing a linked identity file.'
}
# Windows OpenSSH creates an explicit file ACL independently of the directory ACL.
& icacls.exe $key /inheritance:r /grant:r "${principal}:F" | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Cannot protect identity file.' }
& icacls.exe $key /remove:g '*S-1-5-18' '*S-1-5-32-544' | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Cannot narrow identity permissions.' }
$rules = (Get-Acl -LiteralPath $key).GetAccessRules($true, $true, [Security.Principal.SecurityIdentifier])
if ($rules.Count -ne 1 -or $rules[0].IdentityReference.Value -ne $sid.Value) {
    throw 'Unexpected private key ACL.'
}
$public = (Get-Content -LiteralPath "$key.pub" -Raw).Trim()
if ($public -cnotmatch '^ssh-ed25519 [A-Za-z0-9+/=]+ campus-perf-phase7$') {
    throw 'Unexpected public key format.'
}
Write-Output 'Dedicated user-only identity ready.'
if ($PrepareOnly) { return }

# The guest derives the expiration time from its own clock. Never replace other entries.
$install = @'
set -eu
test "$(id -un)" = runner
test "$(hostname)" = campus-runner-server
test "${SSH_CONNECTION%% *}" = 192.168.89.1 || { echo "Unexpected SSH client address"; exit 1; }
umask 077
mkdir -p "$HOME/.ssh"
file="$HOME/.ssh/authorized_keys"
test ! -L "$file"
expiry=$(date -u -d '+8 hours' +%Y%m%d%H%M%SZ)
entry='from="192.168.89.1",restrict,port-forwarding,permitopen="127.0.0.1:3307",permitopen="127.0.0.1:6380",expiry-time="'$expiry'" __PUBLIC_KEY__'
(
    flock -x 9
    if [ '__RENEW__' = 1 ] && grep -Fq ' __PUBLIC_KEY__' "$file"; then
        prefix=${entry%expiry-time=*}
        old=$(grep -F ' __PUBLIC_KEY__' "$file" | tail -1)
        stamp=$(printf '%s\n' "$old" | sed -n 's/.*expiry-time="\([0-9]\{14\}Z\)" .*/\1/p')
        test -n "$stamp" && test "$old" = "${prefix}expiry-time=\"$stamp\" __PUBLIC_KEY__" || exit 2
        test "$stamp" \< "$(date -u +%Y%m%d%H%M%SZ)" || { echo 'Existing authorization has not expired'; exit 0; }
        printf '\n%s\n' "$entry" >&9
        echo "Renewed until $expiry"
    elif ! grep -Fq ' __PUBLIC_KEY__' "$file"; then
        printf '\n%s\n' "$entry" >&9
        echo "Authorization expires at $expiry"
    else
        echo 'Dedicated public key already present. Existing expiration preserved.'
    fi
) 9>>"$file"
'@
$payload = $install.Replace('__PUBLIC_KEY__', $public).Replace('__RENEW__',[string][int]$RenewExpired.IsPresent).Replace("`r",'')
$options = @('-T','-o','StrictHostKeyChecking=yes','-o','UpdateHostKeys=no',
    '-o','HostKeyAlgorithms=ssh-ed25519','-o','ConnectTimeout=6','-o','ClearAllForwardings=yes',
    '-o',('UserKnownHostsFile="' + $known.Replace('\','/') + '"'))
$payload | & ssh.exe @options -o PreferredAuthentications=password -o NumberOfPasswordPrompts=2 runner@192.168.89.128 "tr -d '\r' | bash -o pipefail"
if ($LASTEXITCODE -ne 0) { throw 'Interactive enrollment failed.' }
& (Join-Path $PSScriptRoot 'Test-PerformanceReadiness.ps1') -InspectServices
