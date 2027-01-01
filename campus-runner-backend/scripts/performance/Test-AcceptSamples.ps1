[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Jtl,
    [Parameter(Mandatory)][long]$RunnerA,
    [Parameter(Mandatory)][long]$RunnerB
)
$ErrorActionPreference = 'Stop'
if ($RunnerA -le 0 -or $RunnerB -le 0 -or $RunnerA -eq $RunnerB) {
    throw 'Expected two distinct runner user IDs.'
}
$rows = @(Import-Csv -LiteralPath $Jtl)
if ($rows.Count -ne 2) { throw 'HTTP05 requires exactly two HTTP samples.' }
$outcomes = @{}
foreach ($row in $rows) {
    if ($row.success -ne 'true' -or $row.responseCode -ne '200' -or
        $row.label -notmatch '^HTTP05-(accepted|rejected)-([1-9][0-9]*)$') {
        throw 'Unexpected HTTP05 outcome. Inspect the assertion failure in the JTL.'
    }
    $userId = [long]$Matches[2]
    $outcome = $Matches[1]
    if ($userId -notin $RunnerA,$RunnerB -or $outcomes.ContainsKey($outcome)) {
        throw 'Runner or outcome mismatch.'
    }
    $outcomes[$outcome] = $userId
}
if ($outcomes.accepted -eq $outcomes.rejected) { throw 'Runner identity reused.' }
[pscustomobject]@{ winner=$outcomes.accepted; rejected=$outcomes.rejected }
