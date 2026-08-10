package sim.bench;

import sim.core.Particle;
import sim.core.Space;
import sim.neighbors.CellIndexMethod;

import java.util.List;

/**
 * Repeats a single Cell Index Method search on an already-generated, fixed particle
 * configuration and reports timing statistics - the "realizar varias veces (10, 100, o 1000) la
 * búsqueda de vecinos y registrar los tiempos ... promedio y desvío estándar" that point 3 asks
 * for. Generation itself is deliberately outside the timed region: the M/N sweeps are about the
 * search, not about how the initial configuration was produced.
 *
 * Two JVM measurement artifacts are worth guarding against here, since both directly inflate the
 * mean/std this class reports:
 *
 *  - JIT warm-up: the JVM interprets the first several calls to any method before compiling it,
 *    and those first calls can be 5-10x slower than the steady state (measured directly: 30
 *    back-to-back M=1 searches on 500 particles started at 10.0, 2.1, 7.6, 7.3, 7.3, 5.8 ms
 *    before settling at ~1.0 ms). Without a warm-up, whichever (N, M) combination happens to run
 *    first in a sweep absorbs that whole transient into its mean and std. Fixed by running
 *    WARMUP_ITERATIONS untimed calls before the measured loop.
 *  - GC pauses: even after warm-up, a young-gen collection can land in the middle of the
 *    measured loop and make one single repetition an order of magnitude slower - a real
 *    "outlier", not a bug, but it inflates std disproportionately since it's just one of the
 *    repetitions. A best-effort System.gc() right before the measured loop (after warm-up
 *    garbage has already piled up) pushes that collection out of the measured window more often
 *    than not, though it can't guarantee a collection won't still happen later.
 */
public final class BenchmarkRunner {

    private static final int WARMUP_ITERATIONS = 30;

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

    /** Runs CellIndexMethod(m).findNeighbors(...) {@code repetitions} times and times each run. */
    public static Result timeSearch(Space space, List<Particle> particles, double rc, int m, int repetitions) {
        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            new CellIndexMethod(m).findNeighbors(space, particles, rc);
        }
        System.gc();

        double[] timesMs = new double[repetitions];
        for (int i = 0; i < repetitions; i++) {
            long start = System.nanoTime();
            new CellIndexMethod(m).findNeighbors(space, particles, rc);
            timesMs[i] = (System.nanoTime() - start) / 1e6;
        }
        double mean = mean(timesMs);
        double std = stdDev(timesMs, mean);
        return new Result(mean, std, repetitions);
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
