package transport.pages;

import transport.ConsoleInput;

import java.util.List;
import java.util.Scanner;

public abstract class Page {
    private final String name;
    private String header;
    protected final ConsoleInput input;
    protected final Scanner scanner;
    private List<String> menu = List.of();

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
        return "\n=== " + header + " ===";
    }

    public void setHeader(String header) {
        this.header = header;
    }

    public List<String> getMenu() {
        return menu;
    }

    public void setMenu(List<String> menu) {
        this.menu = menu;
    }

    public abstract void show();
}
