package lab.acp;

import com.agentclientprotocol.sdk.agent.AcpAgent;
import com.agentclientprotocol.sdk.agent.transport.InMemoryTransportPair;
import com.agentclientprotocol.sdk.client.CancellationSignal;
import com.agentclientprotocol.sdk.spec.AcpSchema.*;
import com.agentclientprotocol.sdk.test.MockAcpAgent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import reactor.core.publisher.Mono;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.Properties;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExperimentsTest {
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    @TempDir
    Path workspace;

    @Test
    void negotiatesCapabilitiesAndReusesSessionAcrossPrompts() {
        var pair = InMemoryTransportPair.create();
        var mock = MockAcpAgent.createDefault(pair.agentTransport());
        mock.start();

        try (var client = Experiments.client(pair.clientTransport(), TIMEOUT, TIMEOUT,
                request -> null, System.out)) {
            assertEquals(1, client.initialize().protocolVersion());
            assertFalse(client.getAgentCapabilities().supportsLoadSession());
            var session = client.newSession(new NewSessionRequest(workspace.toString())).sessionId();
            client.prompt(request(session, "primeiro"));
            client.prompt(request(session, "segundo"));
            assertEquals(List.of(session, session), mock.getReceivedPrompts().stream()
                    .map(PromptRequest::sessionId).toList());
            assertTrue(client.closeGracefully());
        } finally {
            mock.closeGracefully();
            pair.closeGracefully().block(TIMEOUT);
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"1", "2", "3", "9", "x"})
    void returnsPermissionDecisionOverAcp(String answer) {
        var pair = InMemoryTransportPair.create();
        var result = new java.util.concurrent.atomic.AtomicReference<RequestPermissionResponse>();
        var agentRef = new java.util.concurrent.atomic.AtomicReference<
                com.agentclientprotocol.sdk.agent.AcpAsyncAgent>();
        var agent = AcpAgent.async(pair.agentTransport())
                .initializeHandler(request -> Mono.just(new InitializeResponse(1, new AgentCapabilities(), List.of())))
                .newSessionHandler(request -> Mono.just(new NewSessionResponse("permission", null, null)))
                .promptHandler((request, context) -> agentRef.get().requestPermission(permissionRequest())
                        .doOnNext(result::set)
                        .then(context.sendMessage("decisão recebida"))
                        .thenReturn(new PromptResponse(StopReason.END_TURN)))
                .build();
        agentRef.set(agent);
        agent.start().subscribe();

        var transcript = new ByteArrayOutputStream();
        try (var client = Experiments.client(pair.clientTransport(), TIMEOUT, TIMEOUT,
                request -> answer, new PrintStream(transcript, true, java.nio.charset.StandardCharsets.UTF_8))) {
            client.initialize();
            var session = client.newSession(new NewSessionRequest(workspace.toString())).sessionId();
            assertEquals(StopReason.END_TURN, client.prompt(request(session, "listar")).stopReason());
            assertTrue(transcript.toString(java.nio.charset.StandardCharsets.UTF_8).contains("decisão recebida"));
            var expected = switch (answer) {
                case "1" -> new PermissionSelected("allow");
                case "2" -> new PermissionSelected("reject");
                case null, default -> new PermissionCancelled();
            };
            assertEquals(expected, result.get().outcome());
        } finally {
            pair.closeGracefully().block(TIMEOUT);
        }
    }

    @Test
    void sendsCancellationAndReceivesCancelledStopReason() {
        var pair = InMemoryTransportPair.create();
        var agent = AcpAgent.async(pair.agentTransport())
                .initializeHandler(request -> Mono.just(new InitializeResponse(1, new AgentCapabilities(), List.of())))
                .newSessionHandler(request -> Mono.just(new NewSessionResponse("cancel", null, null)))
                .promptHandler((request, context) ->
                        context.whenCancelled().thenReturn(new PromptResponse(StopReason.CANCELLED)))
                .build();
        agent.start().subscribe();
        try (var client = Experiments.client(pair.clientTransport(), TIMEOUT, TIMEOUT, request -> null, System.out)) {
            client.initialize();
            var session = client.newSession(new NewSessionRequest(workspace.toString())).sessionId();
            var stop = new CancellationSignal();
            stop.cancel();
            assertEquals(StopReason.CANCELLED, client.prompt(request(session, "aguarde"), stop).stopReason());
        } finally {
            pair.closeGracefully().block(TIMEOUT);
        }
    }

    @Test
    void runsWorkspaceExperimentAgainstStdioSubprocess() throws Exception {
        var properties = new Properties();
        properties.setProperty("command", Path.of(System.getProperty("java.home"), "bin", "java").toString());
        properties.setProperty("arg.0", "-cp");
        properties.setProperty("arg.1", System.getProperty("surefire.test.class.path"));
        properties.setProperty("arg.2", LocalStdioAgent.class.getName());
        properties.setProperty("workspace", workspace.resolve("runs").toString());
        properties.setProperty("requestTimeoutSeconds", "5");
        var profile = workspace.resolve("agent.properties");
        try (var writer = Files.newBufferedWriter(profile)) {
            properties.store(writer, null);
        }

        Experiments.main(new String[]{"05", profile.toString()});

        try (var runs = Files.list(workspace.resolve("runs"))) {
            var run = runs.findFirst().orElseThrow();
            assertEquals("ACP workspace OK", Files.readString(run.resolve("acp-observation.txt")));
        }
    }

    @Test
    void reportsMissingSubprocess() {
        var transport = new com.agentclientprotocol.sdk.client.transport.StdioAcpClientTransport(
                com.agentclientprotocol.sdk.client.transport.AgentParameters
                        .builder(workspace.resolve("missing-agent").toString()).build());
        assertThrows(RuntimeException.class, () -> {
            try (var client = Experiments.client(transport, TIMEOUT, TIMEOUT, request -> null, System.out)) {
                client.initialize();
            }
        });
    }

    private static PromptRequest request(String session, String text) {
        return new PromptRequest(session, List.of(new TextContent(text)));
    }

    private static RequestPermissionRequest permissionRequest() {
        var tool = new ToolCallUpdate("tool-1", "List files", ToolKind.READ, ToolCallStatus.PENDING);
        return new RequestPermissionRequest("permission", tool, List.of(
                new PermissionOption("allow", "Allow", PermissionOptionKind.ALLOW_ONCE),
                new PermissionOption("reject", "Reject", PermissionOptionKind.REJECT_ONCE),
                new PermissionOption("always", "Always allow", PermissionOptionKind.ALLOW_ALWAYS)));
    }
}
