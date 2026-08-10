# TP1 — Búsqueda Eficiente de Partículas Vecinas

Genera N partículas circulares no solapadas dentro de un espacio (`sim.app.Main`), y busca sus
vecinas con el Cell Index Method (`sim.app.CellIndexMain`), con y sin condiciones periódicas de
contorno.

## Compilar

```bash
javac -d out $(find src -name "*.java")
```

## 1. Generar partículas

```bash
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

## 2. Buscar vecinos (Cell Index Method)

```bash
java -cp out sim.app.CellIndexMain --inDir output --outDir output
```

Lee `static.txt`/`dynamic.txt`/`params.properties` de `--inDir` (por defecto los que generó
`Main` en `output/`), corre el Cell Index Method con la grilla M x M y el rc de
`params.properties`, e imprime el tiempo de ejecución. M y rc se pueden pisar por línea de
comando (`--M`, `--rc`) sin regenerar las partículas — útil para el barrido de M del punto 3.

- M=1 degenera a fuerza bruta (una sola celda contiene a todas las partículas); es el mismo
  algoritmo, no hace falta una implementación separada.
- Si M supera el máximo válido para las partículas generadas (`L/M > rc + 2*rMax`), tira un
  `IllegalArgumentException` con el M máximo permitido, tal como pide la consigna.
- Salida: `output/neighbors.txt`, una línea por partícula:
  `[id id_vecino_1 id_vecino_2 ...]` (o `[id]` sin vecinos) — formato de la consigna (punto 5),
  compatible con `visualizer/test_data/neighbors.txt`.

## 3. Visualizar

```bash
python3 visualizer/visualizer.py --static output/static.txt --dynamic output/dynamic.txt \
    --neighbors output/neighbors.txt --id 1 --output figura.png
```

Dibuja todas las partículas, resalta la partícula `--id` y sus vecinas de otro color (requiere
`matplotlib`/`numpy`).

## 4. Benchmarking (puntos 3 y 4)

Todo lo de acá abajo mide únicamente la búsqueda de vecinos (`CellIndexMethod.findNeighbors`),
no la generación de partículas — se genera una configuración una sola vez y se repite la
búsqueda `--reps` veces sobre ella para sacar promedio y desvío estándar, tal como pide el punto
3. Cada corrida escribe un CSV (`N,M,meanMs,stdDevMs,reps` o `N,L,density,meanMs,stdDevMs,reps`);
los scripts de Python lo leen y grafican, y usan escala logarítmica sola cuando los datos abarcan
más de una década en ese eje.

### Punto 3 — variación de M

1. (Opcional) encontrar el N más alto generable, para no adivinar a mano:
   ```bash
   java -cp out sim.app.MaxCapacityProbe --L 20 --rMin 0.23 --rMax 0.26 --periodic false
   ```
2. Barrer M de 1 (fuerza bruta) al máximo válido, para un N intermedio y el N más alto:
   ```bash
   java -cp out sim.app.MSweepBenchmark --Ns 500,2200 --L 20 --rc 1 --rMin 0.23 --rMax 0.26 \
       --periodic false --reps 100 --seed 42 --outCsv output/bench_m.csv
   ```
3. Graficar (también imprime el M óptimo sugerido por cada N, para usar en el punto 4):
   ```bash
   python3 visualizer/plot_m_sweep.py --csv output/bench_m.csv --output figura_m.png
   ```

Si pasás un M por encima del máximo válido para esos parámetros, `MSweepBenchmark` ni lo intenta
(el propio `CellIndexMethod` lo rechazaría con error, como en el paso 2 del flujo principal) —
el barrido siempre se detiene en el M máximo permitido.

### Punto 4 — variación de N

4.1, con L=20 fijo ("densidad libre" — la densidad N/L² crece con N):
```bash
java -cp out sim.app.NSweepBenchmark --mode fixedL \
    --Ns 10,50,100,250,500,1000,1500,2000,2200 --L 20 --M 6 --rc 1 --reps 100 \
    --outCsv output/bench_n_fixedL.csv
```
(`--M` es el M óptimo que encontraste en el punto 3.)

4.2, con densidad fija — elegí un valor de la columna `density` que te haya quedado en el CSV de
4.1, e incrementá L junto con N para mantenerla:
```bash
java -cp out sim.app.NSweepBenchmark --mode fixedDensity \
    --Ns 10,50,100,250,500,1000,1500,2000,2200 --density 1.25 --M 6 --rc 1 --reps 100 \
    --outCsv output/bench_n_fixedDensity.csv
```

Graficar ambas curvas superpuestas, con leyenda distinguiendo "densidad libre" de "densidad fija":
```bash
python3 visualizer/plot_n_sweep.py --fixedL output/bench_n_fixedL.csv \
    --fixedDensity output/bench_n_fixedDensity.csv --output figura_n.png
```

Un N puede no llegar a graficarse en algún modo (por ejemplo, un N chico forzado a un L muy
pequeño por una densidad fija alta puede no entrar sin solapar, o dejar L/M por debajo del
mínimo para el M pedido) — esas filas se omiten con un mensaje explicando por qué, en vez de
abortar todo el barrido.

## Estructura

```
sim.core        Vector2D, Space/RectangularSpace, Shape/CircleShape/PointShape, Particle
sim.random      Distribution, UniformDistribution, ConstantDistribution
sim.generation  ParticleGenerator, RandomSequentialGenerator, SpatialHashGrid (interno)
sim.neighbors   NeighborFinder, CellIndexMethod
sim.bench       BenchmarkRunner (repite una búsqueda y saca media/desvío)
sim.config      SimulationConfig, ConfigLoader
sim.io          ParticleFileWriter, ParticleFileReader, ParamsFileWriter, NeighborFileWriter
sim.app         Main, CellIndexMain, MaxCapacityProbe, MSweepBenchmark, NSweepBenchmark
```

Ver el mensaje del chat para la explicación de las decisiones de diseño.