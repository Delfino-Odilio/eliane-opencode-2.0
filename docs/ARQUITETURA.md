# Arquitetura — Eliane 2.0

```
┌──────────────────────── Android (com.eliane.v2) ────────────────────────┐
│ Compose UI ── chat / seletor Local-Online / indicador do motor          │
│ VoiceController ── SpeechRecognizer + TextToSpeech pt-BR                │
│ ChatStore ── histórico JSON versionado (Room na Fase 5)                 │
│ SecureStore ── AES-GCM + Android Keystore (chaves do usuário)           │
│ OpenCodeBridge ── ProcessBuilder + NDJSON stdin/stdout + Flow eventos   │
└──────────────────────────────┬──────────────────────────────────────────┘
                               │ stdin/stdout (sem TCP, sem localhost)
┌──────────────────────────────▼──────────────────────────────────────────┐
│ libeliane_host.so  (ELF aarch64/Bionic em jniLibs/arm64-v8a,            │
│ extraído p/ nativeLibraryDir, extractNativeLibs/useLegacyPackaging)     │
│ host/src/main.ts ── NDJSON: ping, session.create, session.prompt,       │
│                     session.abort, shutdown, eventos assíncronos        │
│ @opencode/sdk 2.6.7 ── OpenCode.create() em memória (router interno,   │
│                     nenhum listener HTTP)                               │
└─────────────────────────────────────────────────────────────────────────┘
```

Decisões:
- **Módulo único com pacotes separados** nesta fase (`opencode`, `voice`,
  `chat`, `settings`, `memory`, `ui`); modularizar Gradle só quando houver
  ganho real (evita over-engineering e build lento).
- **W^X**: desde targetSdk 29 não se executa binário de diretório gravável.
  O caminho viável é executável renomeado `lib*.so` em `jniLibs/arm64-v8a`
  executado de `nativeLibraryDir` — por isso `extractNativeLibs=true` e
  `useLegacyPackaging=true`, `abiFilters=arm64-v8a`.
- **Sessões**: histórico pessoal da Eliane (ChatStore) ≠ sessões do OpenCode
  (banco próprio via `--database` no filesDir). Associação de IDs na Fase 5.
- **Sem agente paralelo**: quem raciocina/executa é o OpenCode; a Eliane é
  interface + camada pessoal (voz, memória, histórico, personalidades).
- **Segredos**: só do usuário, cifrados via Keystore; nada embutido no APK.

## Timeline ao vivo (requisito do dono, 2026-12-25)

Modo **LOCAL é o padrão**: OpenCode embarcado responde; online é alternativa
sem perder a conversa. A interface **não** mostra só spinner: transmite em
streaming o que o OpenCode está fazendo, em cards expansíveis (detalhe
redigido sob toque), com cancelar e aprovar/negar permissão.

Host normaliza eventos reais do SDK 2.6.7 (`host/src/events.ts`, nomes lidos
em `@opencode/schema` event-manifest) para tipos estáveis:

| Evento OpenCode 2.6.7 | Tipo na timeline |
|---|---|
| session.execution.started/succeeded, session.status, session.step.* | status |
| session.text.delta/started/ended | text.delta/start/end |
| session.reasoning.delta/started/ended, session.compaction.delta | reasoning.* |
| session.tool.called, tool.input.* | tool.start/progress |
| session.tool.progress | tool.progress |
| session.tool.success / session.tool.failed | tool.end / tool.error |
| session.shell.started/ended, command.executed | command.start/end |
| file.edited, filesystem.changed | file.change |
| permission.asked / permission.replied | permission.request/replied |
| session.usage.updated | usage |
| session.idle / session.created | session.idle/created |
| session.execution.failed, session.step.failed | error |
| qualquer outro | outro (preservado, não filtrado) |

Cada atividade carrega `tipoOriginal`, timestamp, sessionID, resumo e detalhe
JSON redigido/truncado. Texto parcial acumula no balão "escrevendo".
Permissão: botões Aprovar/Negar → NDJSON `permission.reply` → host tenta
`permissions.reply` do SDK (API exata a confirmar na Fase 2/3; se ausente,
erro estruturado, nunca fingir). Host ausente/morto = aviso claro, zero
atividade inventada.
