# Sobe o painel (se ainda nao estiver no ar) e abre um tunel temporario
# do Cloudflare para testar o app em um celular fora da rede local.
#
# Uso:
#   npm run tunnel
#
# A URL https://*.trycloudflare.com aparece no terminal e e publicada no
# Supabase, de onde o app do motorista a descobre sozinho. A URL muda a cada
# execucao.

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

# Segredo que autoriza gravar o endereco vigente no Supabase (descoberta do app).
$endpointSecret = $env:RODANORTE_ENDPOINT_SECRET
if (-not $endpointSecret) {
  $envFile = Join-Path $root '.env'
  if (Test-Path $envFile) {
    $line = Get-Content $envFile | Where-Object { $_ -match '^\s*RODANORTE_ENDPOINT_SECRET\s*=' } | Select-Object -Last 1
    if ($line) { $endpointSecret = ($line -split '=', 2)[1].Trim().Trim('"').Trim("'") }
  }
}

$supabaseKey = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImdydG13cmxteWpzdG5wcHRzZ2ptIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTY0MzA3ODAsImV4cCI6MjExMjAwNjc4MH0.TL46l_BFkTiWShHYkHoJ66lrtQcVwsovP1V8YaSDhAo'
$dataDir = Join-Path $root 'data'
$logPath = Join-Path $dataDir 'tunnel.log'
$errPath = Join-Path $dataDir 'tunnel.err.log'
New-Item -ItemType Directory -Force -Path $dataDir | Out-Null

# So um tunel por vez: derruba cloudflared esquecidos de execucoes anteriores
# (processo orfao mantinha a URL antiga no ar e o log era sobrescrito).
Get-CimInstance Win32_Process -Filter "Name='cloudflared.exe'" | Where-Object {
  $_.ExecutablePath -eq $cloudflared -and $_.CommandLine -match [regex]::Escape("http://127.0.0.1:$port")
} | ForEach-Object {
  Write-Host "Encerrando tunel anterior (PID $($_.ProcessId))..." -ForegroundColor Yellow
  Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
}

Write-Host 'Abrindo tunel Cloudflare...' -ForegroundColor Cyan
$tunnel = Start-Process -FilePath $cloudflared `
  -ArgumentList 'tunnel', '--url', "http://127.0.0.1:$port", '--no-autoupdate' `
  -RedirectStandardOutput $logPath -RedirectStandardError $errPath `
  -PassThru -WindowStyle Hidden

$url = $null
for ($i = 0; $i -lt 90; $i++) {
  Start-Sleep -Seconds 1
  if ($tunnel.HasExited) { break }
  $found = Get-Content $logPath, $errPath -ErrorAction SilentlyContinue |
    Select-String -Pattern 'https://[A-Za-z0-9-]+\.trycloudflare\.com' -AllMatches |
    Select-Object -First 1
  if ($found) { $url = $found.Matches[0].Value; break }
}

Write-Host ''
if (-not $url) {
  Write-Host 'Nao consegui ler a URL do tunel. Veja data\tunnel.log e data\tunnel.err.log' -ForegroundColor Red
} else {
  Write-Host "Tunel ativo: $url" -ForegroundColor Green
  $publicOk = $false
  for ($i = 0; $i -lt 10; $i++) {
    $code = & curl.exe -s -o NUL -w '%{http_code}' --max-time 8 "$url/api/v1/health" 2>$null
    if ($code -and $code.Trim() -eq '200') { $publicOk = $true; break }
    Start-Sleep -Seconds 2
  }
  if (-not $publicOk) {
    Write-Host 'O tunel ainda nao respondeu o health: endereco nao publicado.' -ForegroundColor Yellow
  } elseif ($endpointSecret) {
    try {
      $body = @{ p_secret = $endpointSecret; p_url = $url } | ConvertTo-Json
      Invoke-RestMethod -Uri 'https://grtmwrlmyjstnpptsgjm.supabase.co/rest/v1/rpc/set_app_endpoint' `
        -Method Post -Headers @{ apikey = $supabaseKey; Authorization = "Bearer $supabaseKey" } `
        -ContentType 'application/json' -Body $body | Out-Null
      Write-Host 'Endereco publicado: o app do motorista assume esta URL sozinho no proximo inicio.' -ForegroundColor Green
    } catch {
      Write-Host "Falha ao publicar o endereco: $($_.Exception.Message)" -ForegroundColor Yellow
    }
  } else {
    Write-Host 'RODANORTE_ENDPOINT_SECRET ausente no .env: o app nao descobre a URL sozinho.' -ForegroundColor Yellow
  }
  Write-Host 'Pressione Ctrl+C para encerrar.' -ForegroundColor DarkGray
}

try {
  if ($tunnel -and -not $tunnel.HasExited) { Wait-Process -Id $tunnel.Id }
} finally {
  if ($tunnel -and -not $tunnel.HasExited) {
    & taskkill.exe /PID $tunnel.Id /T /F | Out-Null
  }
  if ($panel -and -not $panel.HasExited) {
    & taskkill.exe /PID $panel.Id /T /F | Out-Null
  }
}
