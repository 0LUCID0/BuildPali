<#
.SYNOPSIS
    Reliably clean Gradle build output for the BuildPali workspace on Windows.

.DESCRIPTION
    Replaces the old `scratch/safe_clean_build.py` rename hack. That script renamed
    every `build/` directory to `build_old_<timestamp>/` (to dodge Windows file locks)
    but never deleted the backups, so they accumulated and were committed to the repo.

    The real problem was file locks held by the Gradle daemon and a running Minecraft
    dev client. This script fixes that at the source:

        1. Stops the Gradle daemon (releases most `build/` locks).
        2. Optionally stops stray java/Minecraft dev processes rooted in THIS repo (-Force).
        3. Purges any legacy `build_old_*` backup snapshots (-PurgeOldBackups).
        4. Runs `gradlew clean`; if that still fails on locks, force-removes `build/` dirs.

    The workspace root is auto-detected (nearest ancestor with settings.gradle.kts),
    so there are no hard-coded paths and the script is safe to move/reuse.

.PARAMETER Force
    Also stop java.exe/javaw.exe processes whose command line references this repo
    (a lingering game window or daemon holding locks). Only repo-scoped processes are
    touched — other Java apps / IDEs are left alone.

.PARAMETER PurgeOldBackups
    Delete any leftover `build_old_*` directories from the old rename hack.

.EXAMPLE
    .\tools\scripts\clean-build.ps1
    .\tools\scripts\clean-build.ps1 -Force -PurgeOldBackups
#>
[CmdletBinding()]
param(
    [switch]$Force,
    [switch]$PurgeOldBackups
)

$ErrorActionPreference = 'Stop'

function Find-RepoRoot {
    $dir = $PSScriptRoot
    while ($dir) {
        if (Test-Path (Join-Path $dir 'settings.gradle.kts')) { return $dir }
        $parent = Split-Path $dir -Parent
        if ($parent -eq $dir) { break }
        $dir = $parent
    }
    throw "Could not locate settings.gradle.kts above '$PSScriptRoot'."
}

$repo = Find-RepoRoot
Write-Host "Workspace: $repo" -ForegroundColor Cyan

# Invoke the Gradle wrapper via `java` with a RELATIVE classpath from the repo root.
# gradlew.bat builds an absolute -classpath to gradle-wrapper.jar; when the workspace
# path contains non-ASCII characters (e.g. Korean) that classpath can be corrupted by
# the console code page, yielding "Could not find or load main class
# GradleWrapperMain". Running java ourselves with a relative classpath avoids that.
function Invoke-Gradle {
    param([Parameter(ValueFromRemainingArguments = $true)] [string[]] $GradleArgs)
    $javaExe = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }
    Push-Location $repo
    try {
        & $javaExe '-Dorg.gradle.appname=gradlew' -classpath 'gradle\wrapper\gradle-wrapper.jar' `
            org.gradle.wrapper.GradleWrapperMain @GradleArgs | Out-Host
        return $LASTEXITCODE
    } finally { Pop-Location }
}

# 1) Stop the Gradle daemon so it releases build/ file handles.
Write-Host "Stopping Gradle daemon..." -ForegroundColor Yellow
Invoke-Gradle --stop | Out-Null

# 2) Optionally stop stray repo-scoped java processes still holding locks.
if ($Force) {
    Write-Host "Stopping stray java processes rooted in this repo..." -ForegroundColor Yellow
    Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" -ErrorAction SilentlyContinue |
        Where-Object { $_.CommandLine -and $_.CommandLine.Contains($repo) } |
        ForEach-Object {
            Write-Host "  Stopping PID $($_.ProcessId)"
            Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
        }
    Start-Sleep -Seconds 2
}

# 3) Purge legacy build_old_* backups left by the old rename hack.
if ($PurgeOldBackups) {
    $old = Get-ChildItem $repo -Recurse -Directory -Filter 'build_old_*' -ErrorAction SilentlyContinue
    if ($old) {
        Write-Host "Purging $($old.Count) legacy build_old_* backup dir(s)..." -ForegroundColor Yellow
        $old | ForEach-Object { Remove-Item $_.FullName -Recurse -Force -ErrorAction SilentlyContinue }
    }
}

# 4) Proper clean; fall back to force-removing build/ dirs if locks persist.
Write-Host "Running gradlew clean..." -ForegroundColor Yellow
$cleanExit = Invoke-Gradle clean
if ($cleanExit -ne 0) {
    Write-Warning "gradlew clean failed (lingering locks?). Force-removing build/ directories."
    Get-ChildItem $repo -Recurse -Directory -Filter 'build' -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -notmatch '\\\.gradle(\\|$)' } |
        ForEach-Object { Remove-Item $_.FullName -Recurse -Force -ErrorAction SilentlyContinue }
}

Write-Host "Clean complete." -ForegroundColor Green
