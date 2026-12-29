param([Parameter(Mandatory=$true)][string]$PackageRoot, [switch]$TestRepair, [string]$PreviousPackageRoot)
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
[void][IO.Directory]::CreateDirectory("$lab\Local\GithubStore")
[IO.File]::WriteAllText("$lab\Local\GithubStore\download-folders.properties",'ask=false')
[IO.File]::WriteAllText("$lab\hosts",'127.0.0.1 localhost')
Write-Output $lab
$cases = @($standard,$single,$single)
if ($TestRepair) { $cases += $single }
if ($PreviousPackageRoot) {
    $previous = (Resolve-Path -LiteralPath "$PreviousPackageRoot\standard\StarNexus\StarNexus.exe").Path
    $cases = @($previous) + $cases
}
for ($index = 0; $index -lt $cases.Count; $index++) {
    $exe = $cases[$index]
    if ($TestRepair -and $index -eq ($cases.Count - 1)) {
        $cached = @(Get-ChildItem -LiteralPath "$lab\Local\StarNexus\Runtime" -Directory)
        if ($cached.Count -ne 1) { throw '未复用运行缓存' }
        $probe = Join-Path $cached[0].FullName 'app\LICENSE'
        if (!(Test-Path -LiteralPath $probe -PathType Leaf)) { throw '测试样本缺失' }
        $expected = (Get-FileHash -LiteralPath $probe).Hash
        [IO.File]::WriteAllText($probe, 'StarNexus isolated repair test')
    }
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
    $target = if ($exe -ne $single) { $exe } else { "$lab\Local\StarNexus\Runtime\*\StarNexus.exe" }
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
    $root.Refresh()
    if ($exe -eq $single -and $root.MainWindowTitle -eq 'StarNexus · 启动') { throw '启动提示未退出' }
    if (!$window.Responding -or $window.MainWindowTitle -ne 'StarNexus') { throw '窗口未响应' }
    if (!$window.CloseMainWindow() -or !$root.WaitForExit(15000) -or $root.ExitCode -ne 0) { throw '未正常退出' }
    if ($PreviousPackageRoot) {
        $old = "$lab\Roaming\Komi-Store"
        if ($index -eq 0) {
            $db = Get-Item -LiteralPath "$old\github_store.db"
            if ($db.Length -lt 4096) { throw '旧程序未创建数据库' }
            $snapshot = Get-ChildItem -LiteralPath $old -File | Get-FileHash
            Write-Output "旧版测试资料生成成功，$elapsed s"
            continue
        }
        foreach ($item in $snapshot) {
            if ((Get-FileHash -LiteralPath $item.Path).Hash -ne $item.Hash) { throw '旧版资料变动' }
        }
        if (!(Test-Path -LiteralPath "$lab\Roaming\StarNexus\Profile\github_store.db")) { throw '数据库未迁移' }
    }
    foreach ($profile in @('Komi-Store','StarNexus\Profile')) {
        if ([IO.File]::ReadAllText("$lab\Roaming\$profile\window-close.txt").Trim() -ne 'EXIT') { throw '窗口偏好未保留' }
    }
    if (!(Test-Path -LiteralPath "$lab\Local\StarNexus\logs\session.log")) { throw '缺少新路径的启动日志' }
    if (!(Test-Path -LiteralPath "$lab\Local\StarNexus\Storage\download-folders.properties")) { throw '下载设置迁移失败' }
    Write-Output "$exe $elapsed s  OK"
}
if (@(Get-ChildItem -LiteralPath "$out\single" -Force).Count -ne 1) { throw '单文件目录新增了文件' }
if ($TestRepair) {
    $backup = @(Get-ChildItem -LiteralPath "$lab\Local\StarNexus\Runtime" -Directory -Filter '*.damaged-*')
    if ($backup.Count -ne 1 -or (Get-FileHash -LiteralPath $probe).Hash -ne $expected) { throw '缓存修复失败' }
    if ([IO.File]::ReadAllText((Join-Path $backup[0].FullName 'app\LICENSE')) -ne 'StarNexus isolated repair test') { throw '原文件未保留' }
    Write-Output '损坏缓存已恢复，隔离副本已保留'
} elseif (@(Get-ChildItem -LiteralPath "$lab\Local\StarNexus\Runtime" -Directory).Count -ne 1) { throw '未复用运行缓存' }
Get-FileHash -LiteralPath $standard,$single -Algorithm SHA256 | Format-List
