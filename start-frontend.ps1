$ErrorActionPreference = "Stop"

$port = 5174
$listenerLine = netstat -ano | Select-String -Pattern ":$port\s+.*LISTENING" | Select-Object -First 1
$localIps = (ipconfig | Select-String -Pattern "IPv4 Address|IPv4" | ForEach-Object {
    ($_ -split ":\s*", 2)[1]
} | Where-Object {
    $_ -and $_ -notlike "127.*" -and $_ -notlike "169.254.*"
} | Select-Object -Unique)

if ($listenerLine) {
    $processId = ($listenerLine.Line.Trim() -split "\s+")[-1]
    Write-Host "Frontend already appears to be running."
    Write-Host "Computer: http://127.0.0.1:$port"
    foreach ($ip in $localIps) {
        Write-Host "Phone/Wi-Fi: http://$ip`:$port"
    }
    Write-Host "Process ID: $processId"
    exit 0
}

Push-Location "$PSScriptRoot\client"
try {
    if (-not (Test-Path ".\node_modules\.bin\vite.cmd")) {
        Write-Host "Installing frontend dependencies..."
        npm install
    }

    Write-Host "Starting frontend..."
    Write-Host "Computer: http://127.0.0.1:$port"
    foreach ($ip in $localIps) {
        Write-Host "Phone/Wi-Fi: http://$ip`:$port"
    }
    npm run dev -- --host 0.0.0.0 --port $port
} finally {
    Pop-Location
}
