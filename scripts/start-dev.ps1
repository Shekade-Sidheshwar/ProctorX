$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot

Start-Process powershell -ArgumentList @(
    "-NoProfile",
    "-ExecutionPolicy", "Bypass",
    "-File", "`"$root\start-backend.ps1`""
)

Start-Process powershell -ArgumentList @(
    "-NoProfile",
    "-ExecutionPolicy", "Bypass",
    "-File", "`"$root\start-frontend.ps1`""
)

Write-Host "Started backend and frontend in separate PowerShell windows."
Write-Host "Backend:  http://127.0.0.1:8081"
Write-Host "Frontend: http://127.0.0.1:5174"
