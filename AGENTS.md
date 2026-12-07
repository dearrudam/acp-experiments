# ACP Experiments

Laboratório da Lives UNIPDS sobre ACP com Java. Explore comunicação bidirecional, capacidades, sessões, eventos, permissões, responsabilidades do cliente e interoperabilidade. A futura live abordará LangChain4j e SDD4J. Mantenha o escopo atual no protocolo.

- Use as APIs públicas do SDK; mantenha um módulo Maven e um cliente compartilhado. Selecione agentes por configuração e respeite as capacidades anunciadas.
- Mantenha execução individual para cada experimento. Registre objetivo, hipótese, pré-requisitos, procedimento, resultado esperado, resultado observado, evidências, limites e próximos passos.
- Rode `mvn verify` com Java 25. Os testes regulares usam agentes simulados e dispensam credenciais. Documente separadamente evidência documental, simulação e integração com cada agente real em [viabilidade](docs/technical-feasibility.md).
- Use workspaces descartáveis, controle permissões explicitamente e encerre os subprocessos via SDK. Preserve a separação do terminal humano e do canal stdio. Evite credenciais em configurações, históricos e logs. Revise o diff antes de publicar.
- Ao evoluir, mantenha a execução reproduzível após clone, fixe versões, confira o código-fonte oficial e atualize o README e a matriz junto às mudanças.

Fontes oficiais: [ACP](https://agentclientprotocol.com/) · [Java SDK](https://github.com/agentclientprotocol/java-sdk) · [Codex ACP](https://github.com/agentclientprotocol/codex-acp) · [Devin CLI](https://docs.devin.ai/pt-BR/cli/reference/commands#devin-acp).
