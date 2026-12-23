package transport;

import domain.ImportRejection;
import domain.ImportResult;
import exceptions.BusinessException;
import exceptions.RepositoryException;
import service.ImportService;

import java.nio.file.Path;

import static transport.ConsoleUI.*;

public class ImportCommand {
    private final ImportService importService;
    private final Path importPath;

    public ImportCommand(ImportService importService, Path importPath) {
        this.importService = importService;
        this.importPath = importPath;
    }

    public int run() throws BusinessException, RepositoryException {
        System.out.println(BOLD + GREEN + "Initiating import from: " + importPath + RESET + "\n");

        ImportResult result = importService.importDirectory(importPath);
        System.out.println(GREEN + "Inserted: " + result.inserted() + RESET);
        System.out.println(ORANGE + "Matched: " + result.matched() + RESET);
        System.out.println(RED + "Rejected: " + result.rejected() + RESET + "\n");

        for (ImportRejection rejection : result.rejections()) {
            System.out.println(RED + rejection.file().getFileName() + ":" + rejection.lineNumber() + " - " + rejection.reason() + RESET);
        }
        return 0;
    }
}
