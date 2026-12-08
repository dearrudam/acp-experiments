package lab.acp;

import com.agentclientprotocol.sdk.client.transport.AgentParameters;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Properties;

record AgentConfig(AgentParameters agent, Path workspaceRoot, Duration requestTimeout,
                   Duration promptTimeout, long cancelAfterMillis) {

    static AgentConfig load(Path path) throws IOException {
        var values = new Properties();
        try (var reader = Files.newBufferedReader(path)) {
            values.load(reader);
        }

        String command = values.getProperty("command", "").strip();
        if (command.isEmpty()) {
            throw new IllegalArgumentException("command é obrigatório");
        }

        var arguments = new ArrayList<String>();
        for (int i = 0; values.containsKey("arg." + i); i++) {
            arguments.add(values.getProperty("arg." + i));
        }

        var agent = AgentParameters.builder(command).args(arguments).inheritEnvironment(false);
        for (String name : values.getProperty("passEnv", "").split(",")) {
            String key = name.strip();
            String value = System.getenv(key);
            if (value != null) {
                agent.addEnvVar(key, value);
            }
        }

        var workspace = Path.of(values.getProperty("workspace", "workspaces")).toAbsolutePath();
        var requestTimeout = Duration.ofSeconds(positive(values, "requestTimeoutSeconds", "45"));
        var promptTimeout = Duration.ofSeconds(positive(values, "promptTimeoutSeconds", "120"));
        long cancelDelay = positive(values, "cancelAfterMillis", "1500");
        if (cancelDelay >= promptTimeout.toMillis()) {
            throw new IllegalArgumentException("cancelAfterMillis precisa ser menor que o timeout de prompt");
        }
        return new AgentConfig(agent.build(), workspace, requestTimeout, promptTimeout, cancelDelay);
    }

    private static long positive(Properties properties, String key, String fallback) {
        long value = Long.parseLong(properties.getProperty(key, fallback));
        if (value <= 0) {
            throw new IllegalArgumentException(key + " precisa ser positivo");
        }
        return value;
    }
}
