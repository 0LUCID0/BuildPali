<#
.SYNOPSIS
    Runs BuildPali's in-game Editor Interaction Regression Harness across N fresh
    Minecraft client shards and merges the resulting shard reports.

.DESCRIPTION
    Running all 392+ in-game cases in a single 1-hour+ Minecraft client session
    can exhaust client graphics/font atlas resources (e.g. BitmapFont NativeImage).
    This script executes each shard k/N in a clean JVM with a dedicated world lane
    ((k - 1) % 8), collects editor-test-report-shard-kofN.txt from the shared
    mc-run directory, and writes a combined editor-test-report-merged.txt.

.EXAMPLE
    .\tools\scripts\run-editor-tests-sharded.ps1 -Shards 4
    .\tools\scripts\run-editor-tests-sharded.ps1 -Shards 2 -Level e2e
    .\tools\scripts\run-editor-tests-sharded.ps1 -Shards 1 -Suite contract,ai-mcp
    .\tools\scripts\run-editor-tests-sharded.ps1 -Shards 4 -StartShard 3 -EndShard 4
#>
[CmdletBinding()]
param(
    [ValidateRange(1, 16)]
    [int]$Shards = 4,

    [ValidateRange(1, 16)]
    [int]$StartShard = 1,

    [ValidateRange(1, 16)]
    [int]$EndShard = 0,

    [string]$Level = "",
    [string]$Suite = "",
    [string]$Only = "",

    [switch]$GuiOnly,
    [switch]$IncludeAuditOnLastShard,

    [string]$JavaHome = $(if ($env:JAVA_HOME) { $env:JAVA_HOME } else { Join-Path $env:USERPROFILE ".jdks\temurin-25.0.5" }),
    [string]$RunDir = ""
)

$ErrorActionPreference = "Stop"

if ($EndShard -le 0) {
    $EndShard = $Shards
}
if ($StartShard -gt $EndShard -or $EndShard -gt $Shards) {
    throw "Invalid shard range: StartShard=$StartShard, EndShard=$EndShard, Shards=$Shards"
}

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
if ([string]::IsNullOrWhiteSpace($RunDir)) {
    $RunDir = Join-Path (Split-Path $repoRoot -Parent) ".gradle\mc-run"
}

if (Test-Path $JavaHome) {
    $env:JAVA_HOME = $JavaHome
}

$gradleTask = if ($GuiOnly) { ":gui:mod-fabric-1_21_1:runClient" } else { ":core:mod-fabric-1_21_1:runAllModsClient" }
$gradlew = Join-Path $repoRoot "gradlew.bat"

Write-Host "[EditorTest-Sharded] Task   : $gradleTask"
Write-Host "[EditorTest-Sharded] Shards : $StartShard..$EndShard of $Shards"
Write-Host "[EditorTest-Sharded] RunDir : $RunDir"

$shardSummaries = New-Object System.Collections.Generic.List[string]
$mergedBodies = New-Object System.Collections.Generic.List[string]
$failLines = New-Object System.Collections.Generic.List[string]
$totalPass = 0
$totalRan = 0
$totalRestored = 0
$anyShardError = $false

for ($i = $StartShard; $i -le $EndShard; $i++) {
    $lane = ($i - 1) % 8
    $reportName = "editor-test-report-shard-${i}of${Shards}.txt"
    $reportPath = Join-Path $RunDir $reportName
    if (Test-Path $reportPath) {
        Remove-Item -Force $reportPath
    }

    $args = @(
        $gradleTask,
        "-PeditorTest",
        "-PeditorTestShard=$i/$Shards",
        "-PeditorTestLane=$lane",
        "-PeditorTestReport=$reportName",
        "--console=plain"
    )
    if (-not [string]::IsNullOrWhiteSpace($Level)) { $args += "-PeditorTestLevel=$Level" }
    if (-not [string]::IsNullOrWhiteSpace($Suite)) { $args += "-PeditorTestSuite=$Suite" }
    if (-not [string]::IsNullOrWhiteSpace($Only))  { $args += "-PeditorTestOnly=$Only" }
    if ($IncludeAuditOnLastShard -and $i -eq $Shards) {
        $args += "-PeditorTestAudit=true"
    }

    Write-Host ""
    Write-Host "[EditorTest-Sharded] === Starting shard $i/$Shards (lane=$lane) ==="
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    Push-Location $repoRoot
    try {
        & $gradlew @args
        $exitCode = $LASTEXITCODE
    } finally {
        Pop-Location
    }
    $sw.Stop()
    $elapsed = $sw.Elapsed.ToString("hh\:mm\:ss")

    if ($exitCode -ne 0) {
        $anyShardError = $true
        $shardSummaries.Add("  shard $i/$Shards : CRASH/ERROR (exit=$exitCode, elapsed=$elapsed)")
        Write-Warning "[EditorTest-Sharded] Shard $i/$Shards exited with code $exitCode after $elapsed"
        continue
    }

    if (-not (Test-Path $reportPath)) {
        $anyShardError = $true
        $shardSummaries.Add("  shard $i/$Shards : MISSING REPORT (elapsed=$elapsed)")
        Write-Warning "[EditorTest-Sharded] Report not found at $reportPath"
        continue
    }

    $content = Get-Content -Path $reportPath -Raw -Encoding UTF8
    $mergedBodies.Add("=== Shard $i/$Shards (lane=$lane, elapsed=$elapsed) ===`n$content")

    $sPass = 0
    $sRan = 0
    $sRestored = 0
    foreach ($line in ($content -split "`r?`n")) {
        if ($line -match '^\s*applied\s*:\s*(\d+)\s*/\s*(\d+)') {
            $sPass = [int]$Matches[1]
            $sRan = [int]$Matches[2]
        } elseif ($line -match '^\s*restored\s*:\s*(\d+)\s*/\s*(\d+)') {
            $sRestored = [int]$Matches[1]
        } elseif ($line -match '^\s+(\S+)\s+apply=false\b') {
            $failLines.Add("  [shard $i/$Shards] $line")
            $anyShardError = $true
        }
    }

    $totalPass += $sPass
    $totalRan += $sRan
    $totalRestored += $sRestored
    $shardSummaries.Add("  shard $i/$Shards : applied $sPass/$sRan, restored $sRestored/$sRan (elapsed=$elapsed)")
    Write-Host "[EditorTest-Sharded] Shard $i/$Shards done: applied $sPass/$sRan, restored $sRestored/$sRan ($elapsed)"
}

$mergedPath = Join-Path $RunDir "editor-test-report-merged.txt"
$header = @(
    "BuildPali Editor Interaction Sharded Regression Report",
    "======================================================",
    "Task   : $gradleTask",
    "Shards : $StartShard..$EndShard of $Shards",
    "Level  : $(if ($Level) { $Level } else { 'all' })",
    "Suite  : $(if ($Suite) { $Suite } else { 'all' })",
    "Only   : $(if ($Only)  { $Only  } else { 'none' })",
    "",
    "[Per-Shard Summary]"
) + $shardSummaries + @(
    "------------------------------------------------------",
    "  TOTAL applied  : $totalPass / $totalRan",
    "  TOTAL restored : $totalRestored / $totalRan",
    "  TOTAL failed   : $($failLines.Count)"
)

if ($failLines.Count -gt 0) {
    $header += ""
    $header += "[Failed Cases]"
    $header += $failLines
}

$fullReport = ($header -join "`n") + "`n`n" + ($mergedBodies -join "`n`n")
if (Test-Path $RunDir) {
    Set-Content -Path $mergedPath -Value $fullReport -Encoding UTF8
    Write-Host ""
    Write-Host "[EditorTest-Sharded] Merged report written: $mergedPath"
}

Write-Host ""
$header | ForEach-Object { Write-Host $_ }

if ($anyShardError) {
    exit 1
}
exit 0
