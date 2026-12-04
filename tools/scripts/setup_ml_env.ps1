# Creates the repo .venv and installs the offline ML workspace and its requirements.

param()

$ErrorActionPreference = "Stop"

$repoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$venvRoot = Join-Path $repoRoot ".venv"
$pythonExe = Join-Path $venvRoot "Scripts\python.exe"

if (-not (Test-Path $pythonExe)) {
    python -m venv $venvRoot
}

& $pythonExe -m pip install --upgrade pip
& $pythonExe -m pip install -r (Join-Path $repoRoot "ml\requirements.txt")
& $pythonExe -m pip install -e (Join-Path $repoRoot "ml")

Write-Host "ML environment ready at $venvRoot"
Write-Host "Next: .\.venv\Scripts\activate and run python -m buildpali_ml.preprocess"
