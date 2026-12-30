$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Invoke-Checked([string]$Program, [string[]]$Arguments) {
  & $Program @Arguments
  if ($LASTEXITCODE -ne 0) { throw "$Program failed ($LASTEXITCODE)." }
}

Invoke-Checked 'mvn' @('-B', '-ntp', '-f', 'backend/pom.xml', 'test')
Invoke-Checked 'npm' @('--prefix', 'frontend', 'ci')
Invoke-Checked 'npm' @('--prefix', 'frontend', 'run', 'check:architecture')
Invoke-Checked 'npm' @('--prefix', 'frontend', 'run', 'build')
Write-Host 'Backend tests, frontend architecture check and build all passed.'
