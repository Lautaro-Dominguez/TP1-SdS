package sim.random;

import java.util.Random;

/**
 * A sampleable scalar distribution - used for particle radius, the scalar "property", and
 * (for future TPs) initial velocities, masses, or anything else that today is "ri = U[0.23,0.26]"
 * and tomorrow might be a different law entirely.
 */
public interface Distribution {

    double sample(Random rng);

    /**
     * A value that sample() is guaranteed never to exceed. Distributions that can bound
     * themselves (uniform, constant, any truncated law) should override this - it lets callers
     * like the particle generator size their internal spatial grid correctly without resorting
     * to statistical guessing. Defaults to +infinity, meaning "unknown / unbounded".
     */
    default double upperBound() {
        return Double.POSITIVE_INFINITY;
    }
}
