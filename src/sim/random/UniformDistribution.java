package sim.random;

import java.util.Random;

/** U[min, max]. Used for ri = U[0.23, 0.26] as specified in the assignment. */
public final class UniformDistribution implements Distribution {

    private final double min;
    private final double max;

    public UniformDistribution(double min, double max) {
        if (min > max) {
            throw new IllegalArgumentException("min must be <= max");
        }
        this.min = min;
        this.max = max;
    }

    @Override
    public double sample(Random rng) {
        return min + rng.nextDouble() * (max - min);
    }

    @Override
    public double upperBound() {
        return max;
    }
}
