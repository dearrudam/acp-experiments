package lab.acp;

import com.agentclientprotocol.sdk.agent.AcpAgent;
import com.agentclientprotocol.sdk.agent.transport.StdioAcpAgentTransport;
import com.agentclientprotocol.sdk.spec.AcpSchema.*;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

/** Scripted ACP subprocess for the workspace test. */
public class LocalStdioAgent {
    public static void main(String[] args) {
        var transport = new StdioAcpAgentTransport();
        var agent = AcpAgent.async(transport)
                .initializeHandler(request -> Mono.just(new InitializeResponse(1, new AgentCapabilities(), List.of())))
                .newSessionHandler(request -> Mono.just(new NewSessionResponse("stdio-session", null, null)))
                .promptHandler((request, context) -> {
                    try {
                        Files.writeString(Path.of("acp-observation.txt"), "ACP workspace OK",
                                StandardOpenOption.CREATE_NEW);
                    } catch (IOException error) {
                        return Mono.error(new UncheckedIOException(error));
                    }
                    return context.sendMessage("arquivo criado").thenReturn(new PromptResponse(StopReason.END_TURN));
                })
                .build();
        agent.start().subscribe();
        transport.awaitTermination().block();
    }
}
