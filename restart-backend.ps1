$ErrorActionPreference = "Stop"

$port = 8081
$listenerLine = netstat -ano | Select-String -Pattern ":$port\s+.*LISTENING" | Select-Object -First 1

if ($listenerLine) {
    $processId = ($listenerLine.Line.Trim() -split "\s+")[-1]
    Write-Host "Stopping backend on port $port. Process ID: $processId"
    Stop-Process -Id $processId -Force
    Start-Sleep -Seconds 2
}

Write-Host "Starting backend on http://127.0.0.1:$port"
& "$PSScriptRoot\start-backend.ps1"
