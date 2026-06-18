$ErrorActionPreference = 'Stop'

$ProjectRoot = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$RawDir = Join-Path $ProjectRoot 'res\raw'
New-Item -ItemType Directory -Force -Path $RawDir | Out-Null

function Write-PopSound {
    param(
        [string]$Path,
        [double]$StartFrequency,
        [double]$EndFrequency,
        [double]$Duration,
        [double]$NoiseAmount,
        [int]$Seed
    )

    $sampleRate = 22050
    $sampleCount = [int]($sampleRate * $Duration)
    $dataSize = $sampleCount * 2
    $random = [System.Random]::new($Seed)
    $stream = [System.IO.File]::Open($Path, [System.IO.FileMode]::Create)
    $writer = [System.IO.BinaryWriter]::new($stream)

    try {
        $writer.Write([System.Text.Encoding]::ASCII.GetBytes('RIFF'))
        $writer.Write([int](36 + $dataSize))
        $writer.Write([System.Text.Encoding]::ASCII.GetBytes('WAVE'))
        $writer.Write([System.Text.Encoding]::ASCII.GetBytes('fmt '))
        $writer.Write([int]16)
        $writer.Write([int16]1)
        $writer.Write([int16]1)
        $writer.Write([int]$sampleRate)
        $writer.Write([int]($sampleRate * 2))
        $writer.Write([int16]2)
        $writer.Write([int16]16)
        $writer.Write([System.Text.Encoding]::ASCII.GetBytes('data'))
        $writer.Write([int]$dataSize)

        for ($i = 0; $i -lt $sampleCount; $i++) {
            $progress = $i / [double]$sampleCount
            $time = $i / [double]$sampleRate
            $frequency = $StartFrequency + ($EndFrequency - $StartFrequency) * $progress
            $envelope = [Math]::Pow(1.0 - $progress, 2.2)
            $tone = [Math]::Sin(2.0 * [Math]::PI * $frequency * $time)
            $click = if ($progress -lt 0.08) { [Math]::Sin(2.0 * [Math]::PI * 1800 * $time) * (1.0 - $progress / 0.08) } else { 0.0 }
            $noise = ($random.NextDouble() * 2.0 - 1.0) * $NoiseAmount
            $value = (($tone * 0.62) + ($click * 0.35) + $noise) * $envelope
            $value = [Math]::Max(-1.0, [Math]::Min(1.0, $value))
            $writer.Write([int16]($value * 32767))
        }
    }
    finally {
        $writer.Dispose()
        $stream.Dispose()
    }
}

Write-PopSound -Path (Join-Path $RawDir 'pop_bright.wav') -StartFrequency 1250 -EndFrequency 520 -Duration 0.13 -NoiseAmount 0.11 -Seed 11
Write-PopSound -Path (Join-Path $RawDir 'pop_bubble.wav') -StartFrequency 760 -EndFrequency 1180 -Duration 0.16 -NoiseAmount 0.06 -Seed 22
Write-PopSound -Path (Join-Path $RawDir 'pop_low.wav') -StartFrequency 520 -EndFrequency 210 -Duration 0.18 -NoiseAmount 0.14 -Seed 33
Write-PopSound -Path (Join-Path $RawDir 'pop_sparkle.wav') -StartFrequency 1480 -EndFrequency 760 -Duration 0.11 -NoiseAmount 0.08 -Seed 44

Write-Host "Zvuky vytvořené v $RawDir"

