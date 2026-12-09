package model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Appointment {
    private final int id;
    private final String barberName;
    private final String serviceTitle;
    private final LocalDateTime time;

    public Appointment(int id, String barberName, String serviceTitle, LocalDateTime time) {
        this.id = id;
        this.barberName = barberName;
        this.serviceTitle = serviceTitle;
        this.time = time;
    }

    public int getId() { return id; }

    // Shown in the appointments list.
    @Override
    public String toString() {
        return time.format(DateTimeFormatter.ofPattern("EEE, MMM d 'at' h:mm a"))
                + "  |  " + serviceTitle + " with " + barberName;
    }
}
