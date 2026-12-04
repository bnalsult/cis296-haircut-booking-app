package model;

public class Barber {
    private int id;
    private String name;
    private String specialty;
    private boolean favorite;

    public Barber(int id, String name, String specialty) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Barber name cannot be blank.");
        }
        if (specialty == null || specialty.trim().isEmpty()) {
            throw new IllegalArgumentException("Specialty cannot be blank.");
        }
        this.id = id;
        this.name = name.trim();
        this.specialty = specialty.trim();
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Barber name cannot be blank.");
        }
        this.name = name.trim();
    }

    public String getSpecialty() { return specialty; }
    public void setSpecialty(String specialty) {
        if (specialty == null || specialty.trim().isEmpty()) {
            throw new IllegalArgumentException("Specialty cannot be blank.");
        }
        this.specialty = specialty.trim();
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    @Override
    public String toString() {
        return (favorite ? "\u2605 " : "") + name + " (" + specialty + ")";
    }
}