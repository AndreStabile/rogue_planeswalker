# Abre o pacote como quem baixou: dois cliques no .exe, espera a pagina, abre de novo, fecha e abre a versao de janela.
# Uso: abrir-no-windows.ps1 <pasta do pacote> <pasta para as capturas>
param([string]$Pacote, [string]$Telas)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
Add-Type @"
using System; using System.Runtime.InteropServices;
public static class Tela {
  [StructLayout(LayoutKind.Sequential)] public struct Ret { public int Esq, Topo, Dir, Base; }
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr j, out Ret r);
}
"@
New-Item -ItemType Directory -Force $Telas | Out-Null

function Capturar($nome) {
  $b = [Windows.Forms.Screen]::PrimaryScreen.Bounds
  $img = New-Object Drawing.Bitmap $b.Width, $b.Height
  $g = [Drawing.Graphics]::FromImage($img)
  $g.CopyFromScreen($b.Location, [Drawing.Point]::Empty, $b.Size)
  $img.Save((Join-Path (Resolve-Path $Telas) "$nome.png"))
}
function JogoAberto { Get-Process javaw -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowHandle -ne 0 } | Select-Object -First 1 }

$exes = @(Get-ChildItem $Pacote -File | Where-Object { $_.Extension -in '.exe', '.bat', '.cmd' })
if ($exes.Count -ne 1) { throw "O pacote deve ter um unico executavel: $($exes.Name -join ', ')" }
# Um PC em portugues: o Java le o idioma do Windows, que o servidor de testes tem em ingles
$env:JAVA_TOOL_OPTIONS = '-Duser.language=pt -Duser.country=BR'
Start-Process $exes[0].FullName

# O .exe abre a versao do navegador: a tela de abertura, que carrega o jogo, e a pagina no navegador do PC
# Num PC rapido ela dura uns 2 segundos, entao as primeiras capturas sao seguidas
foreach ($i in 1..10) { Start-Sleep -Milliseconds 250; Capturar "1-carregando-$i" }
$no_ar = $false
foreach ($i in 1..120) {
  Start-Sleep 1
  if (Get-NetTCPConnection -State Listen -LocalPort 36743 -ErrorAction SilentlyContinue) { $no_ar = $true; break }
}
if (-not $no_ar) {
  Capturar 'nao-abriu'
  # O motivo: processos do jogo, o registro dele e o que o Java do pacote responde sem o .exe
  Get-CimInstance Win32_Process | Where-Object { $_.Name -match 'java|Rogue' } | Format-List Name, ProcessId, CommandLine | Out-String -Width 400 | Write-Host
  Get-Process | Where-Object { $_.MainWindowHandle -ne 0 } | ForEach-Object {
    $r = New-Object Tela+Ret; [void][Tela]::GetWindowRect($_.MainWindowHandle, [ref]$r)
    Write-Host "janela $($_.Name) '$($_.MainWindowTitle)' $($r.Esq),$($r.Topo) a $($r.Dir),$($r.Base)"
  }
  $registro = Join-Path $env:APPDATA 'Forge\forge.log'
  if (Test-Path $registro) { Get-Content $registro -Tail 60 -ErrorAction Continue | Write-Host } else { Write-Host 'sem forge.log' }
  Start-Process $exes[0].FullName -ArgumentList '--l4j-debug-all'
  Start-Sleep 20
  Get-ChildItem $Pacote -Recurse -Filter 'launch4j.log' | Get-Content | Write-Host
  $java = Join-Path (Resolve-Path $Pacote) 'jre\bin\java.exe'
  & $java -version 2>&1 | Out-String | Write-Host
  Get-WinEvent -FilterHashtable @{ LogName = 'Application'; Level = 2 } -MaxEvents 5 -ErrorAction SilentlyContinue | Format-List TimeCreated, Message | Out-String | Write-Host
  throw 'O jogo nao abriu em 2 minutos'
}
Write-Host "No ar em $i s"
$fora = Get-NetTCPConnection -State Listen -LocalPort 36743 | Where-Object { $_.LocalAddress -notin '127.0.0.1', '::1' }
if ($fora) { throw "O jogo atende a rede: $($fora.LocalAddress)" }
Start-Sleep 15
Capturar '2-pagina'
$idioma = Select-String -Path (Join-Path $env:APPDATA 'Forge\preferences\forge.preferences') -Pattern '^UI_LANGUAGE=(.*)$'
if (-not $idioma -or $idioma.Matches[0].Groups[1].Value.Trim() -ne 'pt-BR') { throw "O jogo nao abriu em portugues: $idioma" }
$servidor = (Get-NetTCPConnection -State Listen -LocalPort 36743).OwningProcess
if (-not (Get-NetTCPConnection -State Established -LocalPort 36743 -ErrorAction SilentlyContinue)) { throw 'O navegador nao abriu a pagina do jogo' }

# Abrir de novo com o jogo aberto so mostra a pagina outra vez
Start-Process $exes[0].FullName
Start-Sleep 12
Capturar '3-segunda-abertura'
$jogos = @(Get-Process javaw -ErrorAction SilentlyContinue)
if ($jogos.Count -ne 1 -or $jogos[0].Id -ne $servidor) { throw "Ha $($jogos.Count) jogos abertos depois da segunda abertura" }

# Fechar a pagina fecha o jogo
Get-Process msedge, chrome -ErrorAction SilentlyContinue | Stop-Process -Force
foreach ($i in 1..40) { Start-Sleep 1; if (-not (Get-Process -Id $servidor -ErrorAction SilentlyContinue)) { break } }
if (Get-Process -Id $servidor -ErrorAction SilentlyContinue) { throw 'O jogo continuou aberto depois de fechar a pagina' }
Write-Host "Fechou $i s depois da pagina"

# A versao de janela, com o comando do botao "Jogar em janela propria" (WindowVersion)
$raiz = Resolve-Path $Pacote
Start-Process (Join-Path $raiz 'jre\bin\javaw.exe') -WorkingDirectory (Join-Path $raiz 'jogo') -ArgumentList '-Xmx3g', '-XX:+ExplicitGCInvokesConcurrent', '-Drogue.planeswalker=true', '-Dio.netty.tryReflectionSetAccessible=true', '-Dfile.encoding=UTF-8', '-jar', 'forge.jar'
# A tela de abertura tambem e uma janela, menor: a do jogo tem pelo menos 800 de largura
$janela = $null
foreach ($i in 1..90) {
  Start-Sleep 1
  $p = JogoAberto
  if ($p) {
    $r = New-Object Tela+Ret
    [void][Tela]::GetWindowRect($p.MainWindowHandle, [ref]$r)
    if (($r.Dir - $r.Esq) -ge 790) { $janela = $p; break }
  }
}
Start-Sleep 10
Capturar '4-janela'
if (-not $janela) { throw 'A versao de janela nao abriu' }
Write-Host "Versao de janela aberta em $i s"
