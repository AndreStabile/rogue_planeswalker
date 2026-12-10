# Rogue Planeswalker no navegador

O Forge é um programa de desktop em Java. Esta pasta empacota o fork numa imagem Docker que roda o Forge numa tela virtual e mostra essa tela no navegador (noVNC). Não há reescrita: é o mesmo jogo, com mouse e teclado funcionando pelo navegador.

## No seu computador

Precisa só do [Docker Desktop](https://www.docker.com/products/docker-desktop/) (Windows, Mac ou Linux). Na raiz do repositório:

```
docker compose -f docker/navegador/docker-compose.yml up -d --build
```

- O primeiro build compila o Forge e leva de 5 a 15 minutos. Os seguintes são rápidos.
- Abra **http://localhost:8080** e digite a senha (`mudar123`, troque no `docker-compose.yml`).
- No Forge: **Rogue Planeswalker → Start New Run**.
- Na primeira vez o Forge oferece baixar o índice de imagens das cartas; pode aceitar. As imagens ficam guardadas no volume `forge-cache`.
- Para parar: `docker compose -f docker/navegador/docker-compose.yml down`. Saves, decks e preferências ficam no volume `forge-dados` e voltam na próxima vez.

## Num servidor, com link web

Qualquer VPS Linux com **2 vCPU e 4 GB de RAM** serve (o Forge usa até 3 GB). Você também precisa de um domínio ou subdomínio apontando para o IP do servidor (registro DNS do tipo A).

1. Instale o Docker no servidor e clone o repositório.
2. Copie `docker/navegador/env.exemplo` para `docker/navegador/.env` e preencha:
   - `DOMINIO`: o endereço, por exemplo `rogue.seudominio.com.br`.
   - `USUARIO` e `SENHA_HASH`: o login do navegador. Gere o hash com `docker run --rm caddy:2 caddy hash-password --plaintext 'sua-senha-forte'` e troque cada `$` por `$$`.
   - `SENHA_VNC`: a senha do noVNC, que é uma segunda barreira.
3. Suba:
   ```
   docker compose -f docker/navegador/docker-compose.servidor.yml --env-file docker/navegador/.env up -d --build
   ```
4. Abra `https://SEU_DOMINIO`. O Caddy obtém o certificado HTTPS sozinho e pede usuário e senha antes de mostrar o jogo.

Por que duas senhas: a senha do VNC tem no máximo 8 caracteres e trafega sem criptografia própria. O Caddy põe HTTPS e um login forte na frente. A porta 8080 do jogo não fica exposta.

## Limites conhecidos

- **Uma pessoa por vez.** Quem abrir o link vê e controla a mesma tela. Para mais jogadores, um container por pessoa (outra porta ou outro subdomínio).
- **Mantenha o link privado.** A política de fan content da Wizards não permite jogos com a IP de Magic distribuídos abertamente. Use só para você e um grupo fechado.
- **No celular** funciona, mas o Forge foi feito para mouse; em tela pequena fica apertado.
- Se o Forge for fechado pelo botão X, ele abre de novo sozinho em alguns segundos.

## Variáveis

| Variável | Padrão | O que faz |
|---|---|---|
| `SENHA` | vazio | Senha do noVNC (até 8 caracteres). Vazio = sem senha, só para uso local |
| `RESOLUCAO` | `1600x900x24` | Tamanho da tela virtual |
| `FORGE_MEMORIA` | `3g` | Memória máxima do Java |
