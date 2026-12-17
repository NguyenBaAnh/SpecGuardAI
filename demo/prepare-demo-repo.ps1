param([string]$Destination = (Join-Path $PSScriptRoot 'demo-work'))
$ErrorActionPreference='Stop'
if (Test-Path $Destination) { throw "Destination exists. Choose a new empty path." }
if (!(Get-Command git -ErrorAction SilentlyContinue)) { throw "Install Git first." }
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'repo-base') -Destination $Destination -Recurse
Push-Location $Destination
function Git-Required { & git @args; if ($LASTEXITCODE -ne 0) { throw "Git failed" } }
try {
    Git-Required init -b main
    Git-Required add .
    Git-Required -c 'user.name=SpecGuard Demo' -c 'user.email=demo@example.test' commit -m 'Baseline withdrawal contract'
    Git-Required checkout -b review/withdrawal-boundary
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'patch-head/Withdrawal.java') -Destination 'src/main/java/demo/Withdrawal.java' -Force
    Git-Required add src/main/java/demo/Withdrawal.java
    Git-Required -c 'user.name=SpecGuard Demo' -c 'user.email=demo@example.test' commit -m 'Change withdrawal condition'
    Git-Required diff main...HEAD
} finally { Pop-Location }
Write-Host "Local demo repository created; no network operation performed."
