# Registers a Windows scheduled task that runs the docs archive cleanup periodically.

param(
    [string]$TaskName = "BuildPaliDocsArchiveCleanup",
    [string]$ScriptPath,
    [int]$RetainDays = 30,
    [string]$At = "03:30"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

if (-not $ScriptPath) {
    $ScriptPath = Join-Path $PSScriptRoot "cleanup_docs_archive.ps1"
}

if (-not (Test-Path -LiteralPath $ScriptPath)) {
    throw "Cleanup script not found: $ScriptPath"
}

$command = "powershell.exe"
$args = "-NoProfile -ExecutionPolicy Bypass -File `"$ScriptPath`" -RetainDays $RetainDays"

$action = New-ScheduledTaskAction -Execute $command -Argument $args
$trigger = New-ScheduledTaskTrigger -Daily -At $At
$principal = New-ScheduledTaskPrincipal -UserId $env:UserName -LogonType Interactive -RunLevel Limited

Register-ScheduledTask -TaskName $TaskName -Action $action -Trigger $trigger -Principal $principal -Force | Out-Null
Write-Host "Scheduled task registered: $TaskName at $At (RetainDays=$RetainDays)"
