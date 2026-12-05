package model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Rules for the size of a bookable block of time.
 * Every appointment lasts 15, 30, 45 or 60 minutes and starts on a 15-minute mark
 * (:00, :15, :30, :45), so appointments always line up with each other and with shifts.
 */
public final class BlockPolicy {
    public static final int STEP_MINUTES = 15;
    public static final List<Integer> ALLOWED_DURATIONS = List.of(15, 30, 45, 60);

    private BlockPolicy() {
    }

    public static boolean isValidDuration(int minutes) {
        return ALLOWED_DURATIONS.contains(minutes);
    }

    /** Returns the duration unchanged if it is allowed, otherwise throws. */
    public static int requireValidDuration(int minutes) {
        if (!isValidDuration(minutes)) {
            throw new IllegalArgumentException(
                    "Duration must be one of " + ALLOWED_DURATIONS + " minutes, but was " + minutes);
        }
        return minutes;
    }

    /** Smallest allowed duration that is at least {@code minutes} (capped at the longest allowed). */
    public static int roundUpToValidDuration(int minutes) {
        for (int allowed : ALLOWED_DURATIONS) {
            if (minutes <= allowed) {
                return allowed;
            }
        }
        return ALLOWED_DURATIONS.get(ALLOWED_DURATIONS.size() - 1);
    }

    /** True if the time falls exactly on a 15-minute mark with no seconds. */
    public static boolean isOnGrid(LocalDateTime time) {
        return time.getMinute() % STEP_MINUTES == 0 && time.getSecond() == 0 && time.getNano() == 0;
    }
}
