# Gera as bocas novas das Expressões (boca-2 a boca-9), em tela 296 por 296 como as bocas originais.
# Traço de tinta #1F1714 e recortes angulares, no mesmo lugar das bocas 0 e 1 (x 141 a 166, y 228 a 239).
# Uso: powershell -File previews/avatar-editor/scripts/gerar-bocas.ps1
# Saída: previews/avatar-editor/reconstruidas/boca-N.png e android/app/src/main/assets/avatar/boca-N.png
Add-Type -AssemblyName System.Drawing
$root = (Resolve-Path "$PSScriptRoot\..\..\..").Path
$ink = [Drawing.Color]::FromArgb(255, 0x1F, 0x17, 0x14)
$mouthInside = [Drawing.Color]::FromArgb(255, 0x7A, 0x24, 0x30)
$mouthFacet = [Drawing.Color]::FromArgb(255, 0x5A, 0x16, 0x22)
$tongue = [Drawing.Color]::FromArgb(255, 0xF0, 0x6F, 0x86)
$tongueFacet = [Drawing.Color]::FromArgb(255, 0xC9, 0x4B, 0x66)
$teeth = [Drawing.Color]::FromArgb(255, 0xFF, 0xF9, 0xEF)
$teethShade = [Drawing.Color]::FromArgb(255, 0xE6, 0xDD, 0xC9)

function P([double[]]$xy) { $pts = @(); for ($i = 0; $i -lt $xy.Length; $i += 2) { $pts += New-Object Drawing.PointF ([single]$xy[$i]), ([single]$xy[$i + 1]) }; , $pts }
function Fill($g, $color, [double[]]$xy) { $b = New-Object Drawing.SolidBrush $color; $g.FillPolygon($b, (P $xy)); $b.Dispose() }
function Stroke($g, [double]$width, [double[]]$xy) {
    $pen = New-Object Drawing.Pen $ink, ([single]$width)
    $pen.LineJoin = [Drawing.Drawing2D.LineJoin]::Miter; $pen.StartCap = [Drawing.Drawing2D.LineCap]::Triangle; $pen.EndCap = [Drawing.Drawing2D.LineCap]::Triangle
    $g.DrawLines($pen, (P $xy)); $pen.Dispose()
}
function Outline($g, [double]$width, [double[]]$xy) { $pen = New-Object Drawing.Pen $ink, ([single]$width); $pen.LineJoin = [Drawing.Drawing2D.LineJoin]::Miter; $g.DrawPolygon($pen, (P $xy)); $pen.Dispose() }

$mouths = [ordered]@{
    # Sorriso aberto: boca em D, fundo vinho com faceta e língua.
    2 = { param($g)
        $shape = 141, 229, 166, 229, 162, 238, 153.5, 242, 145, 238
        Fill $g $mouthInside $shape
        Fill $g $mouthFacet (141, 229, 166, 229, 153.5, 233)
        Fill $g $tongue (147, 239, 153.5, 236, 160, 239, 153.5, 242)
        Outline $g 2.6 $shape }
    # Risada: mais larga e funda, com a fileira de dentes em cima.
    3 = { param($g)
        $shape = 137, 227, 170, 227, 165, 240, 153.5, 246, 142, 240
        Fill $g $mouthInside $shape
        Fill $g $tongue (145, 241, 153.5, 237, 162, 241, 153.5, 246)
        Fill $g $teeth (139, 228, 168, 228, 166, 232, 141, 232)
        Fill $g $teethShade (141, 232, 166, 232, 165, 233, 142, 233)
        Outline $g 2.6 $shape }
    # Surpresa: um "o" recortado em seis lados.
    4 = { param($g)
        $shape = 150, 228, 157, 228, 160, 234, 157, 241, 150, 241, 147, 234
        Fill $g $mouthInside $shape
        Fill $g $mouthFacet (150, 228, 157, 228, 153.5, 233)
        Outline $g 2.6 $shape }
    # Neutra: risco reto.
    5 = { param($g) Stroke $g 3.4 (143, 234, 164, 233.5) }
    # De lado: risco que sobe só no canto direito.
    6 = { param($g) Stroke $g 3.4 (142, 236, 157, 236.5, 166, 229.5) }
    # Ondulada: risco em zigue-zague, de quem está sem graça.
    7 = { param($g) Stroke $g 3 (141, 235, 146, 231.5, 151, 236, 156, 231.5, 161, 236, 166, 232.5) }
    # Língua: sorriso fechado com a língua para fora no canto.
    8 = { param($g)
        Fill $g $tongue (152, 234, 162, 233, 161, 241, 156, 243.5, 153, 240)
        Fill $g $tongueFacet (157, 234, 162, 233, 161, 241, 157.5, 239)
        Stroke $g 3.2 (141, 230, 153.5, 236.5, 166, 230) }
    # Dentes: sorriso fechado mostrando os dentes.
    9 = { param($g)
        $shape = 140, 229, 167, 229, 163, 238, 144, 238
        Fill $g $teeth $shape
        Fill $g $teethShade (140, 229, 167, 229, 166, 231, 141, 231)
        $pen = New-Object Drawing.Pen $ink, 1.6; $g.DrawLine($pen, 141.5, 233.5, 165.5, 233.5); $g.DrawLine($pen, 153.5, 229, 153.5, 238); $pen.Dispose()
        Outline $g 2.6 $shape }
}

foreach ($entry in $mouths.GetEnumerator()) {
    $bitmap = New-Object Drawing.Bitmap 296, 296, ([Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [Drawing.Graphics]::FromImage($bitmap)
    $g.SmoothingMode = [Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.Clear([Drawing.Color]::Transparent)
    & $entry.Value $g
    $g.Dispose()
    foreach ($dir in "$root\previews\avatar-editor\reconstruidas", "$root\android\app\src\main\assets\avatar") {
        $bitmap.Save("$dir\boca-$($entry.Key).png", [Drawing.Imaging.ImageFormat]::Png)
    }
    $bitmap.Dispose()
}
"bocas geradas: $($mouths.Keys -join ', ')"
