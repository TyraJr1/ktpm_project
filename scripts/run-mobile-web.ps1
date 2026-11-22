param(
    [switch]$Public,
    [int]$Port = 4173
)

$ErrorActionPreference = 'Stop'

$frontendPath = Join-Path $PSScriptRoot '..\frontend'
Push-Location $frontendPath

try {
    Write-Host '============================================================'
    Write-Host '  Dang build ban Web cho Mobile (frontend/dist)...'
    Write-Host '============================================================'
    & npm run build
    if ($LASTEXITCODE -ne 0) {
        throw "Build frontend that bai (exit code $LASTEXITCODE)."
    }

    $lanIp = (
        Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
        Where-Object {
            $_.IPAddress -notlike '127.*' -and
            $_.IPAddress -notlike '169.254.*' -and
            $_.PrefixOrigin -ne 'WellKnown'
        } |
        Select-Object -First 1 -ExpandProperty IPAddress
    )
    if (-not $lanIp) {
        $lanIp = '127.0.0.1'
    }

    $lanUrl = "http://${lanIp}:${Port}"
    Write-Host ''
    Write-Host '============================================================'
    Write-Host '  BAN WEB MOBILE DA SAN SANG!'
    Write-Host '------------------------------------------------------------'
    Write-Host "  1. Dien thoai cung Wi-Fi (LAN) bam vao link:"
    Write-Host "     ->  $lanUrl"
    Write-Host ''
    Write-Host "  2. Tren may tinh nay:"
    Write-Host "     ->  http://localhost:${Port}"
    Write-Host '------------------------------------------------------------'
    Write-Host '  (Moi request /api/* tu dien thoai duoc tu dong proxy ve'
    Write-Host '   Backend http://127.0.0.1:8080 qua cung 1 duong link)'
    Write-Host '============================================================'
    Write-Host ''

    if ($Public) {
        Write-Host 'Dang mo Public HTTPS Link (4G/5G/Wi-Fi bat ky) qua localhost.run...'
        Start-Process -NoNewWindow ssh -ArgumentList @('-o', 'StrictHostKeyChecking=no', '-R', "80:127.0.0.1:${Port}", 'nokey@localhost.run')
    }

    & npx vite preview --host 0.0.0.0 --port $Port --strictPort
} finally {
    Pop-Location
}
