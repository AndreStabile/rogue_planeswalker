@echo off
rem Rogue Planeswalker: abre direto no modo, com o visual proprio. Usa o Java desta pasta.
rem (O mesmo que "Rogue Planeswalker.exe". Para o Forge com todos os modos, use "Forge completo.bat".)
cd /d "%~dp0jogo"
if not exist "%~dp0jre\bin\javaw.exe" (
  echo Nao achei a pasta jre. Descompacte o zip inteiro antes de abrir o jogo.
  pause
  exit /b 1
)
start "Rogue Planeswalker" "%~dp0jre\bin\javaw.exe" -Xmx3g -Drogue.planeswalker=true -Dio.netty.tryReflectionSetAccessible=true -Dfile.encoding=UTF-8 --add-opens java.desktop/java.beans=ALL-UNNAMED --add-opens java.desktop/javax.swing.border=ALL-UNNAMED --add-opens java.desktop/javax.swing.event=ALL-UNNAMED --add-opens java.desktop/sun.swing=ALL-UNNAMED --add-opens java.desktop/java.awt.image=ALL-UNNAMED --add-opens java.desktop/java.awt.color=ALL-UNNAMED --add-opens java.desktop/sun.awt.image=ALL-UNNAMED --add-opens java.desktop/javax.swing=ALL-UNNAMED --add-opens java.desktop/java.awt=ALL-UNNAMED --add-opens java.base/java.util=ALL-UNNAMED --add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.lang.reflect=ALL-UNNAMED --add-opens java.base/java.text=ALL-UNNAMED --add-opens java.desktop/java.awt.font=ALL-UNNAMED --add-opens java.base/jdk.internal.misc=ALL-UNNAMED --add-opens java.base/sun.nio.ch=ALL-UNNAMED --add-opens java.base/java.nio=ALL-UNNAMED --add-opens java.base/java.math=ALL-UNNAMED --add-opens java.base/java.util.concurrent=ALL-UNNAMED --add-opens java.base/java.net=ALL-UNNAMED -jar forge.jar
