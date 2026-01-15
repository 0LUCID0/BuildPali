$ErrorActionPreference='Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Definition
$src = Join-Path $root '..\core\mod-fabric-1_21_1\src\main\java'
$lang = Join-Path $root '..\core\mod-fabric-1_21_1\src\main\resources\assets\buildpali-core\lang\en_us.json'
$out = Join-Path $root 'missing_keys_ps.txt'

if(-not (Test-Path $src)) { Write-Error "SRC not found: $src"; exit 1 }
if(-not (Test-Path $lang)) { Write-Error "lang not found: $lang"; exit 1 }

$used = @()
Get-ChildItem -Path $src -Recurse -Include *.java | ForEach-Object {
    try { $text = Get-Content $_.FullName -Raw -ErrorAction Stop } catch { $text = Get-Content $_.FullName -Encoding Latin1 -Raw }
    $m = [regex]::Matches($text, 'msg\(\s*"([^"]+)"')
    foreach ($mm in $m) { $used += $mm.Groups[1].Value }
}
$used = $used | Sort-Object -Unique
$langText = Get-Content $lang -Raw
$defined = [regex]::Matches($langText, '"([^"\\]+)"\s*:') | ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique
$missing = $used | Where-Object { $defined -notcontains $_ }
if($missing.Count -eq 0) { Set-Content -Path $out -Value '' -Encoding utf8 } else { $missing | Set-Content -Path $out -Encoding utf8 }
Write-Output "WROTE $out (used=$($used.Count) defined=$($defined.Count) missing=$($missing.Count))"
if($missing.Count -gt 0) { Write-Output '---MISSING---'; $missing | ForEach-Object { Write-Output $_ } }

