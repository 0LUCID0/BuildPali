# Commit and push docs/code sync changes for BuildPali
# Usage (PowerShell):
#   cd <repo-root>
#   .\tools\scripts\commit_docs_changes.ps1

param(
    [string]$CommitMessage = "docs: sync docs with code + markdown lint fixes; fix i18n duplicate key; sync examples with implementations",
    [string]$Remote = "origin"
)

function Abort($msg) {
    Write-Host "ERROR: $msg" -ForegroundColor Red
    exit 1
}

# Ensure git is available
$git = (Get-Command git -ErrorAction SilentlyContinue)
if (-not $git) {
    Abort 'git is not installed or not found in PATH. Please install Git (https://git-scm.com/) and retry.'
}

# Ensure we're in a git repo
if (-not (Test-Path .git)) {
    Abort 'This script must be run from the repository root (where .git exists).'
}

# Show status
Write-Host "Git status (short):" -ForegroundColor Cyan
git status --porcelain -b

# Stage all changes
Write-Host "Staging all changes..." -ForegroundColor Cyan
git add -A

# If there's nothing to commit, exit
$diffIndex = git diff --cached --name-only
if (-not $diffIndex) {
    Write-Host "No changes staged for commit. Nothing to do." -ForegroundColor Yellow
    exit 0
}

# Commit
Write-Host "Committing with message:`n$CommitMessage`n" -ForegroundColor Cyan
git commit -m "$CommitMessage"
if ($LASTEXITCODE -ne 0) {
    Abort 'git commit failed. See above for details.'
}

# Show committed files
Write-Host "Committed files:" -ForegroundColor Green
git show --name-only --pretty=format:"" HEAD

# Determine current branch
$branch = git rev-parse --abbrev-ref HEAD
Write-Host "Current branch: $branch" -ForegroundColor Cyan

# Push
Write-Host "Pushing to $Remote/$branch..." -ForegroundColor Cyan
git push --set-upstream $Remote $branch
if ($LASTEXITCODE -ne 0) {
    Write-Host "Push failed. You may need to configure the remote or provide credentials." -ForegroundColor Yellow
    Write-Host "Run the following commands to debug:" -ForegroundColor Cyan
    Write-Host "  git remote -v"
    Write-Host "  git branch -vv"
    Write-Host "  git status -sb"
    exit 1
}

Write-Host "Push succeeded." -ForegroundColor Green

