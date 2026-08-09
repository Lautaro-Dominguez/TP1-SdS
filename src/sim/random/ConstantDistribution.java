package sim.random;

import java.util.Random;

/** Always returns the same value. Used here for property and velocity, which this TP doesn't need. */
public final class ConstantDistribution implements Distribution {

    private final double value;

    public ConstantDistribution(double value) {
        this.value = value;
    }

    @Override
    public double sample(Random rng) {
        return value;
    }

    @Override
    public double upperBound() {
        return value;
    }
}
