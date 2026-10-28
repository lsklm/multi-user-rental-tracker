package transport.pages;

public class ListAnItem extends Page {
    public ListAnItem(String name, String header) {
        super(name, header);
    }

    @Override
    public void show() {
        System.out.println(getHeader());
        System.out.println("Name: ");
        System.out.println("Description: ");
        System.out.println("Cost per day: ");
    }
}
