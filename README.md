# Eliane 2.0 + OpenCode

Aplicativo Android **independente** (package `com.eliane.v2`, instala ao lado da
Eliane original, que **não** é tocada por este projeto), com o **OpenCode como
motor real** de raciocínio/execução, embarcado no aparelho.

## Estado real (Fase 0/1 — 2026-12-25)

- ✅ Host OpenCode embarcado (`host/`, TypeScript/Bun) falando **NDJSON em
  stdin/stdout** com o app Kotlin. Sem `localhost`, sem `127.0.0.1`, sem
  servidor TCP, sem `opencode serve`, sem Termux.
- ✅ `@opencode/sdk` **2.6.7** (pinado): segundo a doc oficial
  (https://opencode.ai/docs/build/sdk/) e o README do pacote, ele hospeda o
  OpenCode dentro do app e roteia pelo router HTTP **em memória**, sem abrir
  listener.
- ✅ Spike de cross-compile Android comprovado para um hello mínimo com Bun
  1.4.4: ELF aarch64, interpreter `/system/bin/linker64` (Bionic), alinhamento
  16 KB. **Mas o runtime sozinho tem ~110 MB** — ver `docs/VIABILIDADE.md`.
- ✅ Esqueleto Android Kotlin + Jetpack Compose: chat, seletor Local (padrao)/Online, timeline ao vivo do OpenCode,
  indicador do motor, microfone (STT pt-BR) + TTS pt-BR, histórico persistido,
  ponte `OpenCodeBridge` com estado honesto (host ausente = aviso, sem fingir
  resposta), segredos via Android Keystore.
- ⚠️ **Ainda NÃO testado em aparelho real** e o APK ainda não foi compilado
  localmente (ambiente de preparo sem Java/Gradle). O CI
  (`.github/workflows/build.yml`) compila host + APK debug.
- ⚠️ "Local" nesta fase = OpenCode rodando no aparelho; **modelo 100% offline
  não está incluído** (é uma peça separada e pesada). Sem provedor configurado
  pelo usuário, prompt real não responde.

## Como publicar (passo do dono)

1. Criar no GitHub um repositório **privado** chamado `eliane-opencode-2.0`
   (conta Delfino-Odilio), sem README inicial.
2. Selecionar esse repositório no acesso da integração da Muse (se quiser que
   ela faça push), ou subir o zip `eliane-opencode-2.0-fase1.zip`.
3. Push: `git remote add origin https://github.com/Delfino-Odilio/eliane-opencode-2.0.git && git push -u origin main`
4. No GitHub: Actions → `build` → baixar o artefato `eliane-2.0-debug-apk`.

## Estrutura

- `host/` — motor OpenCode embarcado (NDJSON, testes de protocolo)
- `app/` — Android Kotlin/Compose (`opencode/`, `voice/`, `chat/`, `settings/`)
- `docs/` — arquitetura, viabilidade (com evidências), plano, prompt mestre
- `scripts/check-no-tcp.sh` — trava anti-localhost/TCP

Nenhuma chave de API, dado pessoal ou segredo neste repositório.
