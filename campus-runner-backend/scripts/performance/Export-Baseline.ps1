#requires -Version 7.2
[CmdletBinding()]
param([string]$JMeterHome='D:\Softwares\apache-jmeter-5.6.3')
$ErrorActionPreference='Stop'
$dest=python.exe -B "$PSScriptRoot/report.py"
if($LASTEXITCODE -ne 0 -or !$dest){throw 'Aggregation failed'}
$dest
& "$env:JAVA_HOME/bin/java.exe" -Xms64m -Xmx256m -jar "$JMeterHome/bin/ApacheJMeter.jar" -g "$dest/accepted-windows.jtl" -o "$dest/jmeter" -j "$dest/export.log" '-Jjmeter.reportgenerator.overall_granularity=10000'
if($LASTEXITCODE -or !(Test-Path "$dest/jmeter/index.html")){throw 'JMeter report failed'}
