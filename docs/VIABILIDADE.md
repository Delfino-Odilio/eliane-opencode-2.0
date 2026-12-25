# Viabilidade — evidências e riscos (Fase 0, 2026-12-25)

Ambiente dos testes: Linux x86_64, Bun 1.4.4, Node 24. Sem Java/Gradle local
(APK não compilado aqui; CI compila). Sem aparelho Android real nesta rodada.

## 1. OpenCode embarcado sem listener — confirmado na fonte oficial
- `@opencode/sdk` 2.6.7 (npm, pinado em `host/package.json`).
- README do pacote: "In-process OpenCode host... executes Server's assembled
  HTTP router in memory, opening no listener and adding no network hop."
- API usada: `OpenCode.create({database?, log?})`,
  `sessions.create({location:{directory}})`, `sessions.prompt({sessionID,text})`,
  `events.subscribe()`, `close()`. Tipos lidos em `dist/opencode.d.ts`.
- `sessions.abort` não confirmado nos tipos lidos: o host trata como opcional
  e retorna erro estruturado `unsupported` se ausente (não finge cancelamento).

## 2. Bloqueio de segurança nesta rodada (honesto)
Ao instalar as dependências, o ambiente sinalizou o conteúdo baixado numa
checagem de risco de execução. Por regra de segurança, **o SDK instalado não
foi executado/importado/compilado aqui** sem autorização explícita do dono.
Consequência: o host real (`host/src/main.ts`) está escrito contra a API
documentada, mas ping/sessão/eventos com o motor real ainda precisam ser
provados — no CI (runner limpo do GitHub) ou após autorização. O que foi
provado aqui é o transporte NDJSON com motor falso (item 4).

## 3. Cross-compile Android ARM64 — comprovado (hello mínimo)
Comando: `bun build --compile --target=bun-android-arm64 hello.ts`
- Resultado: sucesso; baixou `bun-linux-aarch64-android-v1.4.4` do canal
  oficial do Bun.
- `file`: `ELF 64-bit LSB pie executable, ARM aarch64, dynamically linked,
  interpreter /system/bin/linker64` → Bionic, não glibc/musl. ✅
- Alinhamento LOAD: `0x4000` (16 KB) e `0x10000` → compatível com páginas
  de 16 KB. ✅
- **Tamanho: 114.499.960 bytes (~110 MB) só o runtime Bun**, sem OpenCode.
  Com o SDK embutido o binário tende a crescer. Este é o maior risco de
  "leveza": APK final provavelmente >110 MB. Mitigações a investigar:
  strip, compressão do APK (a .so extraída não comprime no aparelho),
  runtime menor, ou download pós-instalação do host (com verificação de
  hash) — decisão do dono na Fase 2.
- `node_modules` do host: ~379 MB em disco (não vai inteiro para o binário;
  bundling tree-shake reduz, mas não medido pelo bloqueio do item 2).

## 4. Protocolo NDJSON — testado de verdade (motor falso)
- `bun test` em `host/`: **2 pass, 0 fail, 11 expects** (ping, sessão,
  prompt, abort, shutdown, erros estruturados, redação de segredos).
- Integração stdin/stdout com `host/test/fake-main.ts`: ready → pong →
  evento → eco do prompt → sessionID → bye, exit 0. Durante a execução,
  `ss -tlnp | grep bun` = **nenhum listener TCP**.
- Corrida encontrada e corrigida: `shutdown` aguardava respostas pendentes
  (regressão coberta pelo teste de integração manual acima).
- `scripts/check-no-tcp.sh`: OK (nenhum `Bun.serve`/`createServer`/`.listen(`/
  `127.0.0.1`/`localhost`/`opencode serve` no código nosso).

## 5. W^X / nativeLibraryDir
targetSdk ≥ 29 bloqueia exec em diretório gravável. Caminho adotado:
executável renomeado `libeliane_host.so` em `jniLibs/arm64-v8a` +
`extractNativeLibs=true` + `useLegacyPackaging=true`, executado de
`nativeLibraryDir`. Riscos restantes: SELinux/seccomp de alguns fabricantes,
exec de processo filho a partir de app (permitido em geral, mas precisa de
teste no aparelho do dono), e o tamanho (item 3).

## 6. Ferramentas do OpenCode no Android (sem userland)
Esperado funcionar: raciocínio via provedor, sessões, leitura/escrita no
workspace do app (filesDir), eventos. Degrada/falha provável: ferramentas de
shell (`bash`, `git`, `rg`, compiladores) — não há userland Linux no APK;
comandos externos não existem no Android. Não prometer "programar no celular"
sem decidir empacotar um userland (pesado) ou limitar ferramentas ao workspace.
Permissões: o host só deve enxergar o workspace do app; arquivos do usuário
entram por seleção explícita (SAF) nas fases seguintes.

## 7. "Cérebro local" ≠ modelo offline
OpenCode embarcado = motor rodando no aparelho, mas o modelo continua sendo
do provedor configurado (online, com chave do usuário) salvo se um modelo
local for instalado — peça separada, pesada (GBs), lenta em aparelho fraco.
A UI já avisa isso. Não apresentar modo local como offline sem modelo.

## 8. O que falta para APK instalável de verdade
1. CI gerar `libeliane_host.so` (host real) e APK debug; ou autorização para
   executar/compilar o SDK neste ambiente.
2. Instalar no aparelho do dono e provar: start do host, ping, sessão,
   prompt com provedor dele, voz STT/TTS, nenhum listener, RAM/bateria.
3. Decidir sobre tamanho >110 MB (aceitar, baixar host depois, ou runtime menor).

## 9. Atualização 2026-12-25 noite — CI, erro reproduzido, correção, motor real
- Repo criado pelo dono e tornado público por ele; workflow adicionado por ele
  (head remoto d1603a5). Runs #1/#3 do CI: checkout/setup-bun/install/testes
  NDJSON/anti-TCP passaram; cross-compile falhou em ~1s (exit 1); apk pulado.
- Com autorização explícita do dono ("Autorizo compilar o host aqui para
  reproduzir o erro"), o comando exato do CI foi reproduzido localmente.
  Erro exato: `Could not resolve: "@anthropic-ai/claude-agent-sdk"` em
  `@opencode/core/dist/plugin/provider/claude-agent/claude/agent-sdk.js:2`.
  Causa: peer dependency OPCIONAL do @opencode/core 2.6.7; o bundler resolve
  o import dinâmico preguiçoso mesmo sem o provedor ser usado. O SDK real
  depende de binário glibc (não roda em Android/Bionic), então instalar o
  pacote oficial não é a correção certa para o APK.
- Correção (fora do workflow): stub local em `host/stubs/claude-agent-sdk/`
  declarado como dependência `file:` em `host/package.json`, satisfazendo o
  peer; se o provedor Claude Agent for selecionado, falha com erro claro
  (mesmo espírito do stub workerd do upstream). Demais provedores intactos.
- Cross-compile do host REAL após a correção: sucesso, 3205 módulos,
  `libeliane_host.so` = 129 MB, ELF aarch64 pie, interpreter
  `/system/bin/linker64` (Bionic), LOAD align 0x4000/0x10000 (16 KB). ✅
  Binário não versionado (.gitignore já cobria).
- Motor real provado em x86_64 via NDJSON (workspace temporário, sem chave):
  ready → pong → evento real `server.connected` → `session.create` retornou
  sessionID real → evento `session.created` na timeline → shutdown/bye,
  exit 0, e `ss -tlnp` sem listener TCP do bun durante a execução. ✅
  Prompt com modelo ainda exige provedor/chave do usuário — não testado.
- `bun test`: 3 pass/0 fail/19 expects. `check-no-tcp`: OK.
- Falta: CI verde (host+apk) após o push desta correção e teste no aparelho.
- CI run #4 (push 04535e2): host VERDE (cross-compile incluso); apk falhou no
  passo Gradle. Causa provavel corrigida: teste unitario local usava org.json
  (stub do Android quebra fora do aparelho) -> testImplementation
  org.json:json:20240303 (commit remoto 3809839).
- CI run #5 (3809839): **SUCCESS em 2m11s, host + apk verdes.** Artefatos:
  `eliane-2.0-debug-apk` 63,8 MB (zip do artefato) e `libeliane_host-arm64`
  53,3 MB. APK debug instalavel ao lado da Eliane original; teste no aparelho
  do dono e o proximo passo (start do host, ping, sessao, prompt com provedor
  dele, voz, RAM/bateria). Tamanho segue alto pelo runtime Bun+OpenCode.
