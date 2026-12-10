# Rogue Planeswalker no navegador: o Forge desktop roda numa tela virtual
# e é mostrado no navegador pelo noVNC.
# Build (na raiz do repositório):
#   docker build -f docker/navegador/Dockerfile -t rogue-planeswalker .
# Uso: ver docker/navegador/LEIA-ME.md

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY . .
RUN mvn -B -q -pl forge-gui-desktop -am package \
        -DskipTests -Dcheckstyle.skip -Dlaunch4j.skip=true \
 && mkdir -p /out \
 && cp forge-gui-desktop/target/forge-gui-desktop-*-jar-with-dependencies.jar /out/forge.jar \
 && cp -r forge-gui/res /out/res

FROM eclipse-temurin:17-jre-jammy
RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
        xvfb x11vnc openbox novnc websockify tini \
        fonts-dejavu-core fontconfig libxrender1 libxtst6 libxi6 \
 && rm -rf /var/lib/apt/lists/* \
 && printf '<!DOCTYPE html><meta http-equiv="refresh" content="0; url=vnc.html?autoconnect=1&resize=scale&reconnect=1">' \
        > /usr/share/novnc/index.html
COPY --from=build /out /opt/forge
# Em builds de desenvolvimento o Forge procura os recursos em ../forge-gui/
RUN ln -s /opt/forge /opt/forge-gui
COPY docker/navegador/entrypoint.sh /entrypoint.sh
RUN chmod +x /entrypoint.sh

# RESOLUCAO: tamanho da tela virtual. SENHA: senha do navegador (até 8 caracteres).
# FORGE_MEMORIA: memória máxima do Forge.
ENV RESOLUCAO=1600x900x24 SENHA= FORGE_MEMORIA=3g
EXPOSE 8080
# Preferências, saves e imagens de cartas baixadas ficam aqui.
VOLUME ["/root/.forge", "/root/.cache/forge"]
ENTRYPOINT ["tini", "--", "/entrypoint.sh"]
