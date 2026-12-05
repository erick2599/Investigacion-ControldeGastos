# Genera los recursos gráficos de la ficha de Play Store.
# Uso: powershell -ExecutionPolicy Bypass -File store-assets/generate-assets.ps1
Add-Type -AssemblyName System.Drawing

$ErrorActionPreference = "Stop"
$outDir = Split-Path -Parent $MyInvocation.MyCommand.Path
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

function New-RoundedRectPath {
    param(
        [float]$X, [float]$Y, [float]$Width, [float]$Height, [float]$Radius
    )
    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $Radius * 2
    $path.AddArc($X, $Y, $d, $d, 180, 90)
    $path.AddArc($X + $Width - $d, $Y, $d, $d, 270, 90)
    $path.AddArc($X + $Width - $d, $Y + $Height - $d, $d, $d, 0, 90)
    $path.AddArc($X, $Y + $Height - $d, $d, $d, 90, 90)
    $path.CloseFigure()
    return $path
}

function Set-HighQuality {
    param([System.Drawing.Graphics]$Graphics)
    $Graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $Graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $Graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $Graphics.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit
}

function Save-ScaledPng {
    param(
        [System.Drawing.Bitmap]$Source,
        [int]$Width,
        [int]$Height,
        [string]$Path
    )
    $target = New-Object System.Drawing.Bitmap($Width, $Height, [System.Drawing.Imaging.PixelFormat]::Format24bppRgb)
    $g = [System.Drawing.Graphics]::FromImage($target)
    Set-HighQuality $g
    $g.Clear([System.Drawing.Color]::White)
    $g.DrawImage($Source, 0, 0, $Width, $Height)
    $g.Dispose()
    $target.Save($Path, [System.Drawing.Imaging.ImageFormat]::Png)
    $target.Dispose()
}

# ---------------------------------------------------------------- Icono 512
$iconCanvas = New-Object System.Drawing.Bitmap(1024, 1024)
$g = [System.Drawing.Graphics]::FromImage($iconCanvas)
Set-HighQuality $g

$bgRect = New-Object System.Drawing.Rectangle(0, 0, 1024, 1024)
$bgBrush = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
    $bgRect,
    [System.Drawing.Color]::FromArgb(67, 160, 71),
    [System.Drawing.Color]::FromArgb(27, 94, 32),
    135
)
$g.FillRectangle($bgBrush, $bgRect)
$bgBrush.Dispose()

# Halo decorativo
$halo = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(28, 255, 255, 255))
$g.FillEllipse($halo, 600, -120, 620, 620)
$g.FillEllipse($halo, -180, 720, 520, 520)
$halo.Dispose()

# Sombra de la cartera
$shadowPath = New-RoundedRectPath 238 342 564 344 64
$shadowBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(55, 0, 0, 0))
$g.FillPath($shadowBrush, $shadowPath)
$shadowBrush.Dispose()
$shadowPath.Dispose()

# Cartera blanca
$walletPath = New-RoundedRectPath 230 330 564 344 64
$whiteBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)
$g.FillPath($whiteBrush, $walletPath)
$walletPath.Dispose()

# Banda verde clara
$bandPath = New-RoundedRectPath 294 408 300 40 20
$bandBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(165, 214, 167))
$g.FillPath($bandBrush, $bandPath)
$bandPath.Dispose()
$bandBrush.Dispose()

# Cierre de la cartera
$claspPath = New-RoundedRectPath 646 456 168 116 32
$claspBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(27, 94, 32))
$g.FillPath($claspBrush, $claspPath)
$claspPath.Dispose()
$claspBrush.Dispose()

# Ranura del cierre
$slotPath = New-RoundedRectPath 700 500 58 28 14
$slotBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)
$g.FillPath($slotBrush, $slotPath)
$slotPath.Dispose()
$slotBrush.Dispose()

$g.Dispose()
Save-ScaledPng $iconCanvas 512 512 (Join-Path $outDir "icono-play-512.png")
$iconCanvas.Dispose()
$whiteBrush.Dispose()

# --------------------------------------------------------- Gráfico 1024x500
$fg = New-Object System.Drawing.Bitmap(1024, 500, [System.Drawing.Imaging.PixelFormat]::Format24bppRgb)
$g = [System.Drawing.Graphics]::FromImage($fg)
Set-HighQuality $g
$g.Clear([System.Drawing.Color]::White)

$fgRect = New-Object System.Drawing.Rectangle(0, 0, 1024, 500)
$fgBrush = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
    $fgRect,
    [System.Drawing.Color]::FromArgb(27, 94, 32),
    [System.Drawing.Color]::FromArgb(46, 125, 50),
    20
)
$g.FillRectangle($fgBrush, $fgRect)
$fgBrush.Dispose()

# Círculos decorativos
$deco1 = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(22, 255, 255, 255))
$g.FillEllipse($deco1, 720, -170, 500, 500)
$deco1.Dispose()
$deco2 = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(16, 255, 255, 255))
$g.FillEllipse($deco2, -190, 310, 480, 480)
$deco2.Dispose()

# Textos
$white = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)
$soft = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(232, 245, 233))
$muted = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(200, 230, 201))

$titleFont = New-Object System.Drawing.Font("Segoe UI", 54, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$subtitleFont = New-Object System.Drawing.Font("Segoe UI", 23, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
$smallFont = New-Object System.Drawing.Font("Segoe UI", 16, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)

$g.DrawString("ControlDeGastos", $titleFont, $white, 62, 142)
$g.DrawString("Tus gastos, claros y bajo control", $subtitleFont, $soft, 66, 214)
$g.DrawString("Presupuesto mensual  ·  Informes  ·  Sin anuncios", $smallFont, $muted, 66, 260)

$titleFont.Dispose()
$subtitleFont.Dispose()
$smallFont.Dispose()

# Tarjeta de resumen
$cardShadow = New-RoundedRectPath 654 116 322 278 30
$cardShadowBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(60, 0, 0, 0))
$g.FillPath($cardShadowBrush, $cardShadow)
$cardShadowBrush.Dispose()
$cardShadow.Dispose()

$card = New-RoundedRectPath 646 106 322 278 30
$cardBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(250, 250, 250))
$g.FillPath($cardBrush, $card)
$card.Dispose()
$cardBrush.Dispose()

$pill = New-RoundedRectPath 674 132 266 38 19
$pillBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(232, 245, 233))
$g.FillPath($pillBrush, $pill)
$pill.Dispose()
$pillBrush.Dispose()

$labelFont = New-Object System.Drawing.Font("Segoe UI", 15, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$labelBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(27, 94, 32))
$g.DrawString("DISPONIBLE ESTE MES", $labelFont, $labelBrush, 686, 141)
$labelFont.Dispose()
$labelBrush.Dispose()

$amountFont = New-Object System.Drawing.Font("Segoe UI", 36, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$amountBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(51, 51, 51))
$g.DrawString("$ 1,250.00", $amountFont, $amountBrush, 674, 184)
$amountFont.Dispose()
$amountBrush.Dispose()

# Barras del gráfico
$barColors = @(
    [System.Drawing.Color]::FromArgb(46, 125, 50),
    [System.Drawing.Color]::FromArgb(25, 118, 210),
    [System.Drawing.Color]::FromArgb(239, 108, 0),
    [System.Drawing.Color]::FromArgb(123, 31, 162)
)
$barHeights = @(46, 72, 58, 94)
$x = 686
for ($i = 0; $i -lt 4; $i++) {
    $barPath = New-RoundedRectPath $x (330 - $barHeights[$i]) 42 $barHeights[$i] 10
    $barBrush = New-Object System.Drawing.SolidBrush($barColors[$i])
    $g.FillPath($barBrush, $barPath)
    $barBrush.Dispose()
    $barPath.Dispose()
    $x += 66
}

$g.Dispose()
$fg.Save((Join-Path $outDir "grafico-destacado-1024x500.png"), [System.Drawing.Imaging.ImageFormat]::Png)
$fg.Dispose()
$white.Dispose()
$soft.Dispose()
$muted.Dispose()

Write-Host "Generados:"
Get-ChildItem $outDir -Filter *.png | Select-Object Name, Length
