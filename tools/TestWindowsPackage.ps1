param([Parameter(Mandatory=$true)][string]$PackageRoot)
$ErrorActionPreference = 'Stop'
$out = (Resolve-Path -LiteralPath $PackageRoot).Path
$single = (Resolve-Path -LiteralPath "$out\single\StarNexus.exe").Path
$standard = (Resolve-Path -LiteralPath "$out\standard\StarNexus\StarNexus.exe").Path
if (@(Get-ChildItem -LiteralPath "$out\single" -Force).Count -ne 1) { throw '单文件目录含其他内容' }
if ([Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners().Port -contains 47632) {
    throw '已有实例占用 47632，避免把验证请求转发给现有窗口'
}
$lab = Join-Path (Resolve-Path 'D:\DevEnv\KomiBuild\tmp').Path ('sn-verify-' + [guid]::NewGuid().ToString('N'))
foreach ($dir in @("$lab\Roaming\Komi-Store","$lab\Local","$lab\tmp")) { [void][IO.Directory]::CreateDirectory($dir) }
[IO.File]::WriteAllText("$lab\Roaming\Komi-Store\window-close.txt",'EXIT')
[IO.File]::WriteAllText("$lab\hosts",'127.0.0.1 localhost')
Write-Output $lab
foreach ($exe in @($standard,$single,$single)) {
    $start = [DateTime]::Now
    $options = [Diagnostics.ProcessStartInfo]::new($exe)
    $options.UseShellExecute = $false
    $options.WorkingDirectory = Split-Path $exe
    $options.EnvironmentVariables['USERPROFILE'] = $lab
    $options.EnvironmentVariables['LOCALAPPDATA'] = "$lab\Local"
    $options.EnvironmentVariables['APPDATA'] = "$lab\Roaming"
    $options.EnvironmentVariables['TEMP'] = "$lab\tmp"
    $options.EnvironmentVariables['TMP'] = "$lab\tmp"
    $options.EnvironmentVariables['JAVA_TOOL_OPTIONS'] = "-Duser.home=$lab -Djdk.net.hosts.file=$lab\hosts -Djava.io.tmpdir=$lab\tmp"
    $root = [Diagnostics.Process]::Start($options)
    $target = if ($exe -eq $standard) { $standard } else { "$lab\Local\StarNexus\Runtime\*\StarNexus.exe" }
    $window = $null
    for ($i = 0; $i -lt 160; $i++) {
        Start-Sleep -Milliseconds 250
        $window = Get-Process -Name StarNexus -ErrorAction SilentlyContinue | Where-Object {
            $_.MainWindowTitle -eq 'StarNexus' -and $_.Path -like $target -and $_.StartTime -ge $start.AddSeconds(-1)
        } | Select-Object -First 1
        if ($window -or $root.HasExited) { break }
    }
    if (!$window) { throw "未找到本次测试窗口 $exe" }
    $elapsed = [math]::Round(([DateTime]::Now - $start).TotalSeconds, 2)
    Start-Sleep -Seconds 3
    $window.Refresh()
    if (!$window.Responding -or $window.MainWindowTitle -ne 'StarNexus') { throw '窗口未响应' }
    if (!$window.CloseMainWindow() -or !$root.WaitForExit(15000) -or $root.ExitCode -ne 0) { throw '未正常退出' }
    Write-Output "$exe $elapsed s  OK"
}
if (@(Get-ChildItem -LiteralPath "$out\single" -Force).Count -ne 1) { throw '单文件目录新增了文件' }
if (@(Get-ChildItem -LiteralPath "$lab\Local\StarNexus\Runtime" -Directory).Count -ne 1) { throw '未复用运行缓存' }
Get-FileHash -LiteralPath $standard,$single -Algorithm SHA256 | Format-List
