$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
function Run-Required([scriptblock]$Command,[string]$Label){
    Write-Host "Running $Label"
    & $Command
    if($LASTEXITCODE -ne 0){throw "$Label failed (exit $LASTEXITCODE)"}
}
foreach($tool in @('docker','java','mvn','node','npm.cmd','python')){
    if(!(Get-Command $tool -ErrorAction SilentlyContinue)){throw "Missing $tool. Install required tools or use GitHub Actions."}
}
Run-Required {docker info --format '{{.ServerVersion}}'} 'Docker engine'
$previousJavaOptions=$env:JAVA_TOOL_OPTIONS
try {
    $env:JAVA_TOOL_OPTIONS=($previousJavaOptions + ' -Duser.timezone=UTC').Trim()
    Run-Required {mvn -B -ntp -f backend/pom.xml verify} 'Java build and JUnit'
} finally {
    if ($null -eq $previousJavaOptions) { Remove-Item Env:JAVA_TOOL_OPTIONS -ErrorAction SilentlyContinue }
    else { $env:JAVA_TOOL_OPTIONS=$previousJavaOptions }
}
Run-Required {python scripts/phase15/assert_junit.py} 'Integration gate'
Push-Location frontend
try {
    Run-Required {npm.cmd ci} 'Locked npm dependencies'
    Run-Required {npm.cmd test} 'Frontend tests'
    Run-Required {npm.cmd run build} 'Frontend build'
    Run-Required {npm.cmd audit --audit-level=high} 'Frontend dependency audit'
} finally { Pop-Location }
Run-Required {python scripts/phase15/verify_static.py} 'Static configuration checks'
Write-Host 'PASS: Source suites and static checks. See backend/target/site/jacoco/index.html'
