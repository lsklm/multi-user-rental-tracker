package infrastructure;

import domain.LogLine;
import exceptions.InfrastructureException;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class Logger {
    public static void writeLog(LogLine logLine) throws InfrastructureException {
        Path logFilePath = Path.of("data/logs.txt");
        Path parentFolder = logFilePath.getParent();
        try {
            Files.createDirectories(parentFolder);
        } catch (IOException e) {
            throw new InfrastructureException("Unable to create directory " + parentFolder, e);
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
}
