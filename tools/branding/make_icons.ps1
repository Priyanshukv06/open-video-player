# Renders the bitmap versions of the Open Video Player logo (the vector source is
# app/src/main/res/drawable/ic_launcher_foreground.xml + ic_launcher_background.xml):
#   - legacy launcher icons for Android 7.x (mipmap-*/ic_launcher.png, ic_launcher_round.png)
#   - the Android TV banner (drawable-xhdpi/tv_banner.png)
#   - a 512 px icon for store listings and the README (docs/project/logo-512.png)
# Usage (Windows PowerShell): powershell -ExecutionPolicy Bypass -File tools\branding\make_icons.ps1
Add-Type -AssemblyName System.Drawing
$repo = Resolve-Path (Join-Path $PSScriptRoot '..\..')
$res = Join-Path $repo 'app\src\main\res'
$start = [System.Drawing.Color]::FromArgb(255, 0x5B, 0x4B, 0xDB)
$end = [System.Drawing.Color]::FromArgb(255, 0xFF, 0x6A, 0x88)

function New-Canvas([int]$width, [int]$height) {
    $bmp = [System.Drawing.Bitmap]::new($width, $height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = 'AntiAlias'
    $g.PixelOffsetMode = 'HighQuality'
    $g.TextRenderingHint = 'AntiAliasGridFit'
    $g.Clear([System.Drawing.Color]::Transparent)
    return @($bmp, $g)
}

function New-Gradient([float]$x, [float]$y, [float]$w, [float]$h) {
    return [System.Drawing.Drawing2D.LinearGradientBrush]::new(
        [System.Drawing.PointF]::new($x, $y), [System.Drawing.PointF]::new($x + $w, $y + $h), $start, $end)
}

# Draws the ring and play button. The design uses a 108-unit grid centred on (54, 54);
# $unit is the size of one grid unit in pixels and ($cx, $cy) the centre.
function Draw-Mark($g, [float]$cx, [float]$cy, [float]$unit) {
    $white = [System.Drawing.Color]::White
    $pen = [System.Drawing.Pen]::new($white, 6 * $unit)
    $r = 26 * $unit
    $g.DrawEllipse($pen, $cx - $r, $cy - $r, 2 * $r, 2 * $r)
    $pen.Dispose()
    $points = [System.Drawing.PointF[]]@(
        [System.Drawing.PointF]::new($cx + (47 - 54) * $unit, $cy + (41 - 54) * $unit),
        [System.Drawing.PointF]::new($cx + (47 - 54) * $unit, $cy + (67 - 54) * $unit),
        [System.Drawing.PointF]::new($cx + (68 - 54) * $unit, $cy + (54 - 54) * $unit))
    $brush = [System.Drawing.SolidBrush]::new($white)
    $g.FillPolygon($brush, $points)
    $edge = [System.Drawing.Pen]::new($white, 3 * $unit)
    $edge.LineJoin = 'Round'
    $g.DrawPolygon($edge, $points)
    $brush.Dispose(); $edge.Dispose()
}

function New-RoundedRect([float]$x, [float]$y, [float]$w, [float]$h, [float]$radius) {
    $path = [System.Drawing.Drawing2D.GraphicsPath]::new()
    $d = 2 * $radius
    $path.AddArc($x, $y, $d, $d, 180, 90)
    $path.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
    $path.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
    $path.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
    $path.CloseFigure()
    return $path
}

function Save-Icon([int]$size, [bool]$round, [string]$file) {
    $bmp, $g = New-Canvas $size $size
    $inset = $size * 0.06
    $box = $size - 2 * $inset
    $brush = New-Gradient $inset $inset $box $box
    if ($round) {
        $g.FillEllipse($brush, $inset, $inset, $box, $box)
    } else {
        $shape = New-RoundedRect $inset $inset $box $box ($box * 0.22)
        $g.FillPath($brush, $shape)
        $shape.Dispose()
    }
    # The adaptive icon's 66-unit safe zone fills about 88 % of the legacy shape.
    Draw-Mark $g ($size / 2) ($size / 2) ($box * 0.88 / 66)
    $bmp.Save($file, [System.Drawing.Imaging.ImageFormat]::Png)
    $brush.Dispose(); $g.Dispose(); $bmp.Dispose()
}

$densities = [ordered]@{ 'mdpi' = 48; 'hdpi' = 72; 'xhdpi' = 96; 'xxhdpi' = 144; 'xxxhdpi' = 192 }
foreach ($density in $densities.Keys) {
    $dir = Join-Path $res "mipmap-$density"
    Remove-Item (Join-Path $dir 'ic_launcher.webp'), (Join-Path $dir 'ic_launcher_round.webp') -ErrorAction SilentlyContinue
    Save-Icon $densities[$density] $false (Join-Path $dir 'ic_launcher.png')
    Save-Icon $densities[$density] $true (Join-Path $dir 'ic_launcher_round.png')
}

# TV banner: 320 x 180 px at xhdpi (160 x 90 dp).
$bmp, $g = New-Canvas 320 180
$brush = New-Gradient 0 0 320 180
$g.FillRectangle($brush, 0, 0, 320, 180)
Draw-Mark $g 62 90 0.9
$font = [System.Drawing.Font]::new('Segoe UI Semibold', 22, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
$format = [System.Drawing.StringFormat]::new()
$format.LineAlignment = 'Center'
$g.DrawString("Open`nVideo Player", $font, [System.Drawing.Brushes]::White, [System.Drawing.RectangleF]::new(112, 0, 200, 180), $format)
$bannerDir = Join-Path $res 'drawable-xhdpi'
New-Item -ItemType Directory -Force $bannerDir | Out-Null
Remove-Item (Join-Path $res 'drawable\tv_banner.xml') -ErrorAction SilentlyContinue
$bmp.Save((Join-Path $bannerDir 'tv_banner.png'), [System.Drawing.Imaging.ImageFormat]::Png)
$font.Dispose(); $brush.Dispose(); $g.Dispose(); $bmp.Dispose()

Save-Icon 512 $false (Join-Path $repo 'docs\project\logo-512.png')

# F-Droid / store listing graphics (fastlane metadata).
$listing = Join-Path $repo 'fastlane\metadata\android\en-US\images'
Save-Icon 512 $false (Join-Path $listing 'icon.png')
# Largest font (up to $start px) whose rendering of $text fits in $maxWidth.
function Fit-Font($g, [string]$text, [string]$family, [float]$start, [float]$maxWidth) {
    for ($size = $start; $size -gt 8; $size -= 2) {
        $font = [System.Drawing.Font]::new($family, $size, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
        if ($g.MeasureString($text, $font).Width -le $maxWidth) { return $font }
        $font.Dispose()
    }
    return [System.Drawing.Font]::new($family, 8, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
}
function Save-Banner([int]$width, [int]$height, [string]$tagline, [string]$file) {
    $bmp, $g = New-Canvas $width $height
    $brush = New-Gradient 0 0 $width $height
    $g.FillRectangle($brush, 0, 0, $width, $height)
    Draw-Mark $g ($height * 0.42) ($height / 2) ($height / 108 * 0.62)
    $left = $height * 0.82
    $room = $width - $left - $width * 0.05
    $titleFont = Fit-Font $g 'Open Video Player' 'Segoe UI Semibold' ($height * 0.13) $room
    $tagFont = Fit-Font $g $tagline 'Segoe UI' ($height * 0.06) $room
    $titleHeight = $g.MeasureString('Open Video Player', $titleFont).Height
    $top = $height / 2 - $titleHeight * 0.75
    $g.DrawString('Open Video Player', $titleFont, [System.Drawing.Brushes]::White, [float]$left, [float]$top)
    $g.DrawString($tagline, $tagFont, [System.Drawing.Brushes]::White, [float]($left + 3), [float]($top + $titleHeight * 0.95))
    $bmp.Save($file, [System.Drawing.Imaging.ImageFormat]::Png)
    $titleFont.Dispose(); $tagFont.Dispose(); $brush.Dispose(); $g.Dispose(); $bmp.Dispose()
}
Save-Banner 1024 500 'No ads. Every format. Great subtitles.' (Join-Path $listing 'featureGraphic.png')
Save-Banner 1280 720 'No ads. Every format. Great subtitles.' (Join-Path $listing 'tvBanner.png')
Write-Output 'ICONS DONE'
