function Get-ZentraSandboxReport {
    param([hashtable]$Facts)
    $checks = [ordered]@{}
    foreach ($key in 'Client','Edition','Architecture','Memory','Disk','Cores','Virtualization','Feature') {
        $checks[$key] = if ($null -eq $Facts[$key]) { 'Unknown' }
        elseif ($Facts[$key] -eq $true) { 'Pass' }
        else { 'Fail' }
    }
    $status = if ($checks.Values -contains 'Fail') { 'Blocked' }
    elseif ($checks.Values -contains 'Unknown') { 'Unknown' }
    else { 'NeedsVerification' }
    [pscustomobject]@{ Status = $status; Checks = $checks; CanLaunch = $false }
}

function Read-ZentraSandboxFacts {
    $ErrorActionPreference = 'Stop'
    $facts = @{}
    try {
        $os = Get-CimInstance Win32_OperatingSystem
        if ($os.BuildNumber -and $os.ProductType) {
            $facts.Client = $os.ProductType -eq 1 -and [int]$os.BuildNumber -ge 18362
        }
        if ($os.OperatingSystemSKU) {
            $facts.Edition = $os.OperatingSystemSKU -in 4,27,48,49,121,122,125,126,161,162,164,165
        }
        if ($os.SystemDrive -match '^[A-Za-z]:$') {
            $disk = Get-CimInstance Win32_LogicalDisk -Filter ('DeviceID=''{0}''' -f $os.SystemDrive)
            if ($null -ne $disk.FreeSpace) { $facts.Disk = $disk.FreeSpace -ge 1GB }
        }
    } catch { Write-Verbose 'OS or disk unavailable' }
    try {
        $ram = @(Get-CimInstance Win32_PhysicalMemory)
        if ($ram.Count -and !($ram | Where-Object { !$_.Capacity })) {
            $facts.Memory = ($ram | Measure-Object Capacity -Sum).Sum -ge 4GB
        }
    } catch { Write-Verbose 'RAM unavailable' }
    try {
        $cpu = @(Get-CimInstance Win32_Processor)
        if ($cpu.Count -and !($cpu | Where-Object { !$_.NumberOfCores })) {
            $facts.Cores = ($cpu | Measure-Object NumberOfCores -Sum).Sum -ge 2
        }
        if ($cpu.Count -and $null -ne $cpu[0].Architecture) {
            if ($cpu[0].Architecture -ne 12) { $facts.Architecture = $cpu[0].Architecture -eq 9 }
            elseif ($os.BuildNumber) { $facts.Architecture = [int]$os.BuildNumber -ge 22621 }
        }
        if ($cpu.Count -and !($cpu | Where-Object { $_.VirtualizationFirmwareEnabled -ne $true })) {
            $facts.Virtualization = $true
        } elseif ((Get-CimInstance Win32_ComputerSystem).HypervisorPresent -eq $false -and
            ($cpu | Where-Object { $_.VirtualizationFirmwareEnabled -eq $false })) {
            $facts.Virtualization = $false
        }
    } catch { Write-Verbose 'CPU unavailable' }
    try {
        $feature = Get-CimInstance Win32_OptionalFeature -Filter 'Name=''Containers-DisposableClientVM'''
        if ($feature.InstallState -in 1,2,3) { $facts.Feature = $feature.InstallState -eq 1 }
    } catch { Write-Verbose 'Feature unavailable' }
    return $facts
}
