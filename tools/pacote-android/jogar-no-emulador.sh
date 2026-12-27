#!/usr/bin/env bash
# Instala o APK num Android virtual, abre o jogo e o joga ate a primeira batalha (jogar.js).
# Uso: jogar-no-emulador.sh <api> <imagem> <sim|nao>   (com RoguePlaneswalker.apk e teste.apk na pasta atual)
set -euo pipefail
API=$1; IMAGE="system-images;android-$API;$2;x86_64"; PLAY=$3
APP=com.rogueplaneswalker.game
TOOLS=$ANDROID_HOME/cmdline-tools/latest/bin
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
adb() { timeout 120 "$ANDROID_HOME/platform-tools/adb" "$@"; } # um Android virtual que travou nao segura o teste
mkdir -p telas
export ANDROID_AVD_HOME="$PWD/avd"
mkdir -p "$ANDROID_AVD_HOME"
sudo chmod 666 /dev/kvm
(yes || true) | "$TOOLS/sdkmanager" "$IMAGE" emulator platform-tools > /dev/null
echo no | "$TOOLS/avdmanager" create avd -n rogue -k "$IMAGE" -d pixel_6 --force > /dev/null
# Um celular comum: 4 GB de memoria e 512 MB para um jogo grande. A tela tem o tamanho de sempre com menos pontos, porque aqui nao ha placa de video
sed -i '/^hw.lcd/d' "$ANDROID_AVD_HOME/rogue.avd/config.ini"
printf 'hw.ramSize=4096\nvm.heapSize=512\ndisk.dataPartition.size=4G\nhw.keyboard=yes\nhw.lcd.width=540\nhw.lcd.height=1200\nhw.lcd.density=210\n' >> "$ANDROID_AVD_HOME/rogue.avd/config.ini"
emulator -avd rogue -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics -cores 4 -gpu swiftshader_indirect -memory 4096 > telas/emulador.txt 2>&1 &
sleep 5
kill -0 $! 2>/dev/null || { cat telas/emulador.txt; echo "O Android virtual nao ligou"; exit 1; }
timeout 300 "$ANDROID_HOME/platform-tools/adb" wait-for-device
timeout 300 bash -c 'until [ "$(adb shell getprop sys.boot_completed | tr -d "\r")" = 1 ]; do sleep 3; done'
adb shell settings put global window_animation_scale 0
adb logcat -G 16M
adb shell settings put secure immersive_mode_confirmations confirmed

why() { # o que o servidor do jogo responde e o que cada parte do app esta fazendo
  local pid; pid=$(adb shell pidof $APP)
  adb forward tcp:36743 tcp:36743
  curl -s -m 10 -o /dev/null -w "servidor: %{http_code} em %{time_total}s\n" http://127.0.0.1:36743/ || true
  local link; link=$(adb logcat -d | grep -oE 'http://localhost:36743/\?token=[a-f0-9]+' | tail -1)
  curl -sv -m 10 -o telas/pagina.html "$link" 2>&1 | grep -E "^[<>*]" | sed -E 's/(token|session)=[^; ]*/\1=…/gi' || true
  head -c 600 telas/pagina.html || true; echo
  adb root > /dev/null; sleep 3; adb wait-for-device
  adb shell "cat /proc/net/tcp /proc/net/tcp6 | grep -i :8F87" || true
  adb shell debuggerd -j "$pid" > telas/tarefas.txt 2>&1 || true
  grep -A12 -E '^"(main|WebServer)' telas/tarefas.txt | head -60 || true
}

open_game() { # abre o app e espera o jogo carregar
  adb logcat -c || true
  adb shell am start -W -n "$APP/forge.droid.MainActivity"
  local begin=$SECONDS shot=0
  until adb logcat -d -s Rogue:* | grep -qE "Game (ready|did not start)"; do
    sleep 2
    [ $shot = 0 ] && [ $((SECONDS - begin)) -ge 4 ] && { shot=1; adb exec-out screencap -p > "telas/$1-carregando.png"; }
    if [ $((SECONDS - begin)) -gt 300 ] || [ -z "$(adb shell pidof $APP)" ]; then break; fi
  done
  adb logcat -d > "telas/$1-registro.txt"
  if ! grep -q "Game ready" "telas/$1-registro.txt"; then
    adb exec-out screencap -p > "telas/$1-parou.png" || true
    grep -E "Rogue|AndroidRuntime|FATAL" "telas/$1-registro.txt" | tail -80
    echo "O jogo nao carregou ($1)"; exit 1
  fi
  echo "$1: carregou em $((SECONDS - begin)) s"
  for i in $(seq 40); do adb logcat -d -s Rogue:* | grep -qE "Page shown|Browser too old" && break; sleep 2; done
  sleep 15
  adb exec-out screencap -p > "telas/$1-aberto.png"
  adb logcat -d > "telas/$1-registro.txt"
  adb logcat -d -s Rogue:* | grep -E "Page|Browser" | cut -c1-300 | head -20 || true
  adb logcat -d -s Rogue:* | grep -qE "Page shown|Browser too old" || { why; echo "A pagina nao apareceu ($1)"; exit 1; }
  adb shell dumpsys meminfo $APP | grep -E "TOTAL|Dalvik Heap|Native Heap" | head -4
}

# O mesmo APK que se publica: abre, fecha e abre de novo
adb install -r RoguePlaneswalker.apk
open_game publicado
adb shell am force-stop $APP
open_game segunda-vez
adb uninstall $APP
if [ "$PLAY" != sim ]; then
  # O Android 8 virtual traz um navegador de 2018: o app tem de avisar, e nao mostrar uma pagina preta
  grep -q "Browser too old" telas/publicado-registro.txt || { echo "Faltou o aviso de navegador antigo"; exit 1; }
  exit 0
fi

# A versao de teste e igual, mas deixa o Playwright mexer na pagina
adb install -r teste.apk
open_game teste
(cd "$(mktemp -d)" && npm init -y > /dev/null && npm install --silent playwright@1.56 && pwd > /tmp/pw)
NODE_PATH="$(cat /tmp/pw)/node_modules" DEBUG=pw:android* timeout 300 node tools/pacote-android/jogar.js telas android 2> telas/playwright.txt || { tail -15 telas/playwright.txt | cut -c1-300; adb exec-out screencap -p > telas/teste-parou.png; adb logcat -d > telas/teste-registro.txt; exit 1; }
adb logcat -d > telas/teste-registro.txt
adb shell dumpsys meminfo $APP | grep -E "TOTAL|Dalvik Heap|Native Heap" | head -4
# Deitar o celular nao pode mudar nada: a batalha so cabe com ele em pe
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 6
adb exec-out screencap -p > telas/6-celular-deitado.png
# Sair e voltar tambem nao
adb shell input keyevent KEYCODE_BACK; sleep 5
adb shell am start -n "$APP/forge.droid.MainActivity"; sleep 6
adb exec-out screencap -p > telas/7-voltou.png
