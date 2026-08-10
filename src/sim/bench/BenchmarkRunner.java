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
 */
public final class BenchmarkRunner {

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
