package model;

public class Service {
    private int id;
    private String title;
    private int durationMinutes;
    private double price;

    public Service(int id, String title, int durationMinutes, double price) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Service title cannot be blank.");
        }
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("Duration must be greater than 0 minutes.");
        }
        if (price < 0) {
            throw new IllegalArgumentException("Price cannot be negative.");
        }
        this.id = id;
        this.title = title.trim();
        this.durationMinutes = durationMinutes;
        this.price = price;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Service title cannot be blank.");
        }
        this.title = title.trim();
    }

    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) {
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("Duration must be greater than 0 minutes.");
        }
        this.durationMinutes = durationMinutes;
    }

    public double getPrice() { return price; }
    public void setPrice(double price) {
        if (price < 0) {
            throw new IllegalArgumentException("Price cannot be negative.");
        }
        this.price = price;
    }

    @Override
    public String toString() {
        return title + " - $" + String.format("%.2f", price) + " (" + durationMinutes + " min)";
    }
}