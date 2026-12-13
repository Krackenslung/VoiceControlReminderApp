<#
.SYNOPSIS
  Arranca todo lo necesario para las pruebas: PostgreSQL, backend y tunel https.
.DESCRIPTION
  Es seguro repetirlo: lo que ya esta corriendo no se reinicia.
  La URL del tunel rapido (trycloudflare) CAMBIA cada vez que el tunel se reinicia. Si cambio,
  el APK instalado deja de llegar al servidor; usa -UpdateApp para recompilar apuntando a la URL nueva.
.PARAMETER UpdateApp
  Si la URL del tunel no coincide con android\local.properties: la actualiza, compila el APK
  (debug + release) e instala el debug en el celular si hay uno conectado por adb.
.PARAMETER NoTunnel
  No arranca el tunel (solo PostgreSQL y backend).
.PARAMETER PgHome
  Carpeta con pgsql\ y data\ (por defecto %USERPROFILE%\avisame-pg).
.PARAMETER TunnelHome
  Carpeta con cloudflared.exe (por defecto %USERPROFILE%\avisame-tunnel).
#>
param(
  [switch]$UpdateApp,
  [switch]$NoTunnel,
  [string]$PgHome = (Join-Path $env:USERPROFILE 'avisame-pg'),
  [string]$TunnelHome = (Join-Path $env:USERPROFILE 'avisame-tunnel'),
  [int]$Port = 3000
)

$ErrorActionPreference = 'Stop'
$root    = Split-Path -Parent $PSScriptRoot
$backend = Join-Path $root 'backend'
$android = Join-Path $root 'android'
$logs    = Join-Path $env:USERPROFILE 'avisame-logs'
New-Item -ItemType Directory -Force $logs | Out-Null

function Say($msg)  { Write-Host "[avisame] $msg" }
function Fail($msg) { Write-Host "[avisame] ERROR: $msg" -ForegroundColor Red; exit 1 }

function Test-Url($url) {
  try { return (Invoke-WebRequest $url -UseBasicParsing -TimeoutSec 8).StatusCode -eq 200 } catch { return $false }
}
function Wait-Until([scriptblock]$check, [int]$seconds) {
  $end = (Get-Date).AddSeconds($seconds)
  while ((Get-Date) -lt $end) { if (& $check) { return $true }; Start-Sleep -Milliseconds 700 }
  return $false
}

# ---------- Comprobaciones previas ----------
$pgBin = Join-Path $PgHome 'pgsql\bin'
if (-not (Test-Path (Join-Path $pgBin 'postgres.exe'))) { Fail "No encuentro PostgreSQL en $pgBin (usa -PgHome)." }
if (-not (Test-Path (Join-Path $PgHome 'data\PG_VERSION'))) { Fail "No encuentro el clúster en $PgHome\data." }
if (-not (Test-Path (Join-Path $backend '.env'))) { Fail "Falta backend\.env (copialo de .env.example)." }
if (-not (Get-Command node -ErrorAction SilentlyContinue)) { Fail 'node no esta en el PATH.' }
if (-not (Select-String -Path (Join-Path $backend '.env') -Pattern '^DATABASE_URL=.+' -Quiet)) {
  Fail 'backend\.env no tiene DATABASE_URL; sin ella no se guarda la evaluacion.'
}

# ---------- 1. PostgreSQL ----------
& (Join-Path $pgBin 'pg_isready.exe') -h localhost -p 5432 | Out-Null
if ($LASTEXITCODE -eq 0) {
  Say 'PostgreSQL: ya estaba corriendo.'
} else {
  Say 'PostgreSQL: arrancando...'
  Start-Process (Join-Path $pgBin 'postgres.exe') -ArgumentList '-D', (Join-Path $PgHome 'data') `
    -RedirectStandardOutput (Join-Path $logs 'postgres.out') -RedirectStandardError (Join-Path $logs 'postgres.log') -WindowStyle Hidden
  $ok = Wait-Until { & (Join-Path $pgBin 'pg_isready.exe') -h localhost -p 5432 | Out-Null; $LASTEXITCODE -eq 0 } 40
  if (-not $ok) { Fail "PostgreSQL no respondio en 40 s. Revisa $logs\postgres.log" }
  Say 'PostgreSQL: listo.'
}

# ---------- 2. Backend ----------
if (Test-Url "http://localhost:$Port/health") {
  Say "Backend: ya estaba corriendo en :$Port."
} else {
  Say 'Backend: arrancando...'
  Start-Process node -ArgumentList 'src/index.js' -WorkingDirectory $backend `
    -RedirectStandardOutput (Join-Path $logs 'backend.out') -RedirectStandardError (Join-Path $logs 'backend.err') -WindowStyle Hidden
  if (-not (Wait-Until { Test-Url "http://localhost:$Port/health" } 30)) {
    Fail "El backend no respondio. Revisa $logs\backend.err y $logs\backend.out"
  }
  Say 'Backend: listo.'
}
$out = Get-Content (Join-Path $logs 'backend.out') -ErrorAction SilentlyContinue | Select-Object -Last 3
if ($out -match 'DATABASE_URL not set') { Fail 'El backend arranco SIN base de datos (DATABASE_URL vacia).' }

# ---------- 3. Tunel ----------
$tunnelUrl = $null
if (-not $NoTunnel) {
  $cf = Join-Path $TunnelHome 'cloudflared.exe'
  if (-not (Test-Path $cf)) { Fail "No encuentro cloudflared.exe en $TunnelHome (usa -TunnelHome o -NoTunnel)." }
  $urlFile = Join-Path $logs 'tunnel-url.txt'
  $running = Get-Process cloudflared -ErrorAction SilentlyContinue
  if ($running -and (Test-Path $urlFile)) {
    $tunnelUrl = (Get-Content $urlFile -Raw).Trim()
    Say "Tunel: ya estaba corriendo."
  } else {
    if ($running) { $running | Stop-Process -Force }
    Say 'Tunel: arrancando...'
    Remove-Item (Join-Path $logs 'tunnel.err'), (Join-Path $logs 'tunnel.out') -ErrorAction SilentlyContinue
    Start-Process $cf -ArgumentList 'tunnel', '--url', "http://localhost:$Port", '--no-autoupdate' `
      -RedirectStandardOutput (Join-Path $logs 'tunnel.out') -RedirectStandardError (Join-Path $logs 'tunnel.err') -WindowStyle Hidden
    $rx = 'https://[a-z0-9-]+\.trycloudflare\.com'
    $found = Wait-Until {
      $m = Select-String -Path (Join-Path $logs 'tunnel.err'), (Join-Path $logs 'tunnel.out') -Pattern $rx -ErrorAction SilentlyContinue | Select-Object -First 1
      if ($m) { $script:tunnelUrl = $m.Matches[0].Value; $true } else { $false }
    } 40
    if (-not $found) { Fail "El tunel no dio una URL. Revisa $logs\tunnel.err" }
    Set-Content $urlFile $tunnelUrl -Encoding ASCII
  }
  if (-not (Wait-Until { Test-Url "$tunnelUrl/health" } 40)) {
    Fail "La URL $tunnelUrl no responde desde internet todavia. Espera unos segundos y repite el script."
  }
  Say 'Tunel: listo.'
}

# ---------- 4. App apuntando a la URL correcta ----------
$props = Join-Path $android 'local.properties'
$appUrl = $null
if (Test-Path $props) {
  $line = Select-String -Path $props -Pattern '^avisame\.apiBaseUrl=(.*)$' | Select-Object -First 1
  if ($line) { $appUrl = $line.Matches[0].Groups[1].Value.Trim() }
}
$mismatch = $tunnelUrl -and ($appUrl.TrimEnd('/') -ne $tunnelUrl.TrimEnd('/'))
if ($mismatch -and $UpdateApp) {
  Say "Actualizando la app a $tunnelUrl y recompilando..."
  $new = Get-Content $props | ForEach-Object { if ($_ -match '^avisame\.apiBaseUrl=') { "avisame.apiBaseUrl=$tunnelUrl/" } else { $_ } }
  Set-Content $props $new -Encoding ASCII
  $jbr = 'C:\Program Files\Android\Android Studio\jbr'
  if (Test-Path $jbr) { $env:JAVA_HOME = $jbr }
  Push-Location $android
  try {
    & .\gradlew.bat installDebug assembleRelease --console=plain 2>&1 | Select-String -CaseSensitive -Pattern '^e: |Installed on|BUILD (SUCCESSFUL|FAILED)' | ForEach-Object { Say $_.Line }
    if ($LASTEXITCODE -ne 0) {
      Say 'Gradle fallo; reintentando una vez (a veces falla al copiar su reporte).'
      & .\gradlew.bat assembleRelease --console=plain 2>&1 | Select-String -CaseSensitive -Pattern '^e: |BUILD (SUCCESSFUL|FAILED)' | ForEach-Object { Say $_.Line }
    }
  } finally { Pop-Location }
  $appUrl = $tunnelUrl
  $mismatch = $false
}

# ---------- Resumen ----------
$apk = Join-Path $android 'app\build\outputs\apk\release\app-release.apk'
Write-Host ''
Write-Host '================ TODO LISTO ================'
Write-Host "Backend local : http://localhost:$Port"
if ($tunnelUrl) {
  Write-Host "URL publica   : $tunnelUrl"
  Write-Host "Panel         : $tunnelUrl/admin/   (contrasena = ADMIN_PASSWORD en backend\.env)"
}
Write-Host "Logs          : $logs"
if (Test-Path $apk) { Write-Host "APK release   : $apk" }
if ($mismatch) {
  Write-Host ''
  Write-Host "AVISO: la app esta compilada para '$appUrl' pero el tunel es '$tunnelUrl'." -ForegroundColor Yellow
  Write-Host '       El APK instalado NO llegara al servidor. Corre:  .\scripts\start-all.ps1 -UpdateApp' -ForegroundColor Yellow
}
Write-Host '============================================='
