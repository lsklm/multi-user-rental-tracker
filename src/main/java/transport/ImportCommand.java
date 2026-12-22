package transport;

import exceptions.BusinessException;
import exceptions.RepositoryException;
import service.ImportService;

import java.nio.file.Path;

import static transport.ConsoleUI.GREEN;
import static transport.ConsoleUI.RESET;

public class ImportCommand {
    private final ImportService importService;
    private final Path importPath;

    public ImportCommand(ImportService importService, Path importPath) {
        this.importService = importService;
        this.importPath = importPath;
    }

    public int run() throws BusinessException, RepositoryException {
        System.out.println(GREEN + "Initiating import from: " + importPath + RESET);

        importService.importDirectory(importPath);
        return 0;
    }
}
