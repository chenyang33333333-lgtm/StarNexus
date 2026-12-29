$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Set-Location -LiteralPath $root
$dev = 'D:\DevEnv\KomiBuild'
$log = Join-Path $dev 'star-launch.log'
$mutex = [Threading.Mutex]::new($false, 'Local\StarNexus.DesktopLauncher')
function Request-StarWindow {
    $client = [Net.Sockets.TcpClient]::new()
    try {
        $ticket = $client.BeginConnect('127.0.0.1', 47632, $null, $null)
        if (!$ticket.AsyncWaitHandle.WaitOne(350)) { return $false }
        $client.EndConnect($ticket)
        $client.ReceiveTimeout = 1800
        $stream = $client.GetStream()
        $bytes = [Text.Encoding]::ASCII.GetBytes("starnexus:show-window`n")
        $stream.Write($bytes, 0, $bytes.Length)
        return ($stream.ReadByte() -eq 79 -and $stream.ReadByte() -eq 75)
    } catch { return $false }
    finally { $client.Dispose() }
}
$owned = $false
try {
    try { $owned = $mutex.WaitOne(0) } catch [Threading.AbandonedMutexException] { $owned = $true }
    if (Request-StarWindow) { exit 0 }
    if (!$owned) { exit 0 }
    $env:JAVA_HOME = "$dev\jdk-21.0.13.1+2"
    $env:GRADLE_USER_HOME = "$dev\gradle"
    $env:ANDROID_USER_HOME = "$dev\android-user"
    $env:TEMP = $env:TMP = "$dev\tmp"
    $runtime = "$dev\StarNexusRuntime"
    [void][IO.Directory]::CreateDirectory($runtime)
    $existing = Get-CimInstance Win32_Process -Filter "Name='javaw.exe' OR Name='java.exe'" |
        Where-Object { $_.CommandLine -like "*$runtime\launch.args*" -or ($_.CommandLine -like "*$root\composeApp\build\libs\*" -and $_.CommandLine -like '*zed.rainxch.githubstore.DesktopAppKt*') }
    if ($existing) { exit 0 }
    & "$env:ComSpec" /d /c "gradlew.bat :composeApp:desktopLaunchClasspath --offline --max-workers=3 > $dev\star-source.log 2>&1"
    if ($LASTEXITCODE -ne 0) { throw 'Gradle failed. See star-source.log' }
    $paths = foreach ($file in [IO.File]::ReadAllLines("$root\composeApp\build\desktop-launch\classpath.txt")) {
        if ($file.StartsWith("$root\", [StringComparison]::OrdinalIgnoreCase)) {
            $copy = Join-Path $runtime $file.Substring($root.Length + 1)
            [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($copy))
            if (!(Test-Path -LiteralPath $copy) -or [IO.File]::GetLastWriteTimeUtc($file) -ne [IO.File]::GetLastWriteTimeUtc($copy)) {
                [IO.File]::Copy($file, $copy, $true)
            }
            $copy
        } else { $file }
    }
    $cp = ($paths -join ';').Replace('\','/')
    $arguments = @('-Dcompose.application.configure.swing.globals=true','-Dfile.encoding=UTF-8','-cp', ('"' + $cp + '"'), 'zed.rainxch.githubstore.DesktopAppKt')
    [IO.File]::WriteAllLines("$runtime\launch.args", [string[]]$arguments, [Text.UTF8Encoding]::new($false))
    & "$env:ComSpec" /d /c "$env:JAVA_HOME\bin\java.exe @$runtime\launch.args > $runtime\session.log 2>&1"
    if ($LASTEXITCODE -ne 0) { throw 'Application failed. See StarNexusRuntime\session.log' }
} catch {
    Add-Content -LiteralPath $log -Value "$(Get-Date -Format s) $($_.Exception.Message)"
    exit 1
} finally {
    if ($owned) { $mutex.ReleaseMutex() }
    $mutex.Dispose()
}
