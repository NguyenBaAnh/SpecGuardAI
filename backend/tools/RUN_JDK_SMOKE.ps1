$ErrorActionPreference='Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
$out=Join-Path $PWD 'target\jdk-smoke'
New-Item -ItemType Directory -Force $out|Out-Null
$files=@(Get-ChildItem 'src/main/java/vn/edu/hust/specguard/domain' -Filter '*.java' | ForEach-Object FullName)
$files+=@('src/main/java/vn/edu/hust/specguard/security/Crypto.java','tools/JdkSmoke.java')
& javac --release 21 -d $out @files
if($LASTEXITCODE -ne 0){throw 'javac failed'}
& java -cp $out JdkSmoke
if($LASTEXITCODE -ne 0){throw 'Smoke test failed'}
& java tools/ParseJava.java src
if($LASTEXITCODE -ne 0){throw 'Syntax check failed'}
