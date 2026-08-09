# TP1 — Punto 1: hiperparámetros, espacio y generación de partículas

Genera N partículas circulares, no solapadas, dentro de un espacio, y escribe los archivos
`static.txt` y `dynamic.txt` en el formato pedido, listos para que el
Cell Index Method (parte del compañero) los lea.

## Compilar y correr

```bash
javac -d out $(find src -name "*.java")
java -cp out sim.app.Main --N 500 --L 20 --M 8 --rc 1 --rMin 0.23 --rMax 0.26 --periodic false --seed 42 --outDir output
```

Todos los flags son opcionales; si se omiten se usan los defaults de la consigna
(L=20, rc=1, ri = U[0.23, 0.26]).

Salida:
- `output/static.txt`, `output/dynamic.txt` — formato exacto de la consigna (punto 5). t0 único,
  velocidades en 0 ya que este TP no tiene dinámica.
- `output/params.properties` — M, rc, rMin, rMax, periodic y seed. No es parte del formato de la
  consigna (que solo define N, L, radios y posiciones), pero el CIM necesita M y rc para armar su
  grilla y ese formato no tiene dónde ponerlos. `static.txt` sigue siendo la fuente de verdad para
  N y L; este archivo solo los repite como referencia. Es `key=value` plano (java.util.Properties),
  legible tal cual desde Java o Python sin parser custom.

## Estructura

```
sim.core        Vector2D, Space/RectangularSpace, Shape/CircleShape/PointShape, Particle
sim.random      Distribution, UniformDistribution, ConstantDistribution
sim.generation  ParticleGenerator, RandomSequentialGenerator, SpatialHashGrid (interno)
sim.config      SimulationConfig, ConfigLoader
sim.io          ParticleFileWriter, ParamsFileWriter
sim.app         Main
```

Ver el mensaje del chat para la explicación de las decisiones de diseño.