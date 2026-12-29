# 在源码根目录使用当前 JDK 和 Windows 自带的 .NET Framework 工具链。
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$jdk = (Resolve-Path $env:JAVA_HOME).Path
$compiler = (Resolve-Path "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319\csc.exe").Path
$icon = (Resolve-Path "$root\composeApp\src\jvmMain\resources\logo\starnexus.ico").Path
$version = (Select-String -Path "$root\gradle\libs.versions.toml" -Pattern '^projectVersionName = "(\d+\.\d+\.\d+)"').Matches[0].Groups[1].Value
$out = Join-Path $root ("build\windows\StarNexus-$version-" + (Get-Date -Format 'yyyyMMdd-HHmmss'))
$work = Join-Path $out 'work'
$standard = Join-Path $out 'standard'
$single = Join-Path $out 'single'
$source = Join-Path $work 'input'
Push-Location $root
try {
    & .\gradlew.bat :composeApp:desktopLaunchClasspath --offline --max-workers=3
    if ($LASTEXITCODE) { throw 'Gradle 构建失败' }
    New-Item -ItemType Directory -Path $out | Out-Null
    foreach ($dir in @($standard, $single, "$source\lib")) {
        [void][IO.Directory]::CreateDirectory($dir)
    }
    # 多个模块具有相同 JAR 名，按 Gradle 类路径顺序编号并用清单引用。
    $paths = [IO.File]::ReadAllLines("$root\composeApp\build\desktop-launch\classpath.txt")
    $names = for ($i = 0; $i -lt $paths.Length; $i++) {
        $name = 'lib/{0:d4}.jar' -f $i
        [IO.File]::Copy($paths[$i], (Join-Path $source $name), $false)
        $name
    }
    $main = 'zed.rainxch.githubstore.DesktopAppKt'
    $manifest = @("Manifest-Version: 1.0", "Main-Class: $main", ("Class-Path: " + $names[0]))
    foreach ($name in $names[1..($names.Count - 1)]) { $manifest += "  $name" }
    $manifest += ''
    [IO.File]::WriteAllLines("$work\manifest.mf", [string[]]$manifest, [Text.UTF8Encoding]::new($false))
    & "$jdk\bin\jar.exe" --create --file "$source\bootstrap.jar" --manifest "$work\manifest.mf"
    if ($LASTEXITCODE) { throw '生成启动清单失败' }
    Copy-Item -LiteralPath "$root\LICENSE" -Destination "$source\LICENSE"
    & "$jdk\bin\jpackage.exe" --type app-image --name StarNexus --app-version $version --icon $icon --dest $standard --input $source --main-jar bootstrap.jar --main-class $main --java-options '-Dstarnexus.portable=true' --java-options '-Dfile.encoding=UTF-8' --java-options '-Dcompose.application.configure.swing.globals=true' --add-modules ALL-MODULE-PATH
    if ($LASTEXITCODE) { throw 'jpackage 目录版构建失败' }
    $folder = "$standard\StarNexus"
    $files = Get-ChildItem -LiteralPath $folder -Recurse -File -Force | Sort-Object FullName
    $checks = foreach ($file in $files) {
        (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash + ' ' + $file.FullName.Substring($folder.Length + 1)
    }
    [IO.File]::WriteAllLines("$work\files.sha256", [string[]]$checks, [Text.UTF8Encoding]::new($false))
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::CreateFromDirectory($folder, "$work\app.zip", [IO.Compression.CompressionLevel]::Optimal, $false)
    & $compiler /nologo /codepage:65001 /target:winexe /platform:x64 /reference:System.IO.Compression.dll /reference:System.IO.Compression.FileSystem.dll "/win32icon:$icon" "/resource:$work\app.zip,app.zip" "/resource:$work\files.sha256,files.sha256" "/out:$single\StarNexus.exe" "$PSScriptRoot\StarNexusPortable.cs"
    if ($LASTEXITCODE) { throw '单文件构建失败' }
    Get-FileHash -Algorithm SHA256 -LiteralPath "$folder\StarNexus.exe","$single\StarNexus.exe" | Format-List
    Write-Output $out
} finally { Pop-Location }
