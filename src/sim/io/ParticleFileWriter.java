package sim.io;

import sim.core.Particle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Writes the "static" and "dynamic" input files exactly as specified in the assignment (point
 * 5), so this stage can hand off to a teammate's program - Java, Python, whatever - purely
 * through these two text files, without either side needing to import the other's code.
 *
 * Static:
 *   N
 *   L
 *   r1 pr1
 *   ...
 *   rN prN
 *
 * Dynamic:
 *   t0
 *   x1 y1 vx1 vy1
 *   ...
 *   xN yN vxN vyN
 */
public final class ParticleFileWriter {

    private ParticleFileWriter() {}

    public static void writeStatic(Path path, double l, List<Particle> particles) {
        StringBuilder sb = new StringBuilder();
        sb.append(particles.size()).append('\n');
        sb.append(fmt(l)).append('\n');
        for (Particle p : particles) {
            sb.append(fmt(p.getShape().effectiveRadius())).append(' ').append(fmt(p.getProperty())).append('\n');
        }
        write(path, sb.toString());
    }

    public static void writeDynamic(Path path, double t, List<Particle> particles) {
        StringBuilder sb = new StringBuilder();
        sb.append(fmt(t)).append('\n');
        for (Particle p : particles) {
            sb.append(fmt(p.getPosition().x)).append(' ').append(fmt(p.getPosition().y)).append(' ')
              .append(fmt(p.getVelocity().x)).append(' ').append(fmt(p.getVelocity().y)).append('\n');
        }
        write(path, sb.toString());
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.6f", v);
    }

    private static void write(Path path, String content) {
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
