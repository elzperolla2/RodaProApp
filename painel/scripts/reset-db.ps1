# Apaga a base SQLite local do painel (Runtime) e, opcionalmente, os uploads.
#
# Uso:
#   npm run db:reset
#   npm run db:reset -- -IncludeUploads
#   npm run db:reset -- -Yes          # sem confirmacao interativa
#
# O Supabase (backup remoto) NAO e tocado por este script. Com
# RESTORE_ON_BOOT=true e BACKUP_DATABASE_URL configurados, o proximo boot
# pode restaurar o snapshot remoto; desative o restore antes de resetar.

[CmdletBinding()]
param(
  [switch]$IncludeUploads,
  [switch]$Yes
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

if ($env:RODAPRO_DATA_DIR) {
  $dataDir = $env:RODAPRO_DATA_DIR
  if (-not [IO.Path]::IsPathRooted($dataDir)) {
    $dataDir = Join-Path $root $dataDir
  }
} else {
  $dataDir = Join-Path $root 'data'
}
$dataDir = [IO.Path]::GetFullPath($dataDir)

$names = @(
  'rodapro.db',
  'rodapro.db-wal',
  'rodapro.db-shm',
  'rodapro.db-journal',
  'rodapro.db.restore',
  'rodapro.db.snapshot'
)
$targets = @($names | ForEach-Object { Join-Path $dataDir $_ })
if ($IncludeUploads) {
  $targets += Join-Path $dataDir 'uploads'
}

$existing = @($targets | Where-Object { Test-Path -LiteralPath $_ })
if ($existing.Count -eq 0) {
  Write-Host "Nenhum banco local encontrado em $dataDir. Nada a apagar." -ForegroundColor Green
  exit 0
}

Write-Host 'Serao apagados:' -ForegroundColor Yellow
$existing | ForEach-Object { Write-Host "  $_" }

if (-not $Yes) {
  $answer = Read-Host 'Confirmar? Digite APAGAR'
  if ($answer -ne 'APAGAR') {
    Write-Host 'Cancelado.' -ForegroundColor DarkGray
    exit 0
  }
}

$health = & curl.exe -s -o NUL -w '%{http_code}' --max-time 2 'http://127.0.0.1:3000/api/v1/health' 2>$null
if ($health -eq '200') {
  Write-Warning 'O painel parece estar no ar. Pare-o antes de apagar para evitar recriacao do banco.'
  if (-not $Yes) {
    $answer = Read-Host 'Continuar mesmo assim? Digite SIM'
    if ($answer -ne 'SIM') {
      Write-Host 'Cancelado.' -ForegroundColor DarkGray
      exit 0
    }
  }
}

foreach ($target in $existing) {
  Remove-Item -LiteralPath $target -Recurse -Force
  Write-Host "apagado: $target" -ForegroundColor DarkGray
}

Write-Host 'Base local removida. O proximo boot criara um banco vazio.' -ForegroundColor Green
