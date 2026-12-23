@echo off
rem Forge Web: joga o Forge no navegador (beta do Forge oficial). Abre uma janelinha com o link da pagina.
cd /d "%~dp0jogo"
if not exist "%~dp0jre\bin\javaw.exe" (
  echo Nao achei a pasta jre. Descompacte o zip inteiro antes de abrir o jogo.
  pause
  exit /b 1
)
start "Forge Web" "%~dp0jre\bin\javaw.exe" -Xmx3g -Dio.netty.tryReflectionSetAccessible=true -Dfile.encoding=UTF-8 -jar forge-web.jar
