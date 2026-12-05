# Sobe o painel (se ainda nao estiver no ar) e abre um tunel temporario
# do Cloudflare para testar o app em um celular fora da rede local.
#
# Uso:
#   npm run tunnel
#
# A URL https://*.trycloudflare.com aparece no terminal. Cole essa URL em
# Configuracoes -> Conexao Backend no app. A URL muda a cada execucao.

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

# Porta do painel: $env:PORT, depois PORT do .env, depois 3000.
$port = $env:PORT
if (-not $port) {
  $envFile = Join-Path $root '.env'
  if (Test-Path $envFile) {
    $portLine = Get-Content $envFile | Where-Object { $_ -match '^\s*PORT\s*=' } | Select-Object -Last 1
    if ($portLine) { $port = ($portLine -split '=', 2)[1].Trim().Trim('"').Trim("'") }
  }
}
if (-not $port) { $port = '3000' }

$cloudflared = Join-Path $root '.tools\cloudflared.exe'
if (-not (Test-Path $cloudflared)) {
  $msg = @"
cloudflared nao encontrado em $cloudflared

Baixe o binario oficial (Windows amd64) e salve nesse caminho:
https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe
"@
  throw $msg
}

function Test-Panel {
  $out = & curl.exe -s -o NUL -w '%{http_code}' --max-time 2 "http://127.0.0.1:$port/api/v1/health" 2>$null
  if ($LASTEXITCODE -ne 0 -or -not $out) { return $false }
  return ($out.Trim() -eq '200')
}

$panel = $null
if (-not (Test-Panel)) {
  Write-Host 'Iniciando o painel...' -ForegroundColor Cyan
  $panel = Start-Process -FilePath 'npm.cmd' -ArgumentList 'run', 'dev' `
    -WorkingDirectory $root -PassThru -WindowStyle Hidden

  $ready = $false
  for ($i = 0; $i -lt 60; $i++) {
    if (Test-Panel) { $ready = $true; break }
    Start-Sleep -Seconds 1
  }
  if (-not $ready) {
    if ($panel -and -not $panel.HasExited) {
      & taskkill.exe /PID $panel.Id /T /F | Out-Null
    }
    throw "O painel nao respondeu em http://127.0.0.1:$port/api/v1/health"
  }
}

Write-Host ''
Write-Host 'Tunel Cloudflare ativo. Copie a URL https://*.trycloudflare.com abaixo' -ForegroundColor Yellow
Write-Host 'e cole em Configuracoes -> Conexao Backend no app.' -ForegroundColor Yellow
Write-Host 'Pressione Ctrl+C para encerrar.' -ForegroundColor DarkGray
Write-Host ''

try {
  & $cloudflared tunnel --url "http://127.0.0.1:$port" --no-autoupdate
} finally {
  if ($panel -and -not $panel.HasExited) {
    & taskkill.exe /PID $panel.Id /T /F | Out-Null
  }
}
