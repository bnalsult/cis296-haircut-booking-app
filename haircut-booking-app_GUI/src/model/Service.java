package model;

public class Service {
    private final int id;
    private final String title;
    private final double price;

    public Service(int id, String title, double price) {
        this.id = id;
        this.title = title;
        this.price = price;
    }

    public int getId() { return id; }

    // Shown in the drop-down list.
    @Override
    public String toString() {
        return title + " - $" + String.format("%.2f", price);
    }
}
