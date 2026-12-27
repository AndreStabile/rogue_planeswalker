# Mede quanto o Explorador do Windows leva para descompactar o pacote, com o mesmo "Extrair tudo" de quem baixou.
# Uso: medir-descompactar.ps1 <pasta do pacote>
param([string]$Pacote)
$ErrorActionPreference = 'Stop'
$area = Join-Path $env:RUNNER_TEMP ([guid]::NewGuid())
$destino = Join-Path $area 'extraido'
New-Item -ItemType Directory $destino | Out-Null
$zip = Join-Path $area 'pacote.zip'
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::CreateFromDirectory((Resolve-Path $Pacote), $zip)
$total = @(Get-ChildItem $Pacote -Recurse -File -Force).Count
$soma = (Get-ChildItem $Pacote -Recurse -File -Force | Measure-Object Length -Sum).Sum

$shell = New-Object -ComObject Shell.Application
$relogio = [Diagnostics.Stopwatch]::StartNew()
# 4 = sem janela de progresso, 16 = sim para tudo
$shell.NameSpace($destino).CopyHere($shell.NameSpace($zip).Items(), 20)
do {
  $feito = Get-ChildItem $destino -Recurse -File -Force | Measure-Object Length -Sum
  if ($feito.Count -ge $total -and $feito.Sum -ge $soma) { break }
  Start-Sleep -Milliseconds 300
} while ($relogio.Elapsed.TotalMinutes -lt 6)
$segundos = [math]::Round($relogio.Elapsed.TotalSeconds, 1)
if ($feito.Count -lt $total) { throw "Descompactou so $($feito.Count) de $total arquivos em $segundos s" }
Write-Host "Explorador: $total arquivos, $([int]($soma / 1MB)) MB (zip de $([int]((Get-Item $zip).Length / 1MB)) MB) em $segundos s"
Remove-Item $area -Recurse -Force
