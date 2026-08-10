package sim.io;

import sim.core.CircleShape;
import sim.core.Particle;
import sim.core.Vector2D;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the static.txt / dynamic.txt pair written by ParticleFileWriter back into Particle
 * objects, so the Cell Index Method can run as its own stage against files produced by a
 * previous run of the generator - the process-boundary handoff point 5 of the assignment
 * describes.
 *
 * Only the first dynamic block (t0) is read: this TP's neighbor search operates on a single
 * instant, as the assignment notes in point 5.
 *
 * Ids are assigned 1-indexed by file line order (line i -> particle id i+1), matching the
 * convention already used by the visualizer and its test fixtures (see
 * visualizer/test_data/neighbors.txt) - not the 0-indexed ids RandomSequentialGenerator uses
 * internally, which are never persisted to these files in the first place.
 */
public final class ParticleFileReader {

    private ParticleFileReader() {}

    public static final class StaticData {
        public final int n;
        public final double l;
        public final double[] radii;
        public final double[] properties;

        StaticData(int n, double l, double[] radii, double[] properties) {
            this.n = n;
            this.l = l;
            this.radii = radii;
            this.properties = properties;
        }
    }

    public static StaticData readStatic(Path path) {
        List<String> tokens = tokenize(path);
        int idx = 0;
        int n = (int) Double.parseDouble(tokens.get(idx++));
        double l = Double.parseDouble(tokens.get(idx++));
        double[] radii = new double[n];
        double[] properties = new double[n];
        for (int i = 0; i < n; i++) {
            String[] parts = tokens.get(idx++).split("\\s+");
            radii[i] = Double.parseDouble(parts[0]);
            properties[i] = parts.length > 1 ? Double.parseDouble(parts[1]) : 0.0;
        }
        return new StaticData(n, l, radii, properties);
    }

    public static List<Particle> readDynamicFirstBlock(Path path, double[] radii, double[] properties) {
        List<String> tokens = tokenize(path);
        int n = radii.length;
        int idx = 1; // skip t0
        List<Particle> particles = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            String[] parts = tokens.get(idx++).split("\\s+");
            double x = Double.parseDouble(parts[0]);
            double y = Double.parseDouble(parts[1]);
            double vx = parts.length > 2 ? Double.parseDouble(parts[2]) : 0.0;
            double vy = parts.length > 3 ? Double.parseDouble(parts[3]) : 0.0;
            int id = i + 1;
            particles.add(new Particle(id, new Vector2D(x, y), new Vector2D(vx, vy),
                new CircleShape(radii[i]), properties[i]));
        }
        return particles;
    }

    private static List<String> tokenize(Path path) {
        try {
            List<String> nonEmpty = new ArrayList<>();
            for (String line : Files.readAllLines(path)) {
                String trimmed = line.strip();
                if (!trimmed.isEmpty()) {
                    nonEmpty.add(trimmed);
                }
            }
            return nonEmpty;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
