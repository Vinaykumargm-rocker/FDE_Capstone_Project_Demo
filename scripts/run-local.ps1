# Starts the app for a demo. Needs PostgreSQL running with database "bookworm" (see README) and a JWT secret
# (JWT_SECRET env var or the git-ignored backend/local.properties).
#   -MockCarrier   shipments advance every few seconds, so returns can be tried (off by default in the app)
#   -AdminEmail    create/promote this admin at startup; the password is read from APP_ADMIN_PASSWORD or prompted
#   -Frontend      also start the Vite dev server (http://localhost:5173) in another window
param(
    [switch]$MockCarrier,
    [string]$AdminEmail,
    [switch]$Frontend
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$backend = Join-Path $root 'backend'
Set-Location $backend

if (-not $env:JWT_SECRET -and -not (Test-Path (Join-Path $backend 'local.properties'))) {
    throw 'No JWT secret: set JWT_SECRET or create backend/local.properties with app.jwt.secret=<32+ random characters>.'
}
if ($MockCarrier) {
    $env:APP_SHIPPING_MOCK_CARRIER_ENABLED = 'true'
    $env:APP_SHIPPING_MOCK_CARRIER_TICK_MS = '3000'
}
if ($AdminEmail) {
    $env:APP_ADMIN_EMAIL = $AdminEmail
    if (-not $env:APP_ADMIN_PASSWORD) {
        $secure = Read-Host 'Admin password' -AsSecureString
        $env:APP_ADMIN_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
            [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
    }
}
if ($Frontend) {
    Start-Process powershell -ArgumentList '-NoProfile', '-Command', "cd '$root\frontend'; npm.cmd install; npm.cmd run dev"
}
Write-Host 'Backend: http://localhost:8080  Swagger UI: http://localhost:8080/swagger-ui.html'
& "$backend\mvnw.cmd" spring-boot:run
