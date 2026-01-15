# generate_icons.ps1
# Generates multiple icon sizes from source icon.png located in core module resources.
# Usage: .\scripts\generate_icons.ps1

$src = "core\mod-fabric-1_21_1\src\main\resources\assets\buildpali-core\textures\icon.png"
$dstDir = "core\mod-fabric-1_21_1\src\main\resources\assets\buildpali-core\textures"

if (-not (Test-Path $src)) { Write-Error "Source icon not found: $src"; exit 1 }
if (-not (Test-Path $dstDir)) { New-Item -ItemType Directory -Force -Path $dstDir | Out-Null }

Add-Type -AssemblyName System.Drawing
$img = [System.Drawing.Image]::FromFile($src)
$sizes = @(16,32,64,128)
foreach ($s in $sizes) {
    $bmp = New-Object System.Drawing.Bitmap $s, $s
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
    $g.Clear([System.Drawing.Color]::FromArgb(0,0,0,0))
    $g.DrawImage($img, 0, 0, $s, $s)
    $g.Dispose()
    $out = Join-Path $dstDir "icon_$s.png"
    $bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Output "Wrote $out"
}
$img.Dispose()
Write-Output "Done."
