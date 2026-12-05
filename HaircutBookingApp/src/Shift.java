package model;

import java.time.LocalDateTime;

/** A period a barber is working. Customers can only book inside a shift. */
public record Shift(int id, int barberId, LocalDateTime start, LocalDateTime end) {

    public TimeSlot asSlot() {
        return new TimeSlot(start, end);
    }
}
