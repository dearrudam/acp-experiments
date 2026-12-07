# Viabilidade técnica

Rodada de 7 de dezembro de 2026. JDK 25.0.1, Maven 3.9.11, ACP Java SDK 0.83.0 e protocolo ACP 1. `mvn verify` executou 11 casos, sem falhas. Os casos controlados usaram transportes do SDK em memória e via stdio, com um agente simulado como subprocesso Java no segundo caso.

| Funcionalidade | Experimento | Agente | Status e evidência | Limite ou próximo passo |
|---|---|---|---|---|
| SDK e serialização | 01–07 | Simulado | Artefatos publicados resolvidos e APIs compiladas | Revisar na atualização do SDK |
| Transporte e encerramento | 01, 05 | Codex e simulado | Handshake via stdio real e teste com subprocesso; cliente retornou ao fechar | Validar Devin |
| Capacidades | 01 | Codex 2.13.0 | ACP 1; anunciou load, list, close, resume, fork e delete | Validar operações depois de autenticar |
| Java → Codex | 01, 02 | Codex 2.13.0 | Handshake real concluído; `session/new` devolveu `Authentication required` (-32000) | Autenticar localmente e repetir 02–07 |
| Java → Devin | 01–07 | Devin | Comando documentado; execução pendente | Usar o CLI autenticado localmente e registrar versão |
| Sessões e prompts | 02 | Simulado | Dois prompts com a mesma sessão | Verificar continuidade semântica com ambos os agentes reais |
| Eventos | 03, 04 | Simulado | Mensagem incremental chegou ao cliente por `session/update` | Comparar chamadas de ferramenta dos agentes reais |
| Permissões | 04 | Simulado | Respostas ACP de aprovação única, recusa e cancelamento observadas | Verificar uma solicitação real em TTY |
| Workspace | 05 | Simulado | Subprocesso criou o arquivo com conteúdo esperado; verificação Java concluída | Verificar escrita com sandbox e credenciais do agente real |
| Filesystem e terminal mediados | 05 | — | Capacidades do cliente não anunciadas | Explorar handlers e isolamento em uma rodada própria |
| Cancelamento | 06 | Simulado | Notificação ACP e stop reason `cancelled` | Ajustar temporizador na execução real conforme a latência |
| Carregamento, retomada e close | 06 | Codex | Capacidades anunciadas no handshake | Validar comportamento e persistência após reiniciar o processo |
| Interoperabilidade | 07 | Codex e Devin | Mesma implementação e perfis separados; evidência real parcial | Executar o mesmo prompt em ambos com autenticação |
| LangChain4j e SDD4J | — | — | Fora do escopo | Investigar em etapa posterior |

O primeiro lançamento do Codex falhou ao abrir o SQLite no diretório de estado padrão do executor. Um diretório `CODEX_HOME` novo, isolado e gravável permitiu negociar ACP. Esse diretório não tinha login, o que explica o retorno em `session/new`. O ambiente também exigiu proxy e a truststore do sistema para resolver os artefatos do Maven. Essas configurações ficaram no executor.
