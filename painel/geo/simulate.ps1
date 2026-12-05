param(
  [string]$Base = "https://painel-rodapro.onrender.com"
)
$ErrorActionPreference = "Continue"

function Invoke-Timed {
  param([string]$Name, [string]$Method, [string]$Url, $Body)
  $sw = [Diagnostics.Stopwatch]::StartNew()
  try {
    if ($Body) {
      $json = $Body | ConvertTo-Json -Compress
      $r = Invoke-RestMethod -Uri $Url -Method $Method -ContentType "application/json" -Body $json -TimeoutSec 60
    } else {
      $r = Invoke-RestMethod -Uri $Url -Method $Method -TimeoutSec 60
    }
    $sw.Stop()
    [pscustomobject]@{ Caso = $Name; OK = $true; Ms = $sw.ElapsedMilliseconds; Resultado = ($r | ConvertTo-Json -Compress) }
  } catch {
    $sw.Stop()
    $status = ""
    if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
    [pscustomobject]@{ Caso = $Name; OK = $false; Ms = $sw.ElapsedMilliseconds; Resultado = "HTTP $status $($_.Exception.Message)" }
  }
}

$results = @()

Write-Host "== HEALTH ==" -ForegroundColor Cyan
$results += Invoke-Timed "health" "GET" "$Base/api/v1/geo/health"

Write-Host "== ROTAS ==" -ForegroundColor Cyan
# Ji-Parana: centro -> UNIR (coordenadas validas)
$results += Invoke-Timed "rota valida centro->UNIR" "GET" "$Base/api/v1/geo/route?fromLat=-10.8790&fromLon=-61.9500&toLat=-10.8670&toLon=-61.9350"
# Coordenadas fora do estado (Sao Paulo)
$results += Invoke-Timed "rota fora da regiao (SP)" "GET" "$Base/api/v1/geo/route?fromLat=-23.5500&fromLon=-46.6300&toLat=-23.5600&toLon=-46.6400"
# Parametros invalidos
$results += Invoke-Timed "rota sem parametros" "GET" "$Base/api/v1/geo/route"

Write-Host "== ENDERECOS ==" -ForegroundColor Cyan
$results += Invoke-Timed "endereco valido" "GET" "$Base/api/v1/geo/search?q=Rua%20Maringa%2C%20Ji-Parana"
$results += Invoke-Timed "endereco inexistente" "GET" "$Base/api/v1/geo/search?q=Rua%20Que%20Nao%20Existe%20XYZ%209999"
$results += Invoke-Timed "endereco curto (invalido)" "GET" "$Base/api/v1/geo/search?q=ab"

Write-Host "== ROBO ENGATILHADO (2a corrida) ==" -ForegroundColor Cyan
$pickup = @{ lat = -10.9000; lon = -61.9500 }
$dropoff = @{ lat = -10.8800; lon = -61.9500 }

$results += Invoke-Timed "engatilhado: 1,2 km apos desembarque (aceita)" "POST" "$Base/api/v1/geo/enroute" @{
  currentPickup = $pickup; currentDropoff = $dropoff; newPickup = @{ lat = -10.8690; lon = -61.9500 }
}
$results += Invoke-Timed "engatilhado: atras do trajeto (recusa)" "POST" "$Base/api/v1/geo/enroute" @{
  currentPickup = $pickup; currentDropoff = $dropoff; newPickup = @{ lat = -10.9150; lon = -61.9500 }
}
$results += Invoke-Timed "engatilhado: na rota, 50 m ao lado (aceita)" "POST" "$Base/api/v1/geo/enroute" @{
  currentPickup = $pickup; currentDropoff = $dropoff; newPickup = @{ lat = -10.8900; lon = -61.9495 }
}
$results += Invoke-Timed "engatilhado: 2,7 km ao lado (recusa)" "POST" "$Base/api/v1/geo/enroute" @{
  currentPickup = $pickup; currentDropoff = $dropoff; newPickup = @{ lat = -10.8800; lon = -61.9250 }
}
$results += Invoke-Timed "engatilhado: corpo invalido" "POST" "$Base/api/v1/geo/enroute" @{ foo = "bar" }

$results | Format-Table -AutoSize -Wrap
$results | ConvertTo-Json -Depth 4 | Set-Content "$PSScriptRoot\ultimo-simulado.json"
Write-Host "`nSalvo em geo\ultimo-simulado.json" -ForegroundColor DarkGray
