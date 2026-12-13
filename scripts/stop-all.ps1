<#
.SYNOPSIS
  Apaga el tunel, el backend y PostgreSQL arrancados con start-all.ps1.
  Los datos de PostgreSQL se conservan.
#>
param(
  [string]$PgHome = (Join-Path $env:USERPROFILE 'avisame-pg'),
  [switch]$KeepPostgres
)
function Say($msg) { Write-Host "[avisame] $msg" }

$cf = Get-Process cloudflared -ErrorAction SilentlyContinue
if ($cf) { $cf | Stop-Process -Force; Say 'Tunel: detenido (la proxima URL sera distinta).' } else { Say 'Tunel: no estaba corriendo.' }
Remove-Item (Join-Path $env:USERPROFILE 'avisame-logs\tunnel-url.txt') -ErrorAction SilentlyContinue

$be = Get-CimInstance Win32_Process -Filter "Name='node.exe'" | Where-Object { $_.CommandLine -like '*src/index.js*' }
if ($be) { $be | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }; Say 'Backend: detenido.' } else { Say 'Backend: no estaba corriendo.' }

if (-not $KeepPostgres) {
  $pgBin = Join-Path $PgHome 'pgsql\bin'
  & (Join-Path $pgBin 'pg_isready.exe') -h localhost -p 5432 | Out-Null
  if ($LASTEXITCODE -eq 0) {
    & (Join-Path $pgBin 'pg_ctl.exe') -D (Join-Path $PgHome 'data') stop -m fast | Out-Null
    Say 'PostgreSQL: detenido de forma limpia (datos conservados).'
  } else { Say 'PostgreSQL: no estaba corriendo.' }
}
