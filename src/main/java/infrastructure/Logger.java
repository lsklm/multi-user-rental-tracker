package infrastructure;

import domain.LogLine;
import exceptions.InfrastructureException;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class Logger {
    private Logger() {
    }

    public static void writeAfterSave(LogLine logLine) {
        try {
            writeLog(logLine);
        } catch (InfrastructureException e) {
            System.err.println("Warning: the operation succeeded, but the application log could not be written.");
        }
    }

    public static void writeLog(LogLine logLine) throws InfrastructureException {
        String configuredPath = System.getProperty("rental.log.path");

        if (configuredPath == null || configuredPath.isBlank()) {
            configuredPath = System.getenv("LOG_PATH");
        }

        if (configuredPath == null || configuredPath.isBlank()) {
            configuredPath = "data/app.log";
        }
        Path logFilePath = Path.of(configuredPath);

        Path parentFolder = logFilePath.getParent();

        if (parentFolder != null) {
            try {
                Files.createDirectories(parentFolder);
            } catch (IOException e) {
                throw new InfrastructureException("Unable to create directory " + parentFolder, e);
            }
        }

        try (
                FileWriter fw = new FileWriter(logFilePath.toString(), true);
                BufferedWriter bw = new BufferedWriter(fw)
        ) {
            bw.write(logLine.toString());
            bw.newLine();
        } catch (IOException e) {
            throw new InfrastructureException("Unable to write to " + logFilePath, e);
        }
    }

    public static String field(String name, Object value) {
        String escaped = String.valueOf(value)
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("\t", "\\t");

        return name + "=" + escaped;
    }

    public static String exceptionContext(Throwable error) {
        StringBuilder context = new StringBuilder()
                .append(field("exception", error.getClass().getName()))
                .append(" ")
                .append(field("cause", error.getCause() == null
                        ? "none"
                        : error.getCause().getClass().getName()))
                .append(" ")
                .append(field("location", firstLocation(error)));

        Throwable[] suppressed = error.getSuppressed();

        for (int i = 0; i < suppressed.length; i++) {
            String prefix = "suppressed_" + i;

            context.append(" ")
                    .append(field(prefix + "_exception",
                            suppressed[i].getClass().getName()))
                    .append(" ")
                    .append(field(prefix + "_location",
                            firstLocation(suppressed[i])));
        }

        return context.toString();
    }

    private static String firstLocation(Throwable error) {
        StackTraceElement[] trace = error.getStackTrace();
        return trace.length == 0 ? "unknown" : trace[0].toString();
    }
}
