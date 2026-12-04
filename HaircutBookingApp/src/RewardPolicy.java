package model;

import java.util.Optional;

/** Rules for earning points and for deciding whether a customer may redeem a given reward. */
public final class RewardPolicy {
    /** Points earned for every completed visit. */
    public static final int POINTS_PER_VISIT = 1;
    /** Extra points per dollar paid (0 = visits only; e.g. 0.1 = 1 extra point per $10). */
    public static final double POINTS_PER_DOLLAR = 0;

    private RewardPolicy() {
    }

    public static int pointsEarned(double amountPaid) {
        return POINTS_PER_VISIT + (int) Math.floor(amountPaid * POINTS_PER_DOLLAR);
    }

    /**
     * Checks every requirement of a reward. Returns the first reason the customer can't redeem it,
     * or an empty Optional if they can.
     */
    public static Optional<BookingResult> checkRedeemable(Reward reward, int points, int lifetimeVisits, int serviceId) {
        if (reward == null || !reward.isActive()) {
            return Optional.of(BookingResult.REWARD_UNAVAILABLE);
        }
        if (!reward.appliesTo(serviceId)) {
            return Optional.of(BookingResult.WRONG_SERVICE);
        }
        if (lifetimeVisits < reward.getMinLifetimeVisits()) {
            return Optional.of(BookingResult.NOT_ENOUGH_VISITS);
        }
        if (points < reward.getPointsCost()) {
            return Optional.of(BookingResult.NOT_ENOUGH_POINTS);
        }
        return Optional.empty();
    }
}
