. "$PSScriptRoot/../core/data/src/jvmMain/resources/ZentraSandbox.ps1"

if ($MyInvocation.InvocationName -ne '.') {
    Get-ZentraSandboxReport (Read-ZentraSandboxFacts) | ConvertTo-Json -Depth 3
}
