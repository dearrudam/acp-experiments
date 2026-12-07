# ACP Experiments

Laboratório da Lives UNIPDS para testar o **Agent Client Protocol (ACP)** entre Java e agentes de desenvolvimento. A aplicação negocia capacidades e executa experimentos por JSON-RPC sobre stdio. Codex e Devin usam os mesmos cenários e o mesmo cliente. LangChain4j, Quarkus e SDD4J ficam para uma etapa posterior.

## Preparar o laboratório

Instale JDK 25 e Maven 3.9 ou superior. Em um clone, execute:

```sh
mvn verify dependency:copy-dependencies -DincludeScope=runtime
```

A suíte usa JUnit 5.14.3 e agentes controlados. O SDK oficial, versão 0.83.0, fornece `acp-core`, o adaptador JSON `acp-json-jackson2` e, nos testes, `acp-test`. A execução abaixo usa o separador de classpath de Linux/macOS. Em Windows, use o separador `;`.

## Configurar Codex

Instale o adaptador com Node.js/npm e autentique o CLI no mesmo diretório de estado usado pelo adaptador. Para login com a conta ChatGPT:

```sh
npm install -g @agentclientprotocol/codex-acp@2.13.0
codex-acp --version
codex login
codex login status
java -cp 'target/classes:target/dependency/*' lab.acp.Experiments 01 config/codex.example.properties
```

O pacote inclui um Codex compatível. Se preferir execução via npm, copie a configuração para `config/codex.local.properties` e use `command=npx`, `arg.0=-y` e `arg.1=@agentclientprotocol/codex-acp@2.13.0`. Se usar `CODEX_HOME`, preserve o mesmo valor no login e inclua o nome em `passEnv`. O experimento 01 lista métodos anunciados e a autenticação propriamente dita é feita antes da execução, pelo CLI. Consulte [autenticação Codex](https://developers.openai.com/codex/auth/) e o [adaptador ACP](https://github.com/agentclientprotocol/codex-acp#authentication).

## Configurar Devin

Instale o Devin CLI pelo [guia oficial](https://docs.devin.ai/pt-BR/cli/getting-started/quickstart). Verifique a versão e autentique no terminal:

```sh
devin --version
devin auth login
devin auth status
java -cp 'target/classes:target/dependency/*' lab.acp.Experiments 01 config/devin.example.properties
java -cp 'target/classes:target/dependency/*' lab.acp.Experiments 07 config/devin.example.properties
```

O perfil executa `devin acp` em stdio. Consulte a [referência do comando](https://docs.devin.ai/pt-BR/cli/reference/commands#devin-acp).

## Executar os experimentos

Use o seguinte comando com o número e o perfil desejados. Execute 04 e 05 em um terminal interativo se o agente solicitar permissão.

```sh
java -cp 'target/classes:target/dependency/*' lab.acp.Experiments 02 config/codex.example.properties
```

| Nº | Experimento | O que observar |
|---|---|---|
| 01 | Inicialização | Versão, identificação, capacidades e métodos de autenticação |
| 02 | Sessões e prompts | Duas interações na mesma sessão e recuperação do código de teste |
| 03 | Eventos | Fragmentos de resposta, chamadas de ferramenta e atualizações |
| 04 | Permissões | Opções escolhidas pelo usuário em uma solicitação ACP |
| 05 | Workspace | Arquivo descartável e conteúdo verificado pelo Java |
| 06 | Ciclo de vida | Cancelamento, reconexão e carregamento ou retomada condicionados às capacidades |
| 07 | Interoperabilidade | Mesmo prompt executado com dois perfis em chamadas independentes |

Para adicionar um agente compatível com ACP stdio, copie um exemplo para um arquivo `config/*.local.properties`. Defina `command` com o executável (ou caminho absoluto) e use `arg.0`, `arg.1` etc. para os argumentos, sem shell. `passEnv` recebe nomes separados por vírgula e o SDK parte da sua lista mínima de variáveis. Credenciais ficam no login local ou no ambiente. `workspace` é resolvido a partir do diretório de execução do Java. Cada execução cria um subdiretório e o usa como diretório do subprocesso e da sessão. Preserve os subdiretórios que pretende inspecionar.

O agente continua sujeito à política e ao sandbox do próprio fornecedor. O cliente cancela solicitações sem decisão humana, permite aprovação única em 04 e 05 e omite payloads de ferramentas e stderr do agente da saída normal. O laboratório não anuncia callbacks de filesystem ou terminal. Os experimentos que usam ferramentas dependem dos recursos internos do agente e da política local. Preserve a configuração de menor privilégio compatível com o cenário e revise transcrições antes de compartilhá-las.

## Evidências e referências

- [Procedimentos e resultados por experimento](docs/experiments/README.md)
- [Matriz de viabilidade](docs/technical-feasibility.md)
- [Protocolo ACP](https://agentclientprotocol.com/) · [Schema e código do protocolo](https://github.com/agentclientprotocol/agent-client-protocol) · [Registry](https://github.com/agentclientprotocol/registry)
- [Java SDK](https://github.com/agentclientprotocol/java-sdk) · [SDK 0.83.0 no Maven Central](https://central.sonatype.com/artifact/com.agentclientprotocol/acp-core/0.83.0)
- [Java 25](https://docs.oracle.com/en/java/javase/25/) · [Maven](https://maven.apache.org/guides/) · [JUnit 5](https://junit.org/junit5/docs/current/user-guide/)
