package transport.pages;

import exceptions.BusinessException;
import exceptions.InfrastructureException;
import exceptions.RepositoryException;
import exceptions.UserNotFoundException;
import transport.ConsoleInput;

import java.util.Scanner;

import static transport.ConsoleUI.*;

public abstract class Page {
    private final String name;
    private String header;
    protected final ConsoleInput input;
    protected final Scanner scanner;

    public Page(String name, String header, ConsoleInput input, Scanner scanner) {
        this.name = name;
        this.header = header;
        this.input = input;
        this.scanner = scanner;
    }

    public String getName() {
        return name;
    }

    public String getHeader() {
        return "\n" + BOLD + GREEN + "=== " + header + " ===" + RESET;
    }

    public void setHeader(String header) {
        this.header = header;
    }

    public abstract void show() throws BusinessException, UserNotFoundException, RepositoryException, InfrastructureException;
}
