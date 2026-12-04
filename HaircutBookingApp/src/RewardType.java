package model;

/** How a reward changes the price of a service. Add a constant here to support a new kind of reward. */
public enum RewardType {
    /** value = percent off, e.g. 20 for 20% off. */
    PERCENT_OFF {
        @Override
        public double apply(double price, double value) {
            double percent = Math.min(100, Math.max(0, value));
            return Math.round(price * (100 - percent)) / 100.0;
        }
    },
    /** value = dollars off, e.g. 10 for $10 off (never goes below $0). */
    AMOUNT_OFF {
        @Override
        public double apply(double price, double value) {
            return Math.round(Math.max(0, price - value) * 100) / 100.0;
        }
    },
    /** value is ignored; the service costs nothing. */
    FREE_SERVICE {
        @Override
        public double apply(double price, double value) {
            return 0.0;
        }
    };

    public abstract double apply(double price, double value);
}
