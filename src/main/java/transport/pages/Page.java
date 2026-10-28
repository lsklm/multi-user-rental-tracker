package transport.pages;

import java.util.List;

public abstract class Page {
    private final String name;
    private String header;
    private List<String> menu = List.of();

    public Page(String name, String header) {
        this.name = name;
        this.header = header;
    }

    public String getName() {
        return name;
    }

    public String getHeader() {
        return "=== " + header + " ===";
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
