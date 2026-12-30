# Builds and tests everything the way CI does: backend (mvn verify) and the UI bundle.
# JWT_SECRET is not needed (the test profile has its own). local.properties is moved aside while the tests run so a
# local secret cannot hide a missing-secret problem, and it is always put back.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$backend = Join-Path $root 'backend'
Set-Location $backend
$local = Join-Path $backend 'local.properties'
$aside = "$local.verify-bak"
$moved = $false
try {
    if (Test-Path $local) { Move-Item $local $aside; $moved = $true }
    & "$backend\mvnw.cmd" -B verify
    if ($LASTEXITCODE -ne 0) { throw "mvn verify failed ($LASTEXITCODE)" }
} finally {
    if ($moved) { Move-Item $aside $local }
}
Set-Location (Join-Path $root 'frontend')
if (-not (Test-Path 'node_modules')) { npm.cmd ci }
npm.cmd run build
if ($LASTEXITCODE -ne 0) { throw "npm run build failed ($LASTEXITCODE)" }
Write-Host 'VERIFY OK: backend tests and UI build passed.' -ForegroundColor Green
