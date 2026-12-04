# Deletes archived docs older than a retention period, keeping README files.

param(
    [string]$DocsRoot,
    [int]$RetainDays = 30,
    [string[]]$ExcludeNames = @("README.md"),
    [string]$ExcludeKeyword = "",
    [switch]$DryRun
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

if (-not $DocsRoot) {
    $projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
    $DocsRoot = Join-Path $projectRoot "docs"
}

$archiveRoot = Join-Path $DocsRoot "archive"
if (-not (Test-Path -LiteralPath $archiveRoot)) {
    Write-Host "Archive directory not found: $archiveRoot"
    exit 0
}

$cutoff = (Get-Date).AddDays(-1 * $RetainDays)
$files = Get-ChildItem -LiteralPath $archiveRoot -Recurse -File -Filter "*.md"

$targets = $files | Where-Object {
    $isOld = $_.LastWriteTime -lt $cutoff
    $isExcludedName = $ExcludeNames -contains $_.Name
    $isExcludedKeyword = ($ExcludeKeyword -ne "" -and $_.Name -like "*$ExcludeKeyword*")
    $isOld -and -not $isExcludedName -and -not $isExcludedKeyword
}

if ($targets.Count -eq 0) {
    Write-Host "No archive docs to remove. RetainDays=$RetainDays"
    exit 0
}

Write-Host "Found $($targets.Count) archive docs older than $RetainDays days."
foreach ($file in $targets) {
    if ($DryRun) {
        Write-Host "[DRY RUN] Remove: $($file.FullName)"
    } else {
        Remove-Item -LiteralPath $file.FullName -Force
        Write-Host "Removed: $($file.FullName)"
    }
}

if (-not $DryRun) {
    # Remove empty directories after file cleanup.
    Get-ChildItem -LiteralPath $archiveRoot -Recurse -Directory |
        Sort-Object FullName -Descending |
        ForEach-Object {
            if (-not (Get-ChildItem -LiteralPath $_.FullName -Force)) {
                Remove-Item -LiteralPath $_.FullName -Force
                Write-Host "Removed empty dir: $($_.FullName)"
            }
        }
}

Write-Host "Cleanup done. DryRun=$DryRun"
