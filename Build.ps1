param([switch]$AlleenBouwen)
$ErrorActionPreference = 'Stop'
try {
    $projectFolder = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '')).Path
    Set-Location -LiteralPath $projectFolder
    $antPath = Join-Path (Split-Path -Parent $projectFolder) 'apache-ant-1.10.7\bin\ant.bat'
    if (-not (Test-Path -LiteralPath $antPath)) { throw "Ant ontbreekt: $antPath" }
    if (-not $env:JAVA_HOME -or -not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\javac.exe'))) {
        $compilerPath = (Get-Command javac.exe -ErrorAction Stop).Source
        $env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $compilerPath)
    }
    $javaPath = Join-Path $env:JAVA_HOME 'bin\java.exe'
    Write-Host 'FreeCol 1.3 - JAR bouwen...' -ForegroundColor Cyan
    & $antPath '-DFreeCol.Revision=1.3.0alpha12' package
    if ($LASTEXITCODE -ne 0) { throw "Bouwen mislukt (code $LASTEXITCODE)." }
    if (-not (Test-Path -LiteralPath 'jar\FreeCol.jar')) { throw 'FreeCol.jar ontbreekt na de build.' }
    if ($AlleenBouwen) { exit 0 }
    #Write-Host 'FreeCol 1.3 starten...' -ForegroundColor Green
    #& $javaPath '-Xmx2G' '-jar' (Join-Path $projectFolder 'jar\FreeCol.jar') '--no-intro'
    #if ($LASTEXITCODE -ne 0) { throw "FreeCol is gestopt met foutcode $LASTEXITCODE." }
} catch {
    Write-Host $_.Exception.Message -ForegroundColor Red
    if (-not $AlleenBouwen) { Read-Host 'Druk op Enter om dit venster te sluiten' | Out-Null }
    exit 1
}
