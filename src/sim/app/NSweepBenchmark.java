package sim.app;

import sim.bench.BenchmarkRunner;
import sim.core.Particle;
import sim.core.RectangularSpace;
import sim.core.Space;
import sim.generation.ParticleGenerator;
import sim.generation.RandomSequentialGenerator;
import sim.neighbors.BruteForceMethod;
import sim.neighbors.CellIndexMethod;
import sim.neighbors.NeighborFinder;
import sim.random.ConstantDistribution;
import sim.random.Distribution;
import sim.random.UniformDistribution;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * TP1, punto 4 - "Variación de N": times the Cell Index Method search, at the fixed M found
 * optimal in point 3, across a range of N. Two modes:
 *
 *   --mode fixedL       (4.1) L stays at --L for every N -> density grows with N ("densidad
 *                        libre" once plotted next to 4.2).
 *   --mode fixedDensity (4.2) L grows with N to hold N/L^2 == --density constant ("densidad
 *                        fija"). Pick --density from one of the N/L^2 values the 4.1 run swept
 *                        through (the CSV's "density" column).
 *
 * In fixedDensity mode, L changes from one N to the next, and that forces a choice about M:
 *
 *   --scaleM false (default) keeps the literal M from --M at every N. Simple, but the cell size
 *       L/M then GROWS with N, so the number of particles per cell grows linearly with N and the
 *       candidate-pair count grows like N^2 - the search degrades towards brute force at large N.
 *       It also makes small N unreachable: M=13 needs L > 13*(rc + 2*rMax) = 19.76, so with
 *       density 1 every N below ~390 has to be skipped, and point 4 asks for at least 10 values
 *       starting at N=10.
 *   --scaleM true recomputes M for each N so the CELL SIZE stays at the value --M implied for
 *       --L, i.e. M_N = floor(L_N / (L/M)). "El valor óptimo encontrado en 3" is really an optimal
 *       cell size - M only names it for one particular L - so holding the cell size fixed is what
 *       carries that optimum over to a different L. Particles per cell then stays constant and the
 *       candidate-pair count grows like N, which is the linear scaling point 4.2 exists to show.
 *
 * Measured, at density 1 with L/M = 20/13: candidate pairs go 3970 (N=400) -> 216423 (N=3000)
 * with --scaleM false (7.5x more N, 55x more work: quadratic) versus 3970 -> 31213 with
 * --scaleM true (7.5x more N, 7.9x more work: linear).
 *
 * Usage:
 *   java -cp out sim.app.NSweepBenchmark --mode fixedL \
 *       --Ns 10,50,100,250,500,1000,1500,2000,2200 --L 20 --M 6 --rc 1 --reps 100 \
 *       --outCsv output/bench_n_fixedL.csv
 *   java -cp out sim.app.NSweepBenchmark --mode fixedDensity \
 *       --Ns 10,50,100,250,500,1000,1500,2000,2200 --density 1.25 --M 6 --rc 1 --reps 100 \
 *       --scaleM true --outCsv output/bench_n_fixedDensity.csv
 *
 * --algorithm bruteforce (default cim) times BruteForceMethod instead: --M/--scaleM don't apply
 * (dropped from the CSV as M=0, cellSize=0) and every N uses the same O(n^2) search regardless of
 * L, so it's mainly useful with --mode fixedL, run over a smaller N range than the CIM sweep since
 * it's quadratic:
 *   java -cp out sim.app.NSweepBenchmark --algorithm bruteforce --mode fixedL \
 *       --Ns 10,50,100,250,500,1000,1500 --L 20 --rc 1 --reps 100 \
 *       --outCsv output/bench_n_bruteforce.csv
 *
 * Plot all together with:
 *   python3 visualizer/plot_n_sweep.py --fixedL output/bench_n_fixedL.csv \
 *       --fixedDensity output/bench_n_fixedDensity.csv --bruteForce output/bench_n_bruteforce.csv
 *
 * Some N can be unreachable in a given mode (e.g. a small N forced into a tiny L by a high fixed
 * density may not fit the radii, or may leave L/M too small for the requested M) - those rows
 * are skipped with a printed reason rather than aborting the whole sweep.
 */
public final class NSweepBenchmark {

    public static void main(String[] args) {
        Map<String, String> flags = parseFlags(args);

        String mode = flags.getOrDefault("mode", "fixedL");
        boolean fixedDensity = "fixedDensity".equals(mode);

        int[] ns = parseIntList(flags.getOrDefault("Ns", "10,50,100,250,500,1000,1500,2000,2200"));
        double rc = Double.parseDouble(flags.getOrDefault("rc", "1"));
        double rMin = Double.parseDouble(flags.getOrDefault("rMin", "0.23"));
        double rMax = Double.parseDouble(flags.getOrDefault("rMax", "0.26"));
        boolean periodic = Boolean.parseBoolean(flags.getOrDefault("periodic", "false"));
        int reps = Integer.parseInt(flags.getOrDefault("reps", "100"));
        long seed = Long.parseLong(flags.getOrDefault("seed", "42"));

        String algorithm = flags.getOrDefault("algorithm", "cim");
        boolean bruteForce = "bruteforce".equals(algorithm);

        int m = 0;
        boolean scaleM = false;
        if (!bruteForce) {
            if (!flags.containsKey("M")) {
                throw new IllegalArgumentException(
                    "--M es obligatorio: usa el M óptimo que encontraste en el barrido de M (punto 3)");
            }
            m = Integer.parseInt(flags.get("M"));
            scaleM = Boolean.parseBoolean(flags.getOrDefault("scaleM", "false"));
        }

        double fixedL = Double.parseDouble(flags.getOrDefault("L", "20"));
        if (fixedDensity && !flags.containsKey("density")) {
            throw new IllegalArgumentException(
                "--mode fixedDensity requiere --density (una densidad N/L^2 vista en el punto 4.1)");
        }
        double density = fixedDensity ? Double.parseDouble(flags.get("density")) : 0.0;

        Path outCsv = Path.of(flags.getOrDefault("outCsv", defaultOutCsv(bruteForce, fixedDensity)));

        // The optimum from point 3 is really a cell size; M only names it for one particular L.
        double targetCellSize = !bruteForce ? fixedL / m : 0.0;
        if (!bruteForce && scaleM) {
            System.out.printf("--scaleM: M se recalcula por N para mantener el tamaño de celda en %.4f "
                + "(el que implica M=%d con L=%.2f)%n", targetCellSize, m, fixedL);
        }

        StringBuilder csv = new StringBuilder("N,M,L,cellSize,density,meanMs,stdDevMs,reps\n");
        for (int n : ns) {
            double l = fixedDensity ? Math.sqrt(n / density) : fixedL;
            double actualDensity = n / (l * l);
            Space space = RectangularSpace.square(l, periodic);

            int mn = bruteForce ? 0 : (scaleM ? Math.max(1, (int) Math.floor(l / targetCellSize)) : m);
            NeighborFinder finder = bruteForce ? new BruteForceMethod() : new CellIndexMethod(mn);

            List<Particle> particles;
            try {
                particles = generate(space, n, rMin, rMax, seed);
            } catch (IllegalStateException e) {
                System.out.printf("N=%d, L=%.4f: no se pudo generar sin solapamiento - se omite%n", n, l);
                continue;
            }

            BenchmarkRunner.Result result;
            try {
                result = BenchmarkRunner.timeSearch(space, particles, rc, finder, reps);
            } catch (IllegalArgumentException e) {
                System.out.printf("N=%d, L=%.4f: M=%d ya no es válido para este L - se omite (%s)%n",
                    n, l, mn, e.getMessage());
                continue;
            }

            double cellSize = bruteForce ? 0.0 : l / mn;
            csv.append(n).append(',').append(mn).append(',').append(l).append(',').append(cellSize).append(',')
               .append(actualDensity).append(',')
               .append(result.meanMs).append(',').append(result.stdDevMs).append(',').append(reps)
               .append('\n');
            System.out.printf("N=%5d  L=%8.4f  M=%3d  celda=%.4f  density=%.4f  mean=%.4f ms  std=%.4f ms%n",
                n, l, mn, cellSize, actualDensity, result.meanMs, result.stdDevMs);
        }

        writeFile(outCsv, csv.toString());
        System.out.println("Escrito " + outCsv);
    }

    private static String defaultOutCsv(boolean bruteForce, boolean fixedDensity) {
        if (bruteForce) {
            return "output/bench_n_bruteforce.csv";
        }
        return fixedDensity ? "output/bench_n_fixedDensity.csv" : "output/bench_n_fixedL.csv";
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
