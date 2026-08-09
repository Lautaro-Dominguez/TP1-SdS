package sim.generation;

import sim.core.Particle;
import sim.core.Space;
import sim.random.Distribution;

import java.util.List;
import java.util.Random;

/**
 * Strategy for populating a Space with particles. Random-and-non-overlapping is the strategy
 * this TP needs, but keeping it behind an interface means a future TP that wants, say, a
 * lattice initial condition, or particles placed with a prescribed pair-correlation, can add a
 * new implementation without touching the Space/Shape/Distribution machinery or the file I/O.
 */
public interface ParticleGenerator {

    List<Particle> generate(Space space, int n, Distribution radiusDist, Distribution propertyDist,
                             Distribution vxDist, Distribution vyDist, Random rng);
}
