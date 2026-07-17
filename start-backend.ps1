$ErrorActionPreference = "Stop"

$port = 8081
$listenerLine = netstat -ano | Select-String -Pattern ":$port\s+.*LISTENING" | Select-Object -First 1

if ($listenerLine) {
    $processId = ($listenerLine.Line.Trim() -split "\s+")[-1]
    Write-Host "Backend already appears to be running on http://127.0.0.1:$port"
    Write-Host "Process ID: $processId"
    exit 0
}

$env:MAVEN_OPTS = "-Duser.home=$PSScriptRoot"
$localMaven = "$PSScriptRoot\tools\apache-maven-3.9.15\bin\mvn.cmd"
if (Test-Path $localMaven) {
    & $localMaven "-Dmaven.repo.local=$PSScriptRoot\.m2repo" jetty:run
} elseif (Get-Command mvn -ErrorAction SilentlyContinue) {
    mvn "-Dmaven.repo.local=$PSScriptRoot\.m2repo" jetty:run
} else {
    Write-Error "Maven is not installed. Install Maven 3.9+ and make sure 'mvn' is available in PATH."
}
