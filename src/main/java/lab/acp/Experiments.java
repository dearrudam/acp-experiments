package lab.acp;

import com.agentclientprotocol.sdk.client.AcpClient;
import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.client.CancellationSignal;
import com.agentclientprotocol.sdk.client.transport.StdioAcpClientTransport;
import com.agentclientprotocol.sdk.spec.AcpClientTransport;
import com.agentclientprotocol.sdk.spec.AcpSchema.*;

import java.io.Console;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

public final class Experiments {
    private static final String FILE_NAME = "acp-observation.txt";
    private static final String FILE_CONTENT = "ACP workspace OK";

    private Experiments() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2 || !Set.of("01", "02", "03", "04", "05", "06", "07").contains(args[0])) {
            System.err.println("Uso: lab.acp.Experiments <01|02|03|04|05|06|07> <arquivo.properties>");
            System.exit(2);
        }

        var configuration = AgentConfig.load(Path.of(args[1]));
        String experiment = args[0];
        Path workspace = Files.createTempDirectory(
                Files.createDirectories(configuration.workspaceRoot()).toRealPath(), "acp-");
        System.out.println("Workspace: " + workspace);

        String reconnectSession = null;
        try (var client = connect(configuration, workspace, experiment.equals("04") || experiment.equals("05"))) {
            initialize(client, System.out);
            if (!experiment.equals("01")) {
                reconnectSession = run(experiment, configuration, client, workspace);
            }
        }
        if (reconnectSession != null) {
            reconnect(configuration, workspace, reconnectSession);
        }
    }

    private static AcpSyncClient connect(AgentConfig config, Path workspace, boolean askForPermission) {
        var transport = new StdioAcpClientTransport(config.agent()) {
            @Override
            protected ProcessBuilder getProcessBuilder() {
                return super.getProcessBuilder().directory(workspace.toFile());
            }
        };
        // Agent stderr can contain environment details. Keep it out of the transcript.
        transport.setStdErrorHandler(line -> {});
        Console console = askForPermission ? System.console() : null;
        Function<RequestPermissionRequest, String> answer = request -> {
            if (console == null) {
                return null;
            }
            console.printf("%nPermissão solicitada: %s%n", printable(request.toolCall().title()));
            for (int i = 0; i < request.options().size(); i++) {
                var option = request.options().get(i);
                console.printf("%d. %s [%s]%n", i + 1, printable(option.name()), option.kind().value());
            }
            return console.readLine("Escolha um número ou Enter para cancelar: ");
        };
        return client(transport, config.requestTimeout(), config.promptTimeout(), answer, System.out);
    }

    static AcpSyncClient client(AcpClientTransport transport, Duration requestTimeout, Duration promptTimeout,
                                Function<RequestPermissionRequest, String> answer, PrintStream output) {
        return AcpClient.sync(transport)
                .requestTimeout(requestTimeout)
                .promptTimeout(promptTimeout)
                .sessionUpdateHandler(notification -> showUpdate(notification, output))
                .requestPermissionHandler(request -> permission(request, answer.apply(request)))
                .build();
    }

    private static void initialize(AcpSyncClient client, PrintStream output) {
        var initialized = client.initialize();
        output.println("Protocolo ACP: " + initialized.protocolVersion());
        var agent = initialized.agentInfo();
        if (agent != null) {
            output.printf("Agente: %s %s%n", printable(agent.name()), printable(agent.version()));
        }
        output.println("Capacidades: " + client.getAgentCapabilities());
        if (initialized.authMethods() != null) {
            output.println("Métodos de autenticação: " + initialized.authMethods().stream()
                    .map(method -> printable(method.id())).toList());
        }
    }

    private static String run(String experiment, AgentConfig config, AcpSyncClient client, Path workspace)
            throws IOException {
        String session = client.newSession(new NewSessionRequest(workspace.toString())).sessionId();
        boolean restart = false;
        try {
            switch (experiment) {
                case "02" -> {
                    prompt(client, session, "Memorize o código UNIPDS-ACP-42. Responda apenas OK.");
                    prompt(client, session, "Qual código pedi que você memorizasse? Responda apenas com o código.");
                }
                case "03" -> prompt(client, session,
                        "Liste os arquivos do workspace atual usando uma ferramenta de leitura, se disponível. "
                                + "Depois responda em uma frase. Não altere arquivos.");
                case "04" -> prompt(client, session,
                        "Se sua política exigir confirmação, solicite aprovação antes de listar os arquivos "
                                + "do workspace atual. Faça somente a listagem. Não altere arquivos.");
                case "05" -> {
                    prompt(client, session, "Crie apenas o arquivo " + FILE_NAME
                            + " no workspace atual, com exatamente o texto " + FILE_CONTENT + ".");
                    verifyFile(workspace);
                }
                case "06" -> {
                    lifecycle(config, client, session);
                    var caps = client.getAgentCapabilities();
                    restart = caps.supportsLoadSession() || caps.supportsResumeSession();
                }
                case "07" -> prompt(client, session, "Responda com o texto puro \"ACP interoperável\". Não execute ferramentas.");
                default -> throw new IllegalArgumentException("Experimento inválido: " + experiment);
            }
        } finally {
            if (!restart) {
                closeSession(client, session);
            }
        }
        return restart ? session : null;
    }

    private static void closeSession(AcpSyncClient client, String session) {
        if (client.getAgentCapabilities().supportsCloseSession()) {
            client.closeSession(new CloseSessionRequest(session));
            System.out.println("session/close concluído");
        }
    }

    private static void lifecycle(AgentConfig config, AcpSyncClient client, String session) {
        prompt(client, session, "Memorize o código RECONNECT-42 e responda apenas OK.");
        var stop = new CancellationSignal();
        var timer = Executors.newSingleThreadScheduledExecutor();
        try {
            timer.schedule(stop::cancel, config.cancelAfterMillis(), TimeUnit.MILLISECONDS);
            var request = request(session, "Escreva cinquenta linhas numeradas sobre o ACP. Não execute ferramentas.");
            System.out.println("Stop reason: " + client.prompt(request, stop).stopReason());
            System.out.println("Temporizador acionado: " + stop.isCancelled());
        } finally {
            timer.shutdownNow();
        }

        var caps = client.getAgentCapabilities();
        if (!caps.supportsLoadSession() && !caps.supportsResumeSession()) {
            System.out.println("O agente não anunciou load nem resume.");
        }
    }

    private static void reconnect(AgentConfig config, Path workspace, String session) {
        try (var client = connect(config, workspace, false)) {
            initialize(client, System.out);
            var capabilities = client.getAgentCapabilities();
            if (capabilities.supportsLoadSession()) {
                client.loadSession(new LoadSessionRequest(session, workspace.toString(), List.of()));
            } else if (capabilities.supportsResumeSession()) {
                client.resumeSession(new ResumeSessionRequest(session, workspace.toString(), List.of()));
            } else {
                System.out.println("A nova conexão não anunciou load nem resume.");
                return;
            }
            try {
                prompt(client, session, "Qual código pedi que memorizasse? Responda apenas com o código.");
            } finally {
                closeSession(client, session);
            }
        }
    }

    private static void prompt(AcpSyncClient client, String session, String text) {
        System.out.println("\nStop reason: " + client.prompt(request(session, text)).stopReason());
    }

    private static PromptRequest request(String session, String text) {
        return new PromptRequest(session, List.of(new TextContent(text)));
    }

    private static void verifyFile(Path workspace) throws IOException {
        Path file = workspace.resolve(FILE_NAME);
        if (!workspace.toRealPath().equals(workspace)
                || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalStateException("Arquivo esperado ausente ou conteúdo divergente: " + file);
        }
        try (var data = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            var bytes = data.readNBytes(129);
            var content = new String(bytes, StandardCharsets.UTF_8);
            if (bytes.length > 128 || !FILE_CONTENT.equals(content.stripTrailing())) {
                throw new IllegalStateException("Conteúdo divergente: " + file);
            }
        }
        System.out.println("Arquivo confirmado: " + file);
    }

    static RequestPermissionResponse permission(RequestPermissionRequest request, String answer) {
        if (answer != null && answer.strip().matches("[1-9][0-9]{0,8}")) {
            int index = Integer.parseInt(answer.strip()) - 1;
            if (index < request.options().size()) {
                var option = request.options().get(index);
                // Restrict this experiment to a single grant or a rejection.
                String kind = option.kind().value();
                if (kind.equals("allow_once") || kind.equals("reject_once") || kind.equals("reject_always")) {
                    return new RequestPermissionResponse(new PermissionSelected(option.optionId()));
                }
            }
        }
        return new RequestPermissionResponse(new PermissionCancelled());
    }

    private static void showUpdate(SessionNotification notification, PrintStream output) {
        switch (notification.update()) {
            case AgentMessageChunk chunk when chunk.content() instanceof TextContent text ->
                    output.printf("%nAgentMessageChunk: %s%n", printable(text.text()));
            case ToolCall call -> output.printf("%nTool call %s: %s%n",
                    printable(call.toolCallId()), printable(call.title()));
            case ToolCallUpdateNotification update -> output.printf("%nTool update %s: %s%n",
                    printable(update.toolCallId()), update.status());
            default -> output.printf("%nEvento: %s%n", notification.update().getClass().getSimpleName());
        }
    }

    private static String printable(String text) {
        return text == null ? "" : text.replaceAll("[\\p{Cc}\\p{Cf}&&[^\\n\\t]]", "");
    }
}
