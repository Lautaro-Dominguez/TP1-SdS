package sim.app;

import sim.config.ConfigLoader;
import sim.config.SimulationConfig;
import sim.core.Particle;
import sim.core.RectangularSpace;
import sim.core.Space;
import sim.generation.ParticleGenerator;
import sim.generation.RandomSequentialGenerator;
import sim.io.ParamsFileWriter;
import sim.io.ParticleFileWriter;
import sim.random.ConstantDistribution;
import sim.random.Distribution;
import sim.random.UniformDistribution;

import java.nio.file.Path;
import java.util.List;
import java.util.Random;

/**
 * TP1, punto 1 - "ingreso de hiperparámetros, definición de espacio, generación aleatoria de
 * partículas": reads N, L, M, rc and the radius bounds, builds the space, generates N
 * non-overlapping particles inside it, and writes static.txt / dynamic.txt ready for the Cell
 * Index Method step.
 *
 * Usage:
 *   java -cp out sim.app.Main --N 500 --L 20 --M 8 --rc 1 --rMin 0.23 --rMax 0.26 \
 *       --periodic false --seed 42 --outDir output
 *
 * Every flag is optional; omitted ones fall back to the assignment's defaults.
 */
public final class Main {

    public static void main(String[] args) {
        SimulationConfig config = ConfigLoader.fromArgs(args);
        Random rng = new Random(config.seed);

        Space space = RectangularSpace.square(config.l, config.periodic);

        Distribution radiusDist = new UniformDistribution(config.rMin, config.rMax);
        Distribution propertyDist = new ConstantDistribution(0.0); // unused in this TP
        Distribution vxDist = new ConstantDistribution(0.0);       // no dynamics in this TP
        Distribution vyDist = new ConstantDistribution(0.0);

        ParticleGenerator generator = new RandomSequentialGenerator();

        long start = System.nanoTime();
        List<Particle> particles =
            generator.generate(space, config.n, radiusDist, propertyDist, vxDist, vyDist, rng);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        Path outDir = Path.of(config.outputDir);
        ParticleFileWriter.writeStatic(outDir.resolve("static.txt"), config.l, particles);
        ParticleFileWriter.writeDynamic(outDir.resolve("dynamic.txt"), 0.0, particles);
        ParamsFileWriter.write(outDir.resolve("params.properties"), config);

        System.out.printf(
            "Generated %d particles (L=%.2f, periodic=%b, seed=%d) in %d ms -> %s/{static.txt, dynamic.txt, params.properties}%n",
            particles.size(), config.l, config.periodic, config.seed, elapsedMs, config.outputDir);
    }
}