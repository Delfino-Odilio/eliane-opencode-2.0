# Plano de implementação e critérios de aceite

## Fase 0 — Viabilidade ✅ (esta rodada, com ressalvas em VIABILIDADE.md)
- [x] SDK oficial em memória confirmado na doc/README 2.6.7
- [x] Cross-compile Android ARM64/Bionic comprovado (hello mínimo)
- [ ] Host real compilado p/ Android + rodando em aparelho (CI + teste físico)

## Fase 1 — Fundação ✅ (esta rodada)
- [x] Projeto novo, git local, README, LICENSE, docs, CI
- [x] Host NDJSON + testes de protocolo + trava anti-TCP
- [x] Esqueleto Android Compose instalável ao lado da original
- [ ] APK debug gerado no CI e instalado em aparelho real

## Fase 2 — OpenCode de verdade no aparelho
Aceite: APK com `libeliane_host.so`; ping responde no aparelho; sessão criada;
prompt real com provedor do usuário; eventos chegando; nenhum listener
(`ss`/verificação no aparelho); morte/timeout tratados.

## Fase 3 — Chat e voz (LOCAL padrao + timeline ao vivo)
Ja no esqueleto Fase 1: modo local padrao, timeline de atividades em
streaming (status, texto parcial, raciocinio, ferramentas, arquivos,
comandos, permissao aprovar/negar, usage, cancelar) via eventos reais
normalizados (ver ARQUITETURA.md).
Aceite Fase 3: STT→prompt→TTS pt-BR no modo local, interrupcao, conversa
continua, latencia medida antes/depois, regressao de voz, erro de microfone,
timeline conferida contra sessao real no aparelho (nenhum passo essencial
ausente, permissao respondendo de verdade).

## Fase 4 — Local/Online
Aceite: alternar sem perder conversa; provedor/modelo configuráveis com chave
no Keystore; deixar explícito o que é offline de verdade (modelo local) vs
OpenCode embarcado com provedor online.

## Fase 5 — Pessoal
Histórico completo (Room: buscar/renomear/fixar/excluir), memória pesquisável
com controle do usuário, personalidades, arquivos (PDF/TXT/DOCX/XLSX/CSV/
imagem/código), backup export/import, lembretes/notificações.

## Fase 6 — Avançado
Plugins com permissões, atualização via GitHub Releases com verificação de
integridade (sem promessa de instalação silenciosa), temas.

## Fase 7 — Segurança e lançamento
Auditoria (APK sem credenciais, permissões, logs), teste em aparelho fraco,
métricas (start/RAM/latência), release assinada.

## Testes obrigatórios (resumo do prompt mestre)
Arquitetura (sem TCP/localhost, ARM64), voz, dados (histórico/backup),
segurança (credenciais/permissões/integridade), desempenho. Nada é marcado
como aprovado sem execução real.
