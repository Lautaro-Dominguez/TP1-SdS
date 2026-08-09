package sim.generation;

import sim.core.CircleShape;
import sim.core.Particle;
import sim.core.Shape;
import sim.core.Space;
import sim.core.Vector2D;
import sim.random.Distribution;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Places N non-overlapping circular particles inside a Space using rejection sampling ("random
 * sequential addition"): propose a random center for the next particle, accept it only if its
 * border doesn't get closer than 0 to any particle placed so far.
 *
 * A SpatialHashGrid keeps each check local (only nearby cells are inspected) so this stays fast
 * for a few thousand particles instead of degrading to O(N^2).
 *
 * NOTE: this is still fundamentally a rejection method. As the target density approaches the
 * random close-packing limit (relevant for TP point 4, "N maximo posible"), acceptance
 * probability collapses and no finite maxAttempts reliably succeeds - that's an inherent
 * limitation of RSA-style placement, not a bug. maxAttemptsPerParticle just turns "would loop
 * forever" into a clear, catchable failure instead.
 */
public final class RandomSequentialGenerator implements ParticleGenerator {

    private static final int DEFAULT_MAX_ATTEMPTS = 20_000;
    private static final int RADIUS_PROBE_SAMPLES = 200;

    private final int maxAttemptsPerParticle;

    public RandomSequentialGenerator(int maxAttemptsPerParticle) {
        this.maxAttemptsPerParticle = maxAttemptsPerParticle;
    }

    public RandomSequentialGenerator() {
        this(DEFAULT_MAX_ATTEMPTS);
    }

    @Override
    public List<Particle> generate(Space space, int n, Distribution radiusDist, Distribution propertyDist,
                                     Distribution vxDist, Distribution vyDist, Random rng) {

        List<Particle> placed = new ArrayList<>(n);

        // Cell size must be at least the largest possible particle diameter, so checking the
        // Moore neighborhood (ringWidth=1) around a candidate is guaranteed to see every
        // particle that could possibly overlap it.
        double maxRadius = radiusDist.upperBound();
        if (!Double.isFinite(maxRadius)) {
            // Fallback for distributions that can't bound themselves: probe + safety margin.
            maxRadius = probeMaxRadius(radiusDist, rng) * 1.5;
        }
        double cellSize = Math.max(2 * maxRadius, 1e-6);
        SpatialHashGrid grid = new SpatialHashGrid(space, cellSize);

        for (int id = 0; id < n; id++) {
            double radius = radiusDist.sample(rng);
            Shape shape = new CircleShape(radius);
            Vector2D position = null;

            for (int attempt = 0; attempt < maxAttemptsPerParticle; attempt++) {
                Vector2D candidate = space.randomPoint(rng, radius);
                if (!overlapsAny(candidate, shape, grid, space)) {
                    position = candidate;
                    break;
                }
            }

            if (position == null) {
                throw new IllegalStateException(
                    "Could not place particle " + id + " of " + n + " after " + maxAttemptsPerParticle
                    + " attempts. The requested density is probably too high for this space/radius "
                    + "distribution - try a lower N or a larger L.");
            }

            double property = propertyDist.sample(rng);
            double vx = vxDist.sample(rng);
            double vy = vyDist.sample(rng);
            Particle particle = new Particle(id, position, new Vector2D(vx, vy), shape, property);
            placed.add(particle);
            grid.insert(particle);
        }

        return placed;
    }

    private boolean overlapsAny(Vector2D candidate, Shape candidateShape, SpatialHashGrid grid, Space space) {
        for (Particle other : grid.nearby(candidate.x, candidate.y, 1)) {
            double centerDistance = space.distance(candidate, other.getPosition());
            double borderDistance = centerDistance - candidateShape.effectiveRadius() - other.getShape().effectiveRadius();
            if (borderDistance < 0) {
                return true;
            }
        }
        return false;
    }

    private double probeMaxRadius(Distribution radiusDist, Random rng) {
        double max = 0;
        for (int i = 0; i < RADIUS_PROBE_SAMPLES; i++) {
            max = Math.max(max, radiusDist.sample(rng));
        }
        return max;
    }
}
