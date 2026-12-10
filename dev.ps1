$ErrorActionPreference = 'Stop'
$previousJdk = $env:JAVA_HOME
$previousGradle = $env:GRADLE_USER_HOME
$previousTemp = $env:TEMP
$previousTmp = $env:TMP
Push-Location $PSScriptRoot
try {
    $localJdk = Get-ChildItem -Path '.local/jdk-25*' -Directory | Select-Object -First 1
    if ($localJdk) { $env:JAVA_HOME = $localJdk.FullName }
    $env:GRADLE_USER_HOME = Join-Path $PSScriptRoot '.local/gradle'
    $env:TEMP = Join-Path $PSScriptRoot '.local/tmp'
    $env:TMP = $env:TEMP
    New-Item -ItemType Directory -Force $env:TEMP | Out-Null
    & .\gradlew.bat @args
    $code = $LASTEXITCODE
} finally {
    $env:JAVA_HOME = $previousJdk
    $env:GRADLE_USER_HOME = $previousGradle
    $env:TEMP = $previousTemp
    $env:TMP = $previousTmp
    Pop-Location
}
exit $code
