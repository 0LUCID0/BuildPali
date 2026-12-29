# Bridges an MCP client speaking stdio to the BuildPali MCP HTTP server, adding the program's key.

param(
    [string]$Url = "http://127.0.0.1:25580/mcp",
    [string]$KeyFile = "",
    [string]$Key = $env:BUILDPALI_MCP_KEY
)

$ErrorActionPreference = "Stop"
$repoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$cpFile = Join-Path $repoRoot "ai\logic\build\runtime-classpath.txt"
$aiJar = Get-ChildItem -Path (Join-Path $repoRoot "ai\logic\build\libs") -Filter "*.jar" -ErrorAction SilentlyContinue | Select-Object -First 1

if (-not $aiJar) {
    Write-Error "BuildPali ai:logic jar not found. Run: .\gradlew.bat :ai:logic:jar :ai:logic:exportClasspath"
    exit 1
}

$cp = $aiJar.FullName
if (Test-Path $cpFile) {
    $extra = (Get-Content $cpFile -Raw).Trim()
    if ($extra) { $cp = "$cp;$extra" }
}

$javaArgs = @("-cp", $cp, "dev.buildpali.ai.logic.mcp.McpStdioBridge", "--url", $Url)
# a key given directly goes through the environment: a command line can be read by every program on the computer
if ($KeyFile) { $javaArgs += @("--key-file", $KeyFile) }
elseif ($Key) { $env:BUILDPALI_MCP_KEY = $Key }

& java @javaArgs
