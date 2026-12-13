$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $ProjectRoot

& "$ProjectRoot\build.ps1"
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

$testFiles = Get-ChildItem -Path "test" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -d "bin" -cp "bin;lib\mysql-connector-j.jar" $testFiles
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

java -cp "bin;lib\mysql-connector-j.jar" com.scheduleopt.ScheduleOptimizerTest
exit $LASTEXITCODE
