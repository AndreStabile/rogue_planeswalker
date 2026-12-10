#!/bin/sh
# Sobe a tela virtual, o servidor VNC, o noVNC (porta 8080) e o Forge.
set -e
export DISPLAY=:1

Xvfb :1 -screen 0 "${RESOLUCAO:-1600x900x24}" -nolisten tcp &
sleep 1
openbox >/dev/null 2>&1 &

if [ -n "$SENHA" ]; then
    x11vnc -storepasswd "$SENHA" /tmp/vncpass >/dev/null 2>&1
    AUTH="-rfbauth /tmp/vncpass"
else
    echo "AVISO: sem SENHA definida, qualquer pessoa que alcance a porta 8080 pode jogar."
    AUTH="-nopw"
fi
x11vnc -display :1 -forever -shared -localhost -rfbport 5900 $AUTH -quiet >/dev/null 2>&1 &
websockify --web /usr/share/novnc 8080 localhost:5900 >/dev/null 2>&1 &
echo "Pronto: abra http://localhost:8080 no navegador."

# Na primeira execução, a janela do Forge abre maximizada (ocupa a tela toda do navegador).
mkdir -p /root/.forge/preferences
[ -f /root/.forge/preferences/window.xml ] || \
    printf '<?xml version="1.0"?>\n<layout x="0" y="0" w="1280" h="720" max="1"></layout>\n' \
        > /root/.forge/preferences/window.xml

cd /opt/forge
# Se o Forge for fechado, ele abre de novo.
while true; do
    java -Xmx"${FORGE_MEMORIA:-3g}" -Dio.netty.tryReflectionSetAccessible=true -Dfile.encoding=UTF-8 \
         --add-opens java.desktop/java.beans=ALL-UNNAMED --add-opens java.desktop/javax.swing.border=ALL-UNNAMED \
         --add-opens java.desktop/javax.swing.event=ALL-UNNAMED --add-opens java.desktop/sun.swing=ALL-UNNAMED \
         --add-opens java.desktop/java.awt.image=ALL-UNNAMED --add-opens java.desktop/java.awt.color=ALL-UNNAMED \
         --add-opens java.desktop/sun.awt.image=ALL-UNNAMED --add-opens java.desktop/javax.swing=ALL-UNNAMED \
         --add-opens java.desktop/java.awt=ALL-UNNAMED --add-opens java.base/java.util=ALL-UNNAMED \
         --add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.lang.reflect=ALL-UNNAMED \
         --add-opens java.base/java.text=ALL-UNNAMED --add-opens java.desktop/java.awt.font=ALL-UNNAMED \
         --add-opens java.base/jdk.internal.misc=ALL-UNNAMED --add-opens java.base/sun.nio.ch=ALL-UNNAMED \
         --add-opens java.base/java.nio=ALL-UNNAMED --add-opens java.base/java.math=ALL-UNNAMED \
         --add-opens java.base/java.util.concurrent=ALL-UNNAMED --add-opens java.base/java.net=ALL-UNNAMED \
         -jar forge.jar || true
    sleep 2
done
