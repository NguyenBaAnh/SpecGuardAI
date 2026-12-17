$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (Test-Path .env) { throw '.env already exists. Will not overwrite keys or passwords.' }
function New-Secret {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return [Convert]::ToBase64String($bytes)
}
$admin = Read-Host 'Admin email (e.g. admin@example.test)'
$creator = Read-Host 'Email of user allowed to create projects (e.g. lead@example.test)'
if ($admin -notmatch '^[A-Za-z0-9._+%-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$' -or $creator -notmatch '^[A-Za-z0-9._+%-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$') { throw 'Invalid email' }
$adminPassword = (New-Secret).Replace('+','a').Replace('/','b').Replace('=','c')
$contents = @"
DATABASE_USER=specguard
DATABASE_PASSWORD=$(New-Secret)
RABBIT_USER=specguard
RABBIT_PASSWORD=$(New-Secret)
JWT_SECRET=$(New-Secret)
SECRET_ENCRYPTION_KEY=$(New-Secret)
SECURE_COOKIES=false
CORS_ORIGINS=http://localhost:5173
PROJECT_CREATOR_EMAILS=$creator
BOOTSTRAP_ADMIN_EMAIL=$admin
BOOTSTRAP_ADMIN_PASSWORD=$adminPassword
GITHUB_PAGE_CAP=2
GITHUB_PR_CAP=10
PASSWORD_RESET_URL=http://localhost:5173/reset-password
MAIL_FROM=
WORKER_ENABLED=true
"@
[IO.File]::WriteAllText((Join-Path $PWD '.env'), $contents, (New-Object System.Text.UTF8Encoding($false)))
Write-Host '.env created. View BOOTSTRAP_ADMIN_PASSWORD in .env locally. Do not commit this file.'
