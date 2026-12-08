package model;

/**
 * One redeemable reward from the catalog (created by business owner/admin). Requirements are all optional except the points cost:
 * - pointsCost:         points spent on redemption
 * - minLifetimeVisits:  completed visits the customer needs before they can redeem (0 = none)
 * - serviceId:          if set, the reward only applies to that service (null = any service)
 */
public class Reward {
    private final int id;
    private final String name;
    private final RewardType type;
    private final double value;
    private final int pointsCost;
    private final int minLifetimeVisits;
    private final Integer serviceId;
    private final boolean active;

    public Reward(int id, String name, RewardType type, double value, int pointsCost,
                  int minLifetimeVisits, Integer serviceId, boolean active) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.value = value;
        this.pointsCost = pointsCost;
        this.minLifetimeVisits = minLifetimeVisits;
        this.serviceId = serviceId;
        this.active = active;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public RewardType getType() { return type; }
    public double getValue() { return value; }
    public int getPointsCost() { return pointsCost; }
    public int getMinLifetimeVisits() { return minLifetimeVisits; }
    public Integer getServiceId() { return serviceId; }
    public boolean isActive() { return active; }

    public boolean appliesTo(int serviceId) {
        return this.serviceId == null || this.serviceId == serviceId;
    }

    /** The price the customer pays for a service that originally costs {@code originalPrice}. 
     * 
     * Gen-AI Usage:
     *     AI was used to create this comment.
    */
    public double priceFor(double originalPrice) {
        return type.apply(originalPrice, value);
    }

    @Override
    public String toString() {
        return name + " (" + pointsCost + " pts)";
    }
}
