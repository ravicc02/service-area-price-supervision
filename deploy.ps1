$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Invoke-Checked([string]$Program, [string[]]$Arguments) {
  & $Program @Arguments
  if ($LASTEXITCODE -ne 0) { throw "$Program failed ($LASTEXITCODE)." }
}

$envFile = Join-Path $PSScriptRoot '.env'
if (-not (Test-Path -LiteralPath $envFile)) {
  throw 'Missing .env. Copy .env.example to .env and fill in every value first.'
}
$config = @{}
foreach ($line in Get-Content -LiteralPath $envFile) {
  $trimmed = $line.Trim()
  if (-not $trimmed -or $trimmed.StartsWith('#')) { continue }
  $pair = $trimmed -split '=', 2
  if ($pair.Length -eq 2) { $config[$pair[0].Trim()] = $pair[1].Trim() }
}
foreach ($key in @('DB_PASSWORD', 'DB_ROOT_PASSWORD', 'INITIAL_PASSWORD', 'JWT_SECRET')) {
  if (-not $config[$key] -or $config[$key].StartsWith('change-me')) {
    throw "Set a real value for $key in .env before deploying."
  }
}
if ($config['JWT_SECRET'].Length -lt 32) { throw 'JWT_SECRET must be at least 32 bytes.' }
$appPort = if ($config['APP_PORT']) { $config['APP_PORT'] } else { '8080' }

$revision = 'local'
$gitRevision = & git rev-parse HEAD 2>$null
if ($LASTEXITCODE -eq 0 -and $gitRevision) { $revision = $gitRevision.Trim() }
$env:REVISION = $revision
try {
  Invoke-Checked 'docker' @('compose', 'up', '-d', '--build')
  $ready = $false
  for ($i = 0; $i -lt 45; $i++) {
    try {
      $health = Invoke-RestMethod -Uri "http://127.0.0.1:$appPort/api/health" -TimeoutSec 3
      if ($health.status -eq 'ok') { $ready = $true; break }
    } catch { Start-Sleep -Seconds 2 }
  }
  if (-not $ready) { throw 'Application did not become ready. Check: docker compose logs app' }
  Write-Host "Running revision $revision at http://127.0.0.1:$appPort"
} finally {
  Remove-Item Env:REVISION -ErrorAction SilentlyContinue
}
