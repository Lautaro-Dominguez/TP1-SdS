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
3. Cada corrida escribe un CSV (`N,M,meanMs,stdDevMs,reps` para el barrido de M,
`N,M,L,cellSize,density,meanMs,stdDevMs,reps` para el de N); los scripts de Python lo leen y
grafican. `plot_m_sweep.py` usa eje Y logarítmico y `plot_n_sweep.py` eje X logarítmico
(la consigna pide log donde el rango abarca varios órdenes de magnitud).

Sobre la medición: el promedio y el desvío que se reportan son sensibles a pausas de GC de la JVM.
Con `--reps 200` en N=1067 se observaron repeticiones aisladas de 25–41 ms contra una mediana de
1.2 ms; una sola de esas infla el promedio y sobre todo el desvío de ese punto. Además, correr
todas las repeticiones de un M y después las del siguiente hace que la deriva del procesador se
le atribuya a un M en particular (así apareció un pico espurio en M=12 que desaparece midiendo
los M en round-robin). Si un punto del barrido sale con un desvío comparable a su media, es eso:
conviene repetir la corrida antes de leerlo como una propiedad del algoritmo.

### Punto 3 — variación de M

1. (Opcional) encontrar el N más alto generable, para no adivinar a mano:
   ```bash
   java -cp out sim.app.MaxCapacityProbe --L 20 --rMin 0.23 --rMax 0.26 --periodic false
   ```
   Para L=20, rc=1, ri=U[0.23,0.26] y seed 42 da ~1067.
2. Barrer M de 1 (fuerza bruta) al máximo válido, para un N intermedio y el N más alto:
   ```bash
<<<<<<< HEAD
   java -cp out sim.app.MSweepBenchmark --Ns 500,1067 --L 20 --rc 1 --rMin 0.23 --rMax 0.26 \
       --periodic false --reps 100 --seed 42 --outCsv output/bench_m.csv
=======
   java -cp out sim.app.MSweepBenchmark --Ns 500,2200 --L 20 --rc 1 --rMin 0.23 --rMax 0.26 \
       --periodic false --reps 5000 --outCsv output/bench_m.csv
>>>>>>> 7ae0326 (readmechanges)
   ```
   El M máximo válido con estos parámetros es 13 (`L/M > rc + 2*rMax` → `20/13 = 1.538 > 1.52`).
   El trabajo intrínseco (pares candidatos a comparar) baja monótonamente con M: 124750 en M=1 a
   6084 en M=13 para N=500, es decir 20x menos comparaciones. El tiempo medido, en cambio, deja
   de bajar alrededor de M=8 y se aplana hasta M=13, porque a partir de ahí domina el costo O(N)
   de armar las listas de vecinos, que no depende de M. O sea: el "M óptimo" no es un valor
   puntual sino una meseta; cualquier M entre 8 y 13 es equivalente dentro del error, y M=13 es el
   que minimiza comparaciones.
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
<<<<<<< HEAD
    --Ns 10,25,50,100,200,400,600,800,1000,1067 --L 20 --M 13 --rc 1 --reps 100 \
=======
    --Ns 100,250,500,1000,1500,2000,2200,4000,6000,10000 --L 20 --M 10 --rc 1 --reps 1000 \
>>>>>>> 7ae0326 (readmechanges)
    --outCsv output/bench_n_fixedL.csv
```
(`--M` es el M óptimo que encontraste en el punto 3.)

4.2, con densidad fija — elegí un valor de la columna `density` que te haya quedado en el CSV de
4.1, e incrementá L junto con N para mantenerla:
```bash
<<<<<<< HEAD
java -cp out sim.app.NSweepBenchmark --mode fixedDensity --scaleM true \
    --Ns 10,25,50,100,200,400,600,800,1000,1067 --density 1.0 --M 13 --L 20 --rc 1 --reps 100 \
=======
java -cp out sim.app.NSweepBenchmark --mode fixedDensity \
    --Ns 100,250,500,1000,1500,2000,2200,4000,6000,10000 --density 1.25 --M 10 --rc 1 --reps 1000 \
>>>>>>> 7ae0326 (readmechanges)
    --outCsv output/bench_n_fixedDensity.csv
```

`--scaleM true` recalcula M en cada N para mantener el **tamaño de celda** que implicaba
`--M 13` con `--L 20` (1.538), en lugar de dejar M literalmente en 13. Hace falta por dos razones,
las dos consecuencia de que en 4.2 L crece con N:

- Con M fijo en 13, `L/M > rc + 2*rMax` exige `L > 19.76`, o sea `N > 390` con densidad 1: los N
  chicos se saltean enteros y el barrido arranca en N=400, cuando el punto 4 pide al menos 10
  valores desde N=10.
- Con M fijo, la celda `L/M` crece con N, así que la cantidad de partículas por celda crece y los
  pares candidatos crecen como N²: la búsqueda se degrada hacia fuerza bruta justo en el caso que
  4.2 quiere mostrar. Medido con densidad 1: los pares candidatos van de 3970 (N=400) a 216423
  (N=3000) con M fijo — 7,5x más N, 55x más trabajo — contra 3970 → 31213 con `--scaleM true`, que
  es 7,9x, o sea lineal.

El óptimo del punto 3 es en realidad un tamaño de celda; M solo lo nombra para un L en particular,
así que al cambiar L lo que se conserva es la celda. Si querés mostrar igual la variante literal
(M fijo en 13), corré el mismo comando sin `--scaleM` y superponé las tres curvas.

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

