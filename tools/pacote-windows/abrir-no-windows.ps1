# Abre o pacote como quem baixou: dois cliques no .exe, espera a tela inicial e usa o "Jogar no navegador".
# Uso: abrir-no-windows.ps1 <pasta do pacote> <pasta para as capturas>
param([string]$Pacote, [string]$Telas)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
Add-Type @"
using System; using System.Runtime.InteropServices;
public static class Tela {
  [StructLayout(LayoutKind.Sequential)] public struct Ret { public int Esq, Topo, Dir, Base; }
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr j, out Ret r);
  [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr j);
  [DllImport("user32.dll")] public static extern bool SetCursorPos(int x, int y);
  [DllImport("user32.dll")] public static extern void mouse_event(uint f, uint x, uint y, uint d, UIntPtr e);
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
Start-Process $exes[0].FullName

# A tela de abertura tambem e uma janela, menor: a do jogo tem pelo menos 800 de largura
$janela = $null
$tela = [Windows.Forms.Screen]::PrimaryScreen.Bounds
foreach ($i in 1..120) {
  Start-Sleep 1
  $p = JogoAberto
  if ($p) {
    $r = New-Object Tela+Ret
    [void][Tela]::GetWindowRect($p.MainWindowHandle, [ref]$r)
    if (($r.Dir - $r.Esq) -ge 790) { $janela = $p; break }
  }
}
if (-not $janela) {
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
Write-Host "Aberto em $i s: $($janela.MainWindowTitle)"
Start-Sleep 15
Capturar '1-abertura'
# Na primeira vez o jogo oferece baixar o indice de imagens; Esc fecha a pergunta
[void][Tela]::SetForegroundWindow($janela.MainWindowHandle)
[Windows.Forms.SendKeys]::SendWait('{ESC}')
Start-Sleep 5
Capturar '2-tela-inicial'

# "Jogar no navegador" fica no alto, a esquerda das moedas (RogueHubPanel.paintBrowserButton)
[void][Tela]::GetWindowRect($janela.MainWindowHandle, [ref]$r)
[void][Tela]::SetCursorPos([Math]::Min($r.Dir, $tela.Width) - 260, [Math]::Max($r.Topo, 0) + 59)
Start-Sleep 1
[Tela]::mouse_event(2, 0, 0, 0, [UIntPtr]::Zero); [Tela]::mouse_event(4, 0, 0, 0, [UIntPtr]::Zero)
Start-Sleep 3
Capturar '3-pergunta'
[Windows.Forms.SendKeys]::SendWait('{ENTER}')
$no_ar = $false
foreach ($i in 1..90) {
  Start-Sleep 1
  if (Get-NetTCPConnection -State Listen -LocalPort 36743 -ErrorAction SilentlyContinue) { $no_ar = $true; break }
}
Start-Sleep 12
Capturar '4-navegador'
if (-not $no_ar) { throw 'A versao do navegador nao abriu em 90 s' }
if (Get-Process -Id $janela.Id -ErrorAction SilentlyContinue) { throw 'O programa continuou aberto junto com a versao do navegador' }
Write-Host "Versao do navegador no ar em $i s"
