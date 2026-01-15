param()
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Definition
$src = Join-Path $root '..\core\mod-fabric-1_21_1\src\main\java'
$langFile = Join-Path $root '..\core\mod-fabric-1_21_1\src\main\resources\assets\buildpali-core\lang\en_us.json'
$out = Join-Path $root '..\i18n_missing.json'

if (-not (Test-Path $src)) { Write-Output "SRC_NOT_FOUND: $src"; exit 1 }
if (-not (Test-Path $langFile)) { Write-Output "LANG_NOT_FOUND: $langFile"; exit 1 }

# Read all java sources
$files = Get-ChildItem -Path $src -Recurse -Include *.java
$all = ''
foreach ($f in $files) { $all += Get-Content $f.FullName -Raw + "`n" }

# extract msg("key") usages
$pattern = 'msg\(\s*\"([^\"]+)\"'
$matches = [regex]::Matches($all, $pattern)
$used = $matches | ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique

# extract keys defined in en_us.json
$langText = Get-Content $langFile -Raw
$defined = [regex]::Matches($langText, '"([^"\\]+)"\s*:') | ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique

$missing = $used | Where-Object { $defined -notcontains $_ }

$result = @{ used = $used; defined = $defined; missing = $missing }
$result | ConvertTo-Json -Depth 5 | Out-File $out -Encoding utf8
Write-Output "WROTE $out: used=$($used.Count) defined=$($defined.Count) missing=$($missing.Count)"

