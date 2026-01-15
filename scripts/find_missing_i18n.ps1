$src = "core\mod-fabric-1_21_1\src\main\java"
$lang = "core\mod-fabric-1_21_1\src\main\resources\assets\buildpali-core\lang\en_us.json"
$pattern = 'msg\("([^"\\)]+)"'
$keys = Get-ChildItem -Path $src -Recurse -Include *.java | Select-String -Pattern $pattern -AllMatches | ForEach-Object { $_.Matches } | ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique
$defined = @()
if (Test-Path $lang) {
  $content = Get-Content $lang -Raw
  $matches = [regex]::Matches($content, '"([^"\\]+)"\s*:\s*')
  foreach ($m in $matches) { $defined += $m.Groups[1].Value }
  $defined = $defined | Sort-Object -Unique
} else {
  Write-Output "en_us.json not found at $lang"
  exit 1
}
$missing = $keys | Where-Object { $defined -notcontains $_ }
Write-Output "Used keys count: $($keys.Count)"
Write-Output "Defined keys count: $($defined.Count)"
Write-Output "Missing keys:"
if ($missing.Count -eq 0) { Write-Output "(none)" } else { $missing | ForEach-Object { Write-Output " - $_" } }

