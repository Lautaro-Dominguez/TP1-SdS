package sim.bench;

import sim.core.Particle;
import sim.core.Space;
import sim.neighbors.NeighborFinder;

import java.util.ArrayList;
import java.util.List;

/**
 * Repeats a single Cell Index Method search on an already-generated, fixed particle
 * configuration and reports timing statistics - the "realizar varias veces (10, 100, o 1000) la
 * búsqueda de vecinos y registrar los tiempos ... promedio y desvío estándar" that point 3 asks
 * for. Generation itself is deliberately outside the timed region: the M/N sweeps are about the
 * search, not about how the initial configuration was produced.
 *
 * Three JVM/OS measurement artifacts are worth guarding against here, since all three directly
 * inflate the mean/std this class reports:
 *
 *  - JIT warm-up: the JVM interprets the first several calls to any method before compiling it,
 *    and those first calls can be an order of magnitude slower than the steady state. This is
 *    worse than a fixed "first N calls are slow" story: which method gets how much of that cost,
 *    and how many calls it takes to fully settle (interpreter -> C1 -> C2), depends on what else
 *    is going through the shared bytecode (checkAndRecord, borderDistanceTo) at the same time, and
 *    on going through NeighborFinder as an interface (List<NeighborFinder> + virtual dispatch)
 *    instead of a concrete type directly - both slow down how fast the JIT fully settles. Measured
 *    directly through this class's own timeSearchRoundRobin, on the real N=500/M-sweep call path:
 *    WARMUP_ITERATIONS=30 left M=1 (whichever finder runs first pays the brunt of this) with
 *    repetitions as slow as ~5.2 ms against a ~0.43 ms steady state (std=1.29, bigger than the
 *    mean itself); only at WARMUP_ITERATIONS=300 did that fully disappear (std settles below 0.05,
 *    in line with every other M). Whichever (N, M) - or whichever finder happens to run first in a
 *    round-robin batch - absorbs whatever is left of this transient into its own mean and std, so
 *    it's worth erring on the side of "more warm-up than seems necessary" rather than re-tuning
 *    this constant down.
 *  - GC pauses: a collection can land in the middle of the measured loop and make one single
 *    repetition an order of magnitude slower - a real "outlier", not a bug, but it inflates std
 *    disproportionately since it's just one of the repetitions. System.gc() runs once, up front,
 *    BEFORE warm-up (not right before the measured loop) so that warm-up itself re-touches the
 *    working set and the JIT settles afterwards - calling it right before the measured loop
 *    instead just relocates the problem onto whichever finder happens to run first once timing
 *    starts, which then pays a post-GC "cold cache" tax (relocated objects, evicted CPU caches)
 *    that has nothing to do with its own cost. It doesn't guarantee zero collections later, but at
 *    least it stops guaranteeing one lands right at the start of the measured window.
 *  - CPU frequency/thermal drift across a sustained, uninterrupted burst: running all `repetitions`
 *    of one (N, M) back to back, then all of the next, lets whichever one happens to run during a
 *    long enough continuous-load window absorb a frequency step-down that has nothing to do with
 *    its own cost. Measured directly on N=500's M-sweep: sequential order put a ~65% mean bump at
 *    M=12-13 (0.18/0.18 -> 0.35/0.33 ms) that a round-robin re-run of the exact same finders made
 *    disappear entirely (0.21/0.22/0.22 ms - flat, in line with M=9-11). timeSearchRoundRobin
 *    exists for exactly this: interleave repetition i across every finder instead of finishing one
 *    finder before starting the next, so no single point in the sweep can absorb a drift transient
 *    that's really a function of total elapsed time, not of that finder's own cost.
 */
public final class BenchmarkRunner {

    private static final int WARMUP_ITERATIONS = 300;

    private BenchmarkRunner() {}

    public static final class Result {
        public final double meanMs;
        public final double stdDevMs;
        public final int repetitions;

        Result(double meanMs, double stdDevMs, int repetitions) {
            this.meanMs = meanMs;
            this.stdDevMs = stdDevMs;
            this.repetitions = repetitions;
        }
    }

    /** Runs finder.findNeighbors(...) {@code repetitions} times and times each run. */
    public static Result timeSearch(Space space, List<Particle> particles, double rc,
                                     NeighborFinder finder, int repetitions) {
        System.gc();
        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            finder.findNeighbors(space, particles, rc);
        }

        double[] timesMs = new double[repetitions];
        for (int i = 0; i < repetitions; i++) {
            long start = System.nanoTime();
            finder.findNeighbors(space, particles, rc);
            timesMs[i] = (System.nanoTime() - start) / 1e6;
        }
        double mean = mean(timesMs);
        double std = stdDev(timesMs, mean);
        return new Result(mean, std, repetitions);
    }

    /**
     * Same idea as {@link #timeSearch}, but times several finders on the same particles in
     * round-robin order (repetition i of every finder, then repetition i+1 of every finder) so a
     * CPU frequency/thermal transient tied to elapsed time can't land entirely inside one
     * finder's block and skew just that one's mean/std - see the class javadoc.
     */
    public static List<Result> timeSearchRoundRobin(Space space, List<Particle> particles, double rc,
                                                      List<NeighborFinder> finders, int repetitions) {
        System.gc();
        for (NeighborFinder finder : finders) {
            for (int i = 0; i < WARMUP_ITERATIONS; i++) {
                finder.findNeighbors(space, particles, rc);
            }
        }

        double[][] timesMs = new double[finders.size()][repetitions];
        for (int rep = 0; rep < repetitions; rep++) {
            for (int f = 0; f < finders.size(); f++) {
                long start = System.nanoTime();
                finders.get(f).findNeighbors(space, particles, rc);
                timesMs[f][rep] = (System.nanoTime() - start) / 1e6;
            }
        }

        List<Result> results = new ArrayList<>(finders.size());
        for (double[] finderTimes : timesMs) {
            double mean = mean(finderTimes);
            results.add(new Result(mean, stdDev(finderTimes, mean), repetitions));
        }
        return results;
    }

    private static double mean(double[] values) {
        double sum = 0;
        for (double v : values) {
            sum += v;
        }
        return sum / values.length;
    }

    private static double stdDev(double[] values, double mean) {
        if (values.length < 2) {
            return 0.0;
        }
        double sumSq = 0;
        for (double v : values) {
            double d = v - mean;
            sumSq += d * d;
        }
        return Math.sqrt(sumSq / (values.length - 1));
    }
}
