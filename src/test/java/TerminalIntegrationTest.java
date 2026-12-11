import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises Java Console with a real pseudo-terminal (macOS and Linux script utility). */
@Timeout(45)
class TerminalIntegrationTest {
    @TempDir Path directory;

    @Test
    void registersAndExitsThroughRealTerminalWithoutEchoingPassword() throws Exception {
        Path database = directory.resolve("interactive.db");
        try (Terminal terminal = start("Main", database)) {
            terminal.answer("2) Register", "2");
            terminal.answer("Username:", "terminal-user");
            terminal.answer("Password:", "terminal-secret");
            terminal.answer("5) Exit", "5");
            String transcript = terminal.finish();
            assertFalse(transcript.contains("terminal-secret"));
            try (Connection connection = open(database); Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT username,password FROM users")) {
                assertTrue(result.next());
                assertEquals("terminal-user", result.getString("username"));
                assertTrue(org.mindrot.jbcrypt.BCrypt.checkpw("terminal-secret", result.getString("password")));
                assertFalse(result.next());
            }
            String log = Files.readString(directory.resolve("app.log"));
            assertTrue(log.contains("connection.opened"));
            assertTrue(log.contains("connection.closed"));
            assertFalse(log.contains("terminal-secret"));
        }
    }

    @Test
    void seedsFourHashedAccountsThroughRealTerminal() throws Exception {
        Path database = directory.resolve("seed.db");
        try (Terminal terminal = start("SeedSampleUsers", database)) {
            for (String user : List.of("liisa", "meelis", "marili", "siim")) {
                terminal.answer("Choose a password for " + user + ":", "sample-secret");
            }
            String transcript = terminal.finish();
            assertFalse(transcript.contains("sample-secret"));
            try (Connection connection = open(database); Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT username,password FROM users ORDER BY id")) {
                for (String user : List.of("liisa", "meelis", "marili", "siim")) {
                    assertTrue(result.next());
                    assertEquals(user, result.getString("username"));
                    assertTrue(org.mindrot.jbcrypt.BCrypt.checkpw("sample-secret", result.getString("password")));
                }
                assertFalse(result.next());
            }
        }
    }

    private static Connection open(Path database) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + database);
    }

    private Terminal start(String main, Path database) throws IOException {
        List<String> java = new ArrayList<>();
        java.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        // Child JVMs append their execution data to the same JaCoCo report as JUnit.
        ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
                .filter(arg -> arg.startsWith("-javaagent:") && arg.contains("jacoco"))
                .forEach(java::add);
        java.add("-Drental.log.path=" + directory.resolve("app.log"));
        java.add("-cp");
        java.add(System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")));
        java.add(main);
        java.add(database.toString());
        List<String> command = new ArrayList<>(List.of("script", "-q"));
        if (System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("mac")) {
            command.add("/dev/null");
            command.addAll(java);
        } else {
            command.addAll(List.of("-e", "-c", java.stream()
                    .map(value -> "'" + value.replace("'", "'\"'\"'") + "'")
                    .collect(Collectors.joining(" ")), "/dev/null"));
        }
        return new Terminal(new ProcessBuilder(command).redirectErrorStream(true).start());
    }

    private static final class Terminal implements AutoCloseable {
        private final Process process;
        private final StringBuffer output = new StringBuffer();
        private final Thread reader;
        private int cursor;

        Terminal(Process process) {
            this.process = process;
            reader = new Thread(() -> {
                try (Reader stream = new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8)) {
                    int value;
                    while ((value = stream.read()) != -1) output.append((char) value);
                } catch (IOException e) {
                    output.append("\nReader failed: ").append(e);
                }
            });
            reader.setDaemon(true);
            reader.start();
        }

        void answer(String prompt, String response) throws Exception {
            long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
            int position;
            while ((position = output.indexOf(prompt, cursor)) < 0) {
                if (!process.isAlive() || System.nanoTime() > deadline) {
                    fail("Terminal did not show " + prompt + ": " + output);
                }
                Thread.sleep(10);
            }
            cursor = position + prompt.length();
            process.getOutputStream().write((response + "\n").getBytes(StandardCharsets.UTF_8));
            process.getOutputStream().flush();
        }

        String finish() throws Exception {
            assertTrue(process.waitFor(15, TimeUnit.SECONDS), "Terminal process timed out");
            reader.join(1000);
            assertEquals(0, process.exitValue(), output.toString());
            return output.toString();
        }

        public void close() {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
        }
    }
}
