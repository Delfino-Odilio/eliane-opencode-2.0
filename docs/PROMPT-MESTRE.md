# Prompt mestre — Eliane 2.0 + OpenCode (resumo fiel)

Fonte: especificação entregue pelo dono em 2026-12-25. Resumo das regras;
o texto integral fica com o dono.

Objetivo: app Android independente, leve, com OpenCode como motor real de
inteligência/execução e a Eliane como interface + camada pessoal. Repositório
novo e separado; original intocado; APK instalável ao lado do original.

Regras inegociáveis:
1. Repositório original da Eliane não pode ser alterado.
2. Eliane 2.0 é projeto independente.
3. OpenCode é o motor real da aplicação.
4. Não criar IA paralela para simular o OpenCode.
5. Não utilizar localhost ou servidor TCP (nem `opencode serve`).
6. Não exigir Termux.
7. Não exigir instalação manual de dependências pelo usuário.
8. Preservar integralmente o chat de voz.
9. Preservar a velocidade atual das respostas como referência.
10. Preservar alternância cérebro local/online sem perder a conversa.
11. Não perder histórico/memória em atualizações.
12. Não expor credenciais no APK (Keystore; nada em texto puro).
13. Não declarar funcionalidades prontas sem testes.
14. Priorizar Android ARM64.
15. Documentar limitações técnicas reais.

Funcionalidades alvo: chat texto/voz, histórico inteligente, memória
persistente pesquisável com controle do usuário, análise de arquivos,
personalidades configuráveis, backup export/import, notificações/lembretes,
plugins com permissões, atualização via GitHub Releases com integridade,
temas claro/escuro, acessibilidade, desempenho em aparelho fraco.
