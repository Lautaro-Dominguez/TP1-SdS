package sim.io;

import sim.config.SimulationConfig;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Writes the hyperparameters that have no field in the assignment's static/dynamic format - M,
 * rc, the radius-distribution bounds, the boundary condition and the RNG seed - to a small
 * params.properties file next to static.txt/dynamic.txt.
 *
 * This is what actually crosses the process boundary to whoever implements the Cell Index
 * Method: they read static.txt/dynamic.txt for N, L and the particles (as specified by the
 * assignment), and params.properties for M and rc (which the assignment's format doesn't carry,
 * but the algorithm needs). static.txt stays the single source of truth for N and L - this file
 * only echoes them for convenience, it doesn't override them.
 *
 * java.util.Properties is used deliberately: it's plain key=value text, trivially readable from
 * Java (Properties#load) or from Python/anything else without needing a shared library or a
 * custom parser on either side.
 */
public final class ParamsFileWriter {

    private ParamsFileWriter() {}

    public static void write(Path path, SimulationConfig config) {
        Properties props = new Properties();
        props.setProperty("N", Integer.toString(config.n));
        props.setProperty("L", Double.toString(config.l));
        props.setProperty("M", Integer.toString(config.m));
        props.setProperty("rc", Double.toString(config.rc));
        props.setProperty("rMin", Double.toString(config.rMin));
        props.setProperty("rMax", Double.toString(config.rMax));
        props.setProperty("periodic", Boolean.toString(config.periodic));
        props.setProperty("seed", Long.toString(config.seed));

        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            try (Writer w = Files.newBufferedWriter(path)) {
                props.store(w,
                    "TP1 run parameters. N and L are authoritative in static.txt; this file carries "
                    + "M, rc, the radius bounds, the boundary condition and the seed, which the "
                    + "assignment's static/dynamic format (point 5) doesn't have room for.");
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}