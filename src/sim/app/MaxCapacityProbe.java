package sim.app;

import sim.core.RectangularSpace;
import sim.core.Space;
import sim.generation.ParticleGenerator;
import sim.generation.RandomSequentialGenerator;
import sim.random.ConstantDistribution;
import sim.random.Distribution;
import sim.random.UniformDistribution;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * TP1, puntos 3 y 4 - "el N más alto posible": binary-searches the largest N that
 * RandomSequentialGenerator can still place without overlap for a given L (and radius range),
 * instead of guessing N by hand and waiting for sim.app.Main to fail.
 *
 * Usage:
 *   java -cp out sim.app.MaxCapacityProbe --L 20 --rMin 0.23 --rMax 0.26 --periodic false --seed 42
 *
 * This is inherently approximate: whether RSA still succeeds right at the packing limit depends
 * on the RNG seed and on maxAttemptsPerParticle, so treat the result as "safely generatable with
 * this seed", not an exact physical bound - rerun with a couple of different --seed values if
 * you want a sense of how much it wobbles.
 */
public final class MaxCapacityProbe {

    public static void main(String[] args) {
        Map<String, String> flags = parseFlags(args);
        double l = Double.parseDouble(flags.getOrDefault("L", "20"));
        double rMin = Double.parseDouble(flags.getOrDefault("rMin", "0.23"));
        double rMax = Double.parseDouble(flags.getOrDefault("rMax", "0.26"));
        boolean periodic = Boolean.parseBoolean(flags.getOrDefault("periodic", "false"));
        long seed = Long.parseLong(flags.getOrDefault("seed", "42"));

        Space space = RectangularSpace.square(l, periodic);

        int low = 1;
        int high = 1;
        while (canGenerate(space, high, rMin, rMax, seed)) {
            low = high;
            high *= 2;
            System.out.println("N=" + low + " se pudo generar, probando N=" + high + "...");
        }

        while (high - low > 1) {
            int mid = low + (high - low) / 2;
            boolean ok = canGenerate(space, mid, rMin, rMax, seed);
            System.out.println("probando N=" + mid + " -> " + (ok ? "OK" : "falla"));
            if (ok) {
                low = mid;
            } else {
                high = mid;
            }
        }

        System.out.println();
        System.out.printf("N máximo generable para L=%.4f, periodic=%b, ri=U[%.4f,%.4f]: ~%d%n",
            l, periodic, rMin, rMax, low);
    }

    private static boolean canGenerate(Space space, int n, double rMin, double rMax, long seed) {
        try {
            ParticleGenerator generator = new RandomSequentialGenerator();
            Distribution radius = new UniformDistribution(rMin, rMax);
            Distribution zero = new ConstantDistribution(0.0);
            generator.generate(space, n, radius, zero, zero, zero, new Random(seed));
            return true;
        } catch (IllegalStateException e) {
            return false;
        }
    }

    private static Map<String, String> parseFlags(String[] args) {
        Map<String, String> raw = new HashMap<>();
        for (int i = 0; i + 1 < args.length; i += 2) {
            String key = args[i].startsWith("--") ? args[i].substring(2) : args[i];
            raw.put(key, args[i + 1]);
        }
        return raw;
    }
}
