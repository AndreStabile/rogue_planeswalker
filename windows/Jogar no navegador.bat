@echo off
rem Rogue Planeswalker no navegador: liga o jogo neste PC e abre a pagina dele no navegador. Feche a janelinha para sair.
cd /d "%~dp0jogo"
if not exist "%~dp0jre\bin\javaw.exe" (
  echo Nao achei a pasta jre. Descompacte o zip inteiro antes de abrir o jogo.
  pause
  exit /b 1
)
start "Rogue Planeswalker no navegador" "%~dp0jre\bin\javaw.exe" -Xmx3g -Drogue.planeswalker=true -Dio.netty.tryReflectionSetAccessible=true -Dfile.encoding=UTF-8 -jar forge-web.jar
