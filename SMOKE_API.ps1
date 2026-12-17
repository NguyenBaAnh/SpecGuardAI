param([string]$BaseUrl='http://localhost:8080/api/v1')
$ErrorActionPreference='Stop'
$email=Read-Host 'Enter an email in PROJECT_CREATOR_EMAILS'
$secure=Read-Host 'Enter a new or existing password (at least 12 characters)' -AsSecureString
$ptr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try {$password=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)} finally {[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)}
if($password.Length -lt 12){throw 'Password must have at least 12 characters'}
function Api([string]$method,[string]$path,$body=$null,[hashtable]$headers=@{}) {
    $p=@{Uri="$BaseUrl$path";Method=$method;Headers=$headers;UseBasicParsing=$true;ErrorAction='Stop'}
    if($null -ne $body){$p.ContentType='application/json';$p.Body=($body|ConvertTo-Json -Depth 20 -Compress)}
    try { $r=Invoke-WebRequest @p } catch { Write-Warning "$method $path failed"; if($_.ErrorDetails.Message){Write-Warning $_.ErrorDetails.Message}; throw }
    $data=$null
    if($r.Content){$data=$r.Content|ConvertFrom-Json}
    return @{Data=$data;ETag=$r.Headers['ETag'];Status=$r.StatusCode}
}
try { Api 'POST' '/auth/register' @{email=$email;password=$password;fullName='Smoke Test Lead'} | Out-Null } catch {
    if ($null -eq $_.Exception.Response -or [int]$_.Exception.Response.StatusCode -ne 409) { throw }
}
$login=Api 'POST' '/auth/login' @{email=$email;password=$password}
$password=$null
$auth=@{Authorization="Bearer $($login.Data.accessToken)"}
$project=(Api 'POST' '/projects' @{name="Smoke $(Get-Date -Format yyyyMMdd-HHmmss)";description='Phase 11 smoke test - explicitly created data'} $auth).Data.id
$spec=(Api 'POST' "/projects/$project/specifications" @{code='SPEC-WALLET';title='Withdrawal';content='Full balance may be withdrawn.'} $auth).Data.latestVersionId
$v=Api 'GET' "/spec-versions/$spec" $null $auth
$h=@{Authorization=$auth.Authorization;'If-Match'=$v.ETag}
$ac=Api 'POST' "/spec-versions/$spec/criteria" @{code='AC-01';criterionText='Allow amount equal to balance';position=1} $h
$h['If-Match']=$ac.ETag
$submitted=Api 'POST' "/spec-versions/$spec/submit" $null $h
$h['If-Match']=$submitted.ETag
$approved=Api 'POST' "/spec-versions/$spec/approve" $null $h
if($approved.Data.status -ne 'APPROVED'){throw 'Unexpected spec state'}
Write-Host "PASS: register/login, project, criterion, submit and approval. Project ID: $project; version ID: $spec"
Write-Host 'Use Postman and the README for GitHub sync and RULE_BASED analysis.'
