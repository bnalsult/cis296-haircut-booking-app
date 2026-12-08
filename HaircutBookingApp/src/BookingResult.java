package model;

/* Gen-AI Usage:

    AI was used to create this enum using the design requirements and existing code.
    
*/

public enum BookingResult {
    BOOKED,
    RESCHEDULED,
    NO_CHANGE,
    APPOINTMENT_NOT_FOUND,
    NOT_RESCHEDULABLE,
    EMAIL_REQUIRED,
    INVALID_EMAIL,
    INVALID_START_TIME,
    ALREADY_HAS_APPOINTMENT,
    IN_THE_PAST,
    OUTSIDE_SHIFT,
    SLOT_TAKEN,
    REWARD_UNAVAILABLE,
    WRONG_SERVICE,
    NOT_ENOUGH_VISITS,
    NOT_ENOUGH_POINTS
}
