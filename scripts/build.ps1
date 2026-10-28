[CmdletBinding()]
param(
   [switch]$Offline
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$wrapper = Join-Path $projectRoot 'gradlew.bat'

if (-not $env:JAVA_HOME) {
   throw 'JAVA_HOME must point to a Java 8 JDK.'
}

$java = Join-Path $env:JAVA_HOME 'bin\java.exe'
if (-not (Test-Path -LiteralPath $java)) {
   throw "Java was not found at $java"
}

# cmd.exe merges stderr so Windows PowerShell 5.1 does not turn the version banner into a NativeCommandError.
$versionOutput = (cmd.exe /c "`"$java`" -version 2>&1") -join "`n"
if ($versionOutput -notmatch 'version "1\.8\.') {
   throw "Java 8 is required. Detected:`n$versionOutput"
}

$arguments = @('clean', 'build', '--console', 'plain')
if ($Offline) {
   $arguments += '--offline'
}

Push-Location $projectRoot
try {
   # Gradle writes compiler notes to stderr; only the exit code decides success.
   $previousPreference = $ErrorActionPreference
   $ErrorActionPreference = 'Continue'
   try {
      & $wrapper @arguments
   } finally {
      $ErrorActionPreference = $previousPreference
   }
   if ($LASTEXITCODE -ne 0) {
      throw "Gradle build failed with exit code $LASTEXITCODE"
   }
} finally {
   Pop-Location
}

Get-ChildItem -LiteralPath (Join-Path $projectRoot 'build\libs') -Filter '*.jar' |
   Select-Object Name, Length, LastWriteTime
