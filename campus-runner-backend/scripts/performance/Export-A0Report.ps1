#requires -Version 7.2
[CmdletBinding()]
param([Parameter(Mandatory)][string]$Run,
      [string]$JMeterHome='D:\Softwares\apache-jmeter-5.6.3')
$ErrorActionPreference='Stop'
$dir=(Resolve-Path -LiteralPath $Run).Path
foreach ($plan in 'HTTP01','HTTP05'){
    if (Test-Path "$dir/$plan-html"){ throw 'Existing result preserved' }
    & "$env:JAVA_HOME/bin/java.exe" -Xms64m -Xmx256m -jar "$JMeterHome/bin/ApacheJMeter.jar" -g "$dir/$plan.jtl" -o "$dir/$plan-html" -j "$dir/$plan-report.log" '-Jjmeter.reportgenerator.overall_granularity=1000'
    if ($LASTEXITCODE -or !(Test-Path "$dir/$plan-html/index.html")){throw "HTML generation failed for $plan"}
}
