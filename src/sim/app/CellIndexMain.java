package sim.app;

import sim.core.Particle;
import sim.core.RectangularSpace;
import sim.core.Space;
import sim.io.NeighborFileWriter;
import sim.io.ParticleFileReader;
import sim.neighbors.BruteForceMethod;
import sim.neighbors.CellIndexMethod;
import sim.neighbors.NeighborFinder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * TP1, punto 1 - "Cell Index Method": reads the static.txt/dynamic.txt/params.properties files
 * that sim.app.Main produced (the handoff ParamsFileWriter's javadoc describes) and finds, for
 * every particle, which others are closer than rc (border to border). Writes neighbors.txt in
 * the assignment's output format and prints the search's wall-clock time.
 *
 * Usage:
 *   java -cp out sim.app.Main --N 500 --L 20 --M 8 --rc 1 --outDir output
 *   java -cp out sim.app.CellIndexMain --inDir output --outDir output
 *
 * M, rc and periodic default to whatever params.properties says (i.e. what Main was run with),
 * but can be overridden on the command line without touching the particle configuration - this
 * is what the M-sweep in point 3 needs: same particles, many different M.
 *
 * --algorithm cim (default) or bruteforce selects which NeighborFinder runs; bruteforce ignores M
 * and writes the exact same neighbors.txt format, so its output can be diffed against CIM's on the
 * same input to cross-check correctness.
 *
 * To see the figure the assignment asks for (selected particle + its neighbors highlighted):
 *   python3 visualizer/visualizer.py --static output/static.txt --dynamic output/dynamic.txt \
 *       --neighbors output/neighbors.txt --id 1
 */
public final class CellIndexMain {

    public static void main(String[] args) {
        Map<String, String> flags = parseFlags(args);
        Path inDir = Path.of(flags.getOrDefault("inDir", "output"));
        Path outDir = Path.of(flags.getOrDefault("outDir", flags.getOrDefault("inDir", "output")));

        Properties params = loadProperties(inDir.resolve("params.properties"));

        int m = Integer.parseInt(flags.getOrDefault("M", params.getProperty("M", "1")));
        double rc = Double.parseDouble(flags.getOrDefault("rc", params.getProperty("rc", "1")));
        boolean periodic = Boolean.parseBoolean(
            flags.getOrDefault("periodic", params.getProperty("periodic", "false")));

        ParticleFileReader.StaticData staticData = ParticleFileReader.readStatic(inDir.resolve("static.txt"));
        List<Particle> particles = ParticleFileReader.readDynamicFirstBlock(
            inDir.resolve("dynamic.txt"), staticData.radii, staticData.properties);

        Space space = RectangularSpace.square(staticData.l, periodic);
        String algorithm = flags.getOrDefault("algorithm", "cim");
        NeighborFinder finder = "bruteforce".equals(algorithm)
            ? new BruteForceMethod()
            : new CellIndexMethod(m);

        long start = System.nanoTime();
        Map<Integer, List<Integer>> neighbors = finder.findNeighbors(space, particles, rc);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        Path outputPath = outDir.resolve("neighbors.txt");
        NeighborFileWriter.write(outputPath, neighbors);

        System.out.printf(
            "Found neighbors for %d particles (algorithm=%s, M=%d, rc=%.2f, periodic=%b) in %d ms -> %s%n",
            particles.size(), algorithm, m, rc, periodic, elapsedMs, outputPath);
    }

    private static Map<String, String> parseFlags(String[] args) {
        Map<String, String> raw = new HashMap<>();
        for (int i = 0; i + 1 < args.length; i += 2) {
            String key = args[i].startsWith("--") ? args[i].substring(2) : args[i];
            raw.put(key, args[i + 1]);
        }
        return raw;
    }

    private static Properties loadProperties(Path path) {
        Properties props = new Properties();
        try (var reader = Files.newBufferedReader(path)) {
            props.load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return props;
    }
}
