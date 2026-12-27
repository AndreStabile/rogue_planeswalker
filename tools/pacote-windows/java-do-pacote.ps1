# Monta o Java que vai no pacote, so com os modulos que o jogo pode usar.
# Uso: java-do-pacote.ps1 <pasta de saida>   (precisa de um JDK 17 em JAVA_HOME)
param([string]$Saida)
$ErrorActionPreference = 'Stop'

# java.se e a biblioteca padrao inteira. O resto: acesso interno (Netty, XStream), HTTPS com os certificados do Windows,
# textos em outras codificacoes, datas e numeros em portugues, e leitores de tela.
# Ficam de fora as ferramentas de quem programa: compilador, depurador, JShell e afins.
$modulos = 'java.se', 'jdk.unsupported', 'jdk.unsupported.desktop', 'jdk.crypto.ec', 'jdk.crypto.mscapi', 'jdk.charsets',
  'jdk.localedata', 'jdk.zipfs', 'jdk.net', 'jdk.management', 'jdk.naming.dns', 'jdk.accessibility', 'jdk.httpserver', 'jdk.jfr'

& "$env:JAVA_HOME\bin\jlink.exe" --add-modules ($modulos -join ',') '--include-locales=en,pt,pt-BR' `
  --strip-java-debug-attributes --no-header-files --no-man-pages --output $Saida
if ($LASTEXITCODE -ne 0) { throw 'O jlink falhou' }

if (Test-Path "$env:JAVA_HOME\NOTICE") { Copy-Item "$env:JAVA_HOME\NOTICE" $Saida }

# As classes do proprio Java ja lidas, para ele abrir mais rapido
& "$Saida\bin\java.exe" -Xshare:dump
if ($LASTEXITCODE -ne 0) { throw 'O arquivo de classes nao foi gerado' }
& "$Saida\bin\java.exe" -Xshare:on -version
if ($LASTEXITCODE -ne 0) { throw 'O arquivo de classes nao serve' }

$arquivos = Get-ChildItem $Saida -Recurse -File
Write-Host "Java do pacote: $($arquivos.Count) arquivos, $([int](($arquivos | Measure-Object Length -Sum).Sum / 1MB)) MB"
