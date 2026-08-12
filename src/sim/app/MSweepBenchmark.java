package sim.app;

import sim.bench.BenchmarkRunner;
import sim.core.Particle;
import sim.core.RectangularSpace;
import sim.core.Space;
import sim.generation.ParticleGenerator;
import sim.generation.RandomSequentialGenerator;
import sim.neighbors.CellIndexMethod;
import sim.neighbors.NeighborFinder;
import sim.random.ConstantDistribution;
import sim.random.Distribution;
import sim.random.UniformDistribution;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * TP1, punto 3 - "Variación de M": for one or more fixed particle configurations, times the
 * Cell Index Method search from M=1 (fuerza bruta) up to the maximum M the L/M > rc + 2*rMax
 * criterion allows, repeating each search --reps times and writing mean/std to a CSV, so the
 * M-vs-time curve (with error bars) can be plotted with visualizer/plot_m_sweep.py.
 *
 * All M values for a given N are timed together in round-robin order
 * (BenchmarkRunner.timeSearchRoundRobin), not one M's repetitions after another - see that
 * method's javadoc. Measured impact on N=500: sequential order put a spurious ~65% mean bump at
 * M=12-13 that round-robin makes disappear entirely.
 *
 * Usage:
 *   java -cp out sim.app.MSweepBenchmark --Ns 500,1067 --L 20 --rc 1 --rMin 0.23 --rMax 0.26 \
 *       --periodic false --reps 100 --seed 42 --outCsv output/bench_m.csv
 *
 * --Ns takes the assignment's "uno intermedio y el más alto posible" as a comma-separated list;
 * pass whatever N values you settled on after probing capacity with sim.app.MaxCapacityProbe
 * (~1067 for L=20, ri = U[0.23, 0.26], seed 42 - which is where the default comes from).
 */
public final class MSweepBenchmark {

    public static void main(String[] args) {
        Map<String, String> flags = parseFlags(args);

        int[] ns = parseIntList(flags.getOrDefault("Ns", "500,1067"));
        double l = Double.parseDouble(flags.getOrDefault("L", "20"));
        double rc = Double.parseDouble(flags.getOrDefault("rc", "1"));
        double rMin = Double.parseDouble(flags.getOrDefault("rMin", "0.23"));
        double rMax = Double.parseDouble(flags.getOrDefault("rMax", "0.26"));
        boolean periodic = Boolean.parseBoolean(flags.getOrDefault("periodic", "false"));
        int reps = Integer.parseInt(flags.getOrDefault("reps", "100"));
        long seed = Long.parseLong(flags.getOrDefault("seed", "42"));
        Path outCsv = Path.of(flags.getOrDefault("outCsv", "output/bench_m.csv"));

        Space space = RectangularSpace.square(l, periodic);
        double minCellSize = rc + 2 * rMax;
        int maxM = (int) Math.floor(l / minCellSize);
        if (maxM < 1) {
            throw new IllegalArgumentException(String.format(
                "L=%.4f es demasiado chico para estos rc/rMax: ni M=1 cumple L/M > rc + 2*rMax "
                + "(%.4f). Subí L, o bajá rc/rMax.", l, minCellSize));
        }

        StringBuilder csv = new StringBuilder("N,M,meanMs,stdDevMs,reps\n");
        for (int n : ns) {
            List<Particle> particles;
            try {
                particles = generate(space, n, rMin, rMax, seed);
            } catch (IllegalStateException e) {
                System.out.printf("N=%d: no se pudo generar sin solapamiento en L=%.2f - se omite%n", n, l);
                continue;
            }

            System.out.printf("N=%d: M de 1 a %d, %d repeticiones cada uno (round-robin)%n", n, maxM, reps);
            List<NeighborFinder> finders = new ArrayList<>();
            for (int m = 1; m <= maxM; m++) {
                finders.add(new CellIndexMethod(m));
            }
            List<BenchmarkRunner.Result> results =
                BenchmarkRunner.timeSearchRoundRobin(space, particles, rc, finders, reps);

            for (int i = 0; i < finders.size(); i++) {
                int m = i + 1;
                BenchmarkRunner.Result result = results.get(i);
                csv.append(n).append(',').append(m).append(',')
                   .append(result.meanMs).append(',').append(result.stdDevMs).append(',').append(reps)
                   .append('\n');
                System.out.printf("  M=%2d  mean=%.4f ms  std=%.4f ms%n", m, result.meanMs, result.stdDevMs);
            }
        }

        writeFile(outCsv, csv.toString());
        System.out.println("Escrito " + outCsv + " -- graficar con: python3 visualizer/plot_m_sweep.py --csv " + outCsv);
    }

    private static List<Particle> generate(Space space, int n, double rMin, double rMax, long seed) {
        ParticleGenerator generator = new RandomSequentialGenerator();
        Distribution radius = new UniformDistribution(rMin, rMax);
        Distribution zero = new ConstantDistribution(0.0);
        return generator.generate(space, n, radius, zero, zero, zero, new Random(seed));
    }

    private static Map<String, String> parseFlags(String[] args) {
        Map<String, String> raw = new HashMap<>();
        for (int i = 0; i + 1 < args.length; i += 2) {
            String key = args[i].startsWith("--") ? args[i].substring(2) : args[i];
            raw.put(key, args[i + 1]);
        }
        return raw;
    }

    private static int[] parseIntList(String csv) {
        String[] parts = csv.split(",");
        int[] values = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            values[i] = Integer.parseInt(parts[i].trim());
        }
        return values;
    }

    private static void writeFile(Path path, String content) {
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
