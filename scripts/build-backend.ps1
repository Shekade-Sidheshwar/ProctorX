$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$localMaven = "$root\tools\apache-maven-3.9.15\bin\mvn.cmd"

if (Test-Path $localMaven) {
    & $localMaven "-Dmaven.repo.local=$root\.m2repo" -q -DskipTests package
} elseif (Get-Command mvn -ErrorAction SilentlyContinue) {
    mvn "-Dmaven.repo.local=$root\.m2repo" -q -DskipTests package
} else {
    Write-Error "Maven is not installed. Install Maven 3.9+ and make sure 'mvn' is available in PATH."
}
