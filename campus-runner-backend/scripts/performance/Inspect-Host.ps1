[CmdletBinding()]
param(
    [string]$VmPath = 'D:\Develop\Environments\VMs\Campus-Runner-Server\Campus-Runner-Server.vmx',
    [string]$VmRun = 'C:\Program Files (x86)\VMware\VMware Workstation\vmrun.exe',
    [string]$JMeterHome = 'D:\Softwares\apache-jmeter-5.6.3'
)
$ErrorActionPreference = 'Stop'
$os = Get-CimInstance Win32_OperatingSystem
$cpu = Get-CimInstance Win32_Processor
$guest = & $VmRun -T ws getGuestIPAddress $VmPath
if ($LASTEXITCODE -ne 0 -or $guest -ne '192.168.89.128') {
    throw 'Unexpected guest IP. Verify the VM and project configuration before probing ports.'
}
$jmeterJar = Join-Path $JMeterHome 'bin\ApacheJMeter.jar'
$java = Join-Path $env:JAVA_HOME 'bin\java.exe'
$jmeterLog = Join-Path $env:TEMP ("campus-jmeter-" + [guid]::NewGuid().ToString('N') + '.log')
$version = & $java '-Xms32m' '-Xmx128m' '-jar' $jmeterJar '-j' $jmeterLog '-v' 2>&1
if ($LASTEXITCODE -ne 0) { throw "JMeter version check failed. See $jmeterLog" }
$versionLine = $version | Select-String '\d+\.\d+\.\d+\s*$' | Select-Object -Last 1
$ports = @(Get-NetTCPConnection -State Listen | Where-Object LocalPort -in 3306,3307,6379,6380,8080,8088,9876,10911)
$results = foreach ($port in 22,3306,6379,9876,10911,3307,6380) {
    $client = [Net.Sockets.TcpClient]::new()
    try {
        $connected = $client.ConnectAsync($guest, $port).Wait(1800)
        $status = if ($connected) { 'connected' } else { 'timeout' }
    } catch {
        $status = $_.Exception.GetBaseException().GetType().Name
    } finally {
        $client.Dispose()
    }
    [pscustomobject]@{port=$port; tcp=$status}
}
[ordered]@{
    sampledAt = (Get-Date).ToString('o')
    windows = $os.Caption
    cpu = $cpu.Name
    cores = $cpu.NumberOfCores
    logical = $cpu.NumberOfLogicalProcessors
    memoryMiB = [math]::Round($os.TotalVisibleMemorySize / 1024)
    availableMiB = [math]::Round($os.FreePhysicalMemory / 1024)
    disks = @(Get-PSDrive -PSProvider FileSystem | Where-Object Name -in 'C','D' |
        Select-Object Name,@{Name='freeGiB';Expression={[math]::Round($_.Free/1GB,2)}})
    java = $java
    javaVersion = (& $java '-version' 2>&1 | Select-String 'version "' | Select-Object -First 1).Line
    maven = (Get-Command mvn.cmd).Source
    mavenVersion = (& mvn.cmd -version | Select-String 'Apache Maven' | Select-Object -First 1).Line
    jmeter = $jmeterJar
    jmeterVersion = [regex]::Match([string]$versionLine, '\d+\.\d+\.\d+\s*$').Value.Trim()
    windowsListeners = @($ports | Select-Object LocalAddress,LocalPort)
    vm = $guest
    vmSettings = @(Get-Content -LiteralPath $VmPath | Select-String '^(numvcpus|memsize|ethernet0.connectionType)\s*=' | ForEach-Object Line)
    guestTcp = @($results)
} | ConvertTo-Json -Depth 4
