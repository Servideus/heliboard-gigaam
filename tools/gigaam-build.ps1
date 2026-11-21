# Builds the fork on Windows. Same workarounds as gigaam-android-ime/scripts/verify-build.ps1:
# Gradle leaves ReadOnly on its folders, and Java's AF_UNIX pipe fails with an 8.3 TEMP path.
param([string[]] $Tasks = @('assembleDebug'))

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$socketDirectory = Join-Path $projectRoot '.gradle/socket-tmp'
New-Item -ItemType Directory -Force $socketDirectory | Out-Null
$gradleDirs = (Join-Path $projectRoot 'app\build'), (Join-Path $projectRoot '.gradle')
@(Get-Item -Force $gradleDirs -ErrorAction SilentlyContinue) +
    @(Get-ChildItem -Recurse -Force -Directory $gradleDirs -ErrorAction SilentlyContinue) |
    ForEach-Object { $_.Attributes = $_.Attributes -band -bnot [IO.FileAttributes]::ReadOnly }
$previousOptions = $env:JAVA_TOOL_OPTIONS
try {
    $env:JAVA_TOOL_OPTIONS = "$previousOptions `"-Djdk.net.unixdomain.tmpdir=$socketDirectory`""
    Push-Location $projectRoot
    $ErrorActionPreference = 'Continue'
    try {
        & './gradlew.bat' --no-daemon @Tasks --console=plain
        if ($LASTEXITCODE -ne 0) { throw 'Build failed.' }
    } finally { Pop-Location }
} finally { $env:JAVA_TOOL_OPTIONS = $previousOptions }
