package model;

public class Barber {
    private final int id;
    private final String name;
    private final String specialty;

    public Barber(int id, String name, String specialty) {
        this.id = id;
        this.name = name;
        this.specialty = specialty;
    }

    public int getId() { return id; }
    public String getName() { return name; }

    // Shown in the drop-down list.
    @Override
    public String toString() {
        return name + " (" + specialty + ")";
    }
}
