package model;

import java.time.LocalDateTime;

/** An appointment that needs a reminder email, with everything needed to write it. */
public record DueReminder(int appointmentId, String storedStart, String customerName, String email,
                          String barberName, String serviceTitle, int durationMinutes,
                          LocalDateTime start, double price) {
}
