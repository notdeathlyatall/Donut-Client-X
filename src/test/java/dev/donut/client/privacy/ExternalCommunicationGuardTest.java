package dev.donut.client.privacy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Privacy regression guard for the shipped mod sources.
 *
 * <p>Donut Client contains no telemetry, analytics, crash reporting, update checker, remote
 * configuration, webhook or Discord integration, and opens no HTTP or socket connection of its own.
 * Ordinary Minecraft authentication and multiplayer traffic belongs to vanilla code and is not
 * covered here: this test only scans the mod's own {@code src/main} and {@code src/client} sources,
 * so it cannot be satisfied by removing vanilla networking.
 *
 * <p>If a future change genuinely needs external communication, it must be reviewed and the token
 * added here deliberately, together with the disclosure required by PRIVACY_POLICY.md.
 */
class ExternalCommunicationGuardTest {
    /** Concrete API, SDK or endpoint identifiers that mean the mod itself talks to the network. */
    private static final Map<String, String> FORBIDDEN = forbidden();

    private static Map<String, String> forbidden() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("http://", "hard-coded external endpoint");
        values.put("https://", "hard-coded external endpoint");
        values.put("java.net.http", "JDK HTTP client");
        values.put("HttpClient", "HTTP client");
        values.put("HttpURLConnection", "HTTP connection");
        values.put("openConnection(", "URL connection");
        values.put("new URL(", "URL construction");
        values.put("ServerSocket", "listening socket");
        values.put("new Socket(", "socket client");
        values.put("WebSocket", "WebSocket client");
        values.put("DatagramSocket", "UDP socket");
        values.put("InetAddress", "DNS/host resolution");
        values.put("okhttp3", "OkHttp");
        values.put("retrofit2", "Retrofit");
        values.put("io.sentry", "Sentry crash reporting");
        values.put("sentry.io", "Sentry endpoint");
        values.put("DiscordRPC", "Discord Rich Presence");
        values.put("discord-rpc", "Discord Rich Presence");
        values.put("discord.com/api/webhooks", "Discord webhook");
        values.put("mixpanel", "analytics SDK");
        values.put("posthog", "analytics SDK");
        values.put("bugsnag", "crash reporting");
        values.put("firebase", "remote services SDK");
        values.put("crashlytics", "crash reporting");
        return Map.copyOf(values);
    }

    @Test
    void shippedSourcesOpenNoExternalConnection() throws IOException {
        Path sourceRoot = projectRoot().resolve("src");
        List<String> violations = new ArrayList<>();
        int scanned = 0;
        for (String tree : List.of("main", "client")) {
            Path directory = sourceRoot.resolve(tree);
            assertTrue(Files.isDirectory(directory), "Missing source tree: " + directory);
            try (Stream<Path> files = Files.walk(directory)) {
                for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    scanned++;
                    String source = Files.readString(file, StandardCharsets.UTF_8);
                    for (var entry : FORBIDDEN.entrySet()) {
                        int at = source.indexOf(entry.getKey());
                        if (at >= 0) violations.add(sourceRoot.relativize(file) + ":" + lineOf(source, at)
                                + " uses " + entry.getValue() + " ('" + entry.getKey() + "')");
                    }
                }
            }
        }
        assertTrue(scanned > 100, "Expected the full shipped source tree, but scanned only " + scanned + " files");
        assertTrue(violations.isEmpty(),
                "External communication code requires an explicit privacy review:\n" + String.join("\n", violations));
    }

    private static int lineOf(String source, int index) {
        int line = 1;
        for (int i = 0; i < index; i++) if (source.charAt(i) == '\n') line++;
        return line;
    }

    private static Path projectRoot() {
        Path candidate = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int depth = 0; depth < 6 && candidate != null; depth++, candidate = candidate.getParent())
            if (Files.isRegularFile(candidate.resolve("settings.gradle"))) return candidate;
        throw new IllegalStateException("Could not locate the Gradle project root from " + System.getProperty("user.dir"));
    }
}
