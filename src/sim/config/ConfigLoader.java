package sim.config;

import java.util.HashMap;
import java.util.Map;

/**
 * Parses --key value pairs from the command line into a SimulationConfig, falling back to the
 * defaults given in the assignment (L=20, rc=1, ri = U[0.23, 0.26]) when a flag is omitted.
 *
 * Deliberately just a flat map of strings -> no external CLI-parsing library, since Maven
 * Central isn't reachable from this environment and, more importantly, a handful of numeric
 * flags doesn't need one.
 */
public final class ConfigLoader {

    private ConfigLoader() {}

    public static SimulationConfig fromArgs(String[] args) {
        Map<String, String> raw = new HashMap<>();
        for (int i = 0; i + 1 < args.length; i += 2) {
            String key = args[i].startsWith("--") ? args[i].substring(2) : args[i];
            raw.put(key, args[i + 1]);
        }

        int n = Integer.parseInt(raw.getOrDefault("N", "100"));
        double l = Double.parseDouble(raw.getOrDefault("L", "20"));
        int m = Integer.parseInt(raw.getOrDefault("M", "5"));
        double rc = Double.parseDouble(raw.getOrDefault("rc", "1"));
        double rMin = Double.parseDouble(raw.getOrDefault("rMin", "0.23"));
        double rMax = Double.parseDouble(raw.getOrDefault("rMax", "0.26"));
        boolean periodic = Boolean.parseBoolean(raw.getOrDefault("periodic", "false"));
        long seed = Long.parseLong(raw.getOrDefault("seed", String.valueOf(System.nanoTime())));
        String outputDir = raw.getOrDefault("outDir", "output");

        if (n <= 0) throw new IllegalArgumentException("N must be positive");
        if (rMin < 0 || rMin > rMax) throw new IllegalArgumentException("need 0 <= rMin <= rMax");

        SimulationConfig config = new SimulationConfig(n, l, m, rc, rMin, rMax, periodic, seed, outputDir);

        // M isn't used by particle generation (it only matters once someone builds a grid for
        // neighbor search), so this is a warning, not a hard failure here - see design notes.
        int maxM = config.maxValidM();
        if (m > maxM) {
            System.err.println("WARNING: M=" + m + " violates L/M > rc + 2*rMax (max valid M for "
                + "these parameters is " + maxM + "). The Cell Index Method step will not be "
                + "correct with this M - lower it, raise L, or lower rc/rMax.");
        }

        return config;
    }
}
