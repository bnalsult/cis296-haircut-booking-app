package model;

import java.time.Duration;
import java.time.LocalDateTime;

/** A half-open time range [start, end). Slots with the same start and end time do not overlap. */
public record TimeSlot(LocalDateTime start, LocalDateTime end) {

    public TimeSlot {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("end must be after start");
        }
    }

    public boolean overlaps(TimeSlot other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    /** True if code other fits entirely inside this slot. */
    public boolean contains(TimeSlot other) {
        return !other.start.isBefore(start) && !other.end.isAfter(end);
    }

    public long minutes() {
        return Duration.between(start, end).toMinutes();
    }
}