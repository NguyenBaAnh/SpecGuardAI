param([switch]$Write)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
if ($Write) {
    Write-Host 'Write mode creates one synthetic test account. Existing accounts are not changed.'
    python scripts/phase15/smoke_http.py --write
} else {
    python scripts/phase15/smoke_http.py
}
exit $LASTEXITCODE
