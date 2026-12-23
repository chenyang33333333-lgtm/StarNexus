$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/SandboxPreflight.ps1"
function Assert-Report($facts, $expected) {
    $report = Get-ZentraSandboxReport $facts
    if ($report.Status -ne $expected -or $report.CanLaunch -ne $false) { throw "Expected $expected" }
}
$all = @{ Client=$true; Edition=$true; Architecture=$true; Memory=$true; Disk=$true; Cores=$true; Virtualization=$true; Feature=$true }
Assert-Report $all NeedsVerification
Assert-Report @{} Unknown
foreach ($key in $all.Keys) {
    $sample = $all.Clone()
    $sample.Remove($key)
    Assert-Report $sample Unknown
    $sample[$key] = $false
    Assert-Report $sample Blocked
}
Assert-Report @{ Feature=$false } Blocked
'19 checks passed'
