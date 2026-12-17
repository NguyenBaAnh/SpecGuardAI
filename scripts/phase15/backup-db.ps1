# Non-destructive PostgreSQL custom-format backup. Saves a private local file.
$ErrorActionPreference='Stop'
Set-Location (Join-Path $PSScriptRoot '..\..')
$null=New-Item -ItemType Directory -Force backups
$stamp=Get-Date -Format yyyyMMdd-HHmmss
$target="backups/specguard-$stamp.dump"
docker compose exec -T db sh -ec 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc -f /tmp/specguard-phase15.dump'
if($LASTEXITCODE -ne 0){throw 'pg_dump failed'}
try {
    docker compose cp 'db:/tmp/specguard-phase15.dump' $target
    if($LASTEXITCODE -ne 0 -or !(Test-Path $target) -or (Get-Item $target).Length -eq 0){throw 'Backup copy failed'}
    Write-Host "Backup saved locally: $target"
} finally {
    docker compose exec -T db rm -f /tmp/specguard-phase15.dump
}
