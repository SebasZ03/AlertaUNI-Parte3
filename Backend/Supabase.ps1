param(
    [ValidateSet('Login', 'List', 'Deploy', 'DeployFcm')]
    [string]$Action = 'Login'
)
$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
$cliFolder = Join-Path $repoRoot '.local\supabase-cli'
$cliPath = Join-Path $cliFolder 'node_modules\.bin\supabase.cmd'
$env:DO_NOT_TRACK = '1'

if (-not (Test-Path -LiteralPath $cliPath)) {
    $env:npm_config_cache = Join-Path $repoRoot '.local\npm-cache'
    & npm.cmd install --prefix $cliFolder --no-audit --no-fund --save-exact supabase@3.5.0
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo instalar Supabase CLI 3.5.0.' }
}
if ($Action -eq 'Login') {
    Write-Host 'Inicia sesion con la misma cuenta que administra el proyecto Supabase.'
    Write-Host 'Completa el flujo del navegador. No pegues tokens administrativos en el chat.'
    & $cliPath login
    if ($LASTEXITCODE -ne 0) { throw 'El inicio de sesion no se completo.' }
    Write-Host 'Sesion CLI preparada. Puedes avisar a Codex para continuar.' -ForegroundColor Green
    exit 0
}

$configPath = Join-Path $repoRoot 'AlertaUNI\local.properties'
if (-not (Test-Path -LiteralPath $configPath)) { throw 'Falta AlertaUNI/local.properties.' }
$urlLine = Get-Content -LiteralPath $configPath | Where-Object { $_ -match '^SUPABASE_URL=' } | Select-Object -First 1
$urlLine = ([string]$urlLine).Replace('\:', ':')
if (-not $urlLine -or $urlLine -notmatch '^SUPABASE_URL=https://([a-z0-9]{20})\.supabase\.co/?$') {
    throw 'SUPABASE_URL debe apuntar al proyecto Supabase alojado del equipo.'
}
$projectRef = $Matches[1]
Write-Host "Proyecto de destino: $projectRef"
Push-Location $PSScriptRoot
try {
    if ($Action -eq 'List') {
        & $cliPath functions list "--remote=$projectRef"
    } elseif ($Action -eq 'DeployFcm') {
        & $cliPath functions deploy service-fcm-dispatcher "--remote=$projectRef" --use-api --no-verify-jwt --yes
    } else {
        # No database push, no pruning or deletion of remote functions.
        # User routes validate Auth in endpoint(); dispatcher validates its server secret.
        & $cliPath functions deploy "--remote=$projectRef" --use-api --no-verify-jwt --yes
    }
    if ($LASTEXITCODE -ne 0) { throw "Supabase CLI no completo la accion $Action." }
} finally { Pop-Location }
