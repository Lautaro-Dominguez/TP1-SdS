# TP1 — Punto 1: hiperparámetros, espacio y generación de partículas

Genera N partículas circulares, no solapadas, dentro de un espacio, y escribe los archivos
`static.txt` y `dynamic.txt` en el formato pedido, listos para que el
Cell Index Method los lea.

## Compilar y correr

```bash
javac -d out $(find src -name "*.java")
java -cp out sim.app.Main --N 500 --L 20 --M 8 --rc 1 --rMin 0.23 --rMax 0.26 --periodic false --seed 42 --outDir output
```

Todos los flags son opcionales; si se omiten se usan los defaults de la consigna
(L=20, rc=1, ri = U[	]).

Salida: `output/static.txt`, `output/dynamic.txt` (t0 único, velocidades en 0 ya que este TP
no tiene dinámica).

## Estructura

```
sim.core        Vector2D, Space/RectangularSpace, Shape/CircleShape/PointShape, Particle
sim.random      Distribution, UniformDistribution, ConstantDistribution
sim.generation  ParticleGenerator, RandomSequentialGenerator, SpatialHashGrid (interno)
sim.config      SimulationConfig, ConfigLoader
sim.io          ParticleFileWriter
sim.app         Main
```

