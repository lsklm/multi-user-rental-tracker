import domain.LogLine;
import domain.Severity;
import infrastructure.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class ConfigurationEnvironmentTest {
    @TempDir
    Path directory;

    @Test
    void missingEnvironmentVariablesUseDefaultPaths() throws Exception {
        assertEquals("data/rental-tracker.db", run(null, null, null, null));
        assertLogAt("data/app.log");
    }

    @Test
    void blankEnvironmentVariablesUseDefaultPaths() throws Exception {
        assertEquals("data/rental-tracker.db", run(" \t", " \t", null, null));
        assertLogAt("data/app.log");
    }

    @Test
    void databaseEnvironmentVariableSelectsDatabasePath() throws Exception {
        assertEquals("configured.db", run("configured.db", null, null, null));
        assertLogAt("data/app.log");
    }

    @Test
    void databaseArgumentOverridesEnvironmentVariable() throws Exception {
        assertEquals("argument.db", run("environment.db", null, null, "argument.db"));
        assertLogAt("data/app.log");
    }

    @Test
    void logEnvironmentVariableSelectsLogDestination() throws Exception {
        run(null, "environment/app.log", null, null);
        assertLogAt("environment/app.log");
        assertFalse(Files.exists(directory.resolve("data/app.log")));
    }

    @Test
    void blankLogPropertyFallsBackToEnvironmentVariable() throws Exception {
        run(null, "environment/app.log", " \t", null);
        assertLogAt("environment/app.log");
        assertFalse(Files.exists(directory.resolve("data/app.log")));
    }

    @Test
    void logPropertyOverridesEnvironmentVariable() throws Exception {
        run(null, "environment/app.log", "property/app.log", null);
        assertLogAt("property/app.log");
        assertFalse(Files.exists(directory.resolve("environment/app.log")));
        assertFalse(Files.exists(directory.resolve("data/app.log")));
    }

    @Test
    void blankLogPropertyAndEnvironmentUseDefaultDestination() throws Exception {
        run(null, "", "", null);
        assertLogAt("data/app.log");
    }

    private void assertLogAt(String relativePath) throws Exception {
        List<String> entries = Files.readAllLines(directory.resolve(relativePath));
        assertEquals(1, entries.size());
        assertTrue(entries.getFirst().endsWith(" | INFO | configuration.test | test_id=1"));
    }

    // A child JVM lets each case set real environment variables without changing
    // the test runner's environment or using reflection into JDK internals.
    private String run(String databaseEnvironment, String logEnvironment,
                       String logProperty, String databaseArgument) throws Exception {
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
                .filter(arg -> arg.startsWith("-javaagent:") && arg.contains("jacoco"))
                .forEach(command::add);
        if (logProperty != null) command.add("-Drental.log.path=" + logProperty);
        command.add("-cp");
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        command.add(Arrays.stream(classpath.split(java.util.regex.Pattern.quote(File.pathSeparator)))
                .map(entry -> Path.of(entry).toAbsolutePath().toString())
                .collect(Collectors.joining(File.pathSeparator)));
        command.add(Probe.class.getName());
        if (databaseArgument != null) command.add(databaseArgument);

        Path output = directory.resolve("process-output.txt");
        ProcessBuilder builder = new ProcessBuilder(command)
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(output.toFile());
        builder.environment().remove("DATABASE_PATH");
        builder.environment().remove("LOG_PATH");
        if (databaseEnvironment != null) builder.environment().put("DATABASE_PATH", databaseEnvironment);
        if (logEnvironment != null) builder.environment().put("LOG_PATH", logEnvironment);
        Process process = builder.start();
        try {
            assertTrue(process.waitFor(15, TimeUnit.SECONDS), "Configuration probe timed out");
            String result = Files.readString(output).strip();
            assertEquals(0, process.exitValue(), result);
            return result;
        } finally {
            process.destroyForcibly();
        }
    }

    public static final class Probe {
        public static void main(String[] args) throws Exception {
            System.out.println(Main.resolveDatabasePath(args));
            Logger.writeLog(new LogLine(Severity.INFO, "configuration.test", "test_id=1"));
        }
    }
}
