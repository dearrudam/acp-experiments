# Viabilidade técnica

Rodada de 7 de dezembro de 2026. JDK 25.0.1, Maven 3.9.16, ACP Java SDK 0.83.0 e protocolo ACP 1. `mvn verify` executou 11 casos, sem falhas. Os casos controlados usaram transportes do SDK em memória e via stdio, com um agente simulado como subprocesso Java no segundo caso. Os experimentos 01–07 também foram executados contra o Devin CLI 3000.16.16 autenticado.

| Funcionalidade | Experimento | Agente | Status e evidência | Limite ou próximo passo |
|---|---|---|---|---|
| SDK e serialização | 01–07 | Simulado | Artefatos publicados resolvidos e APIs compiladas | Revisar na atualização do SDK |
| Transporte e encerramento | 01–07 | Codex, Devin e simulado | Handshake via stdio real e teste com subprocesso; Devin executou os sete experimentos e `session/close` concluiu quando anunciado | Revisar na atualização dos agentes |
| Capacidades | 01 | Codex 2.13.0 | ACP 1; anunciou load, list, close, resume, fork e delete | Validar operações depois de autenticar |
| Capacidades | 01 | Devin CLI 3000.16.16 | ACP 1; anunciou load, list, close, delete, additionalDirectories, imageContent, embeddedContext, MCP HTTP e MCP SSE; não anunciou resume nem fork | Comparar novamente após atualização do CLI |
| Java → Codex | 01, 02 | Codex 2.13.0 | Handshake real concluído; `session/new` devolveu `Authentication required` (-32000) | Autenticar localmente e repetir 02–07 |
| Java → Devin | 01–07 | Devin CLI 3000.16.16 | Execuções reais autenticadas concluídas; handshake ACP 1 em todos os experimentos | Testar recusa/cancelamento de permissão e operações de escrita |
| Sessões e prompts | 02 | Simulado e Devin | Dois prompts com a mesma sessão; Devin respondeu `OK` e depois `UNIPDS-ACP-42` | Verificar continuidade semântica com o Codex autenticado |
| Eventos | 03, 04 | Simulado e Devin | Mensagem incremental chegou ao cliente por `session/update`; Devin enviou eventos de sessão, uso, pensamento e chamadas de ferramenta | Houve variabilidade: uma chamada `fd` falhou na primeira rodada; na repetição a busca direta completou |
| Permissões | 04 | Simulado e Devin | Respostas ACP de aprovação única, recusa e cancelamento observadas no simulado; com TTY preservado, o Devin emitiu `session/request_permission` para `fd`, a aprovação única retornou e a ferramenta completou | Pipeline como `java ... \| tee` torna `System.console()` nulo; testar recusa/cancelamento e outras ferramentas |
| Workspace | 05 | Simulado e Devin | Subprocesso criou o arquivo com conteúdo esperado; Devin criou `acp-observation.txt` e a verificação Java concluída | Repetir com sandbox explícito e comparar políticas de escrita |
| Filesystem e terminal mediados | 05 | — | Capacidades do cliente não anunciadas | Explorar handlers e isolamento em uma rodada própria |
| Cancelamento | 06 | Simulado e Devin | Notificação ACP e stop reason `cancelled`; no Devin o temporizador foi acionado e o turno cancelado | Comparar latência e comportamento com o Codex autenticado |
| Carregamento, retomada e close | 06 | Codex e Devin | Codex anunciou capacidades no handshake; Devin carregou a sessão por `loadSession`, respondeu `RECONNECT-42` e concluiu `close` | Validar Codex autenticado e o significado de `list/delete` no Devin |
| Interoperabilidade | 07 | Codex e Devin | Mesma implementação e perfis separados; com o prompt explícito, Devin respondeu `ACP interoperável` como `AgentMessageChunk` e terminou com `end_turn` | Executar com Codex autenticado; o prompt original ambíguo produzia JSON estruturado, indicando interpretação semântica e não falha de transporte |
| LangChain4j e SDD4J | — | — | Fora do escopo | Investigar em etapa posterior |

Repetições dos experimentos divergentes com `devin acp --process-model in-process` e workspace em `/tmp` não indicaram dependência do daemon compartilhado nem do fato de a execução ocorrer dentro de outra sessão Devin. O resultado de permissão mudou porque o pseudo-TTY foi preservado corretamente. No experimento 07, o prompt original e ambíguo produziu JSON estruturado em `AgentMessageChunk`; depois que o prompt passou a exigir explicitamente o texto puro `ACP interoperável`, o Devin respondeu exatamente esse texto, indicando que a divergência era de interpretação semântica do prompt, não de transporte ACP.

O primeiro lançamento do Codex falhou ao abrir o SQLite no diretório de estado padrão do executor. Um diretório `CODEX_HOME` novo, isolado e gravável permitiu negociar ACP. Esse diretório não tinha login, o que explica o retorno em `session/new`. O ambiente também exigiu proxy e a truststore do sistema para resolver os artefatos do Maven. Essas configurações ficaram no executor.
