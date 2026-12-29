$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$manifest = Join-Path $root 'composeApp\build\desktop-launch\cli.args'
$java = 'D:\DevEnv\KomiBuild\jdk-21.0.13.1+2\bin\java.exe'
if (!(Test-Path -LiteralPath $java)) { $java = Join-Path $env:JAVA_HOME 'bin\java.exe' }
if (!(Test-Path -LiteralPath $manifest)) {
    [Console]::Error.WriteLine('Run gradlew.bat :composeApp:desktopLaunchClasspath first.')
    exit 1
}
& $java "@$manifest" @args
exit $LASTEXITCODE