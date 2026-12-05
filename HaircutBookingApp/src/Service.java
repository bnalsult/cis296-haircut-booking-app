package model;

public class Service {
    private int id;
    private String title;
    private int durationMinutes;
    private double price;

    public Service(int id, String title, int durationMinutes, double price) {
        this.id = id;
        this.title = title;
        this.durationMinutes = BlockPolicy.requireValidDuration(durationMinutes);
        this.price = price;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(int durationMinutes) {
        this.durationMinutes = BlockPolicy.requireValidDuration(durationMinutes);
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    @Override
    public String toString() {
        return title + " - $" + String.format("%.2f", price) + " (" + durationMinutes + " min)";
    }
}