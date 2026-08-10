package sim.neighbors;

import sim.core.Particle;
import sim.core.Space;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Cell Index Method: bins particles into an M x M grid over the space and, for each particle,
 * only checks candidates in its own cell plus the 8 surrounding ones (wrapped for periodic
 * spaces, clipped at the walls otherwise) instead of every other particle.
 *
 * M=1 degenerates to a single cell containing everyone - i.e. brute force, which is exactly what
 * the M-sweep in the assignment's point 3 starts from, so no separate brute-force class is
 * needed.
 *
 * This is only correct when the cell size is large enough that two particles closer than rc
 * (border to border) can never end up more than one cell apart: cellSize > rc + 2*rMax (see
 * SimulationConfig#minCellSize for the point-particle-vs-radius derivation). findNeighbors checks
 * this against the actual particles it receives - not just a configured upper bound - and throws
 * rather than silently returning a wrong answer, per the assignment's "si M supera el máximo
 * permitido, debe dar un error".
 */
public final class CellIndexMethod implements NeighborFinder {

    private final int m;

    public CellIndexMethod(int m) {
        if (m < 1) {
            throw new IllegalArgumentException("M must be >= 1");
        }
        this.m = m;
    }

    @Override
    public Map<Integer, List<Integer>> findNeighbors(Space space, List<Particle> particles, double rc) {
        double[] box = space.boundingBox();
        double width = box[1] - box[0];
        double height = box[3] - box[2];
        double cellWidth = width / m;
        double cellHeight = height / m;

        double maxRadius = 0.0;
        for (Particle p : particles) {
            maxRadius = Math.max(maxRadius, p.getShape().effectiveRadius());
        }
        double minCellSize = rc + 2 * maxRadius;
        if (cellWidth <= minCellSize || cellHeight <= minCellSize) {
            int maxM = (int) Math.floor(Math.min(width, height) / minCellSize);
            throw new IllegalArgumentException(String.format(
                "M=%d es demasiado alto: el tamaño de celda resultante (%.4f) no supera "
                + "rc + 2*rMax (%.4f), por lo que se podrían perder vecinos. El M máximo válido "
                + "para estas partículas es %d.",
                m, Math.min(cellWidth, cellHeight), minCellSize, maxM));
        }

        boolean periodic = space.isPeriodic();
        Map<Long, List<Particle>> cells = new HashMap<>();
        Map<Integer, int[]> cellOf = new HashMap<>();

        for (Particle p : particles) {
            int cx = clamp(index(p.getPosition().x, box[0], cellWidth), m, periodic);
            int cy = clamp(index(p.getPosition().y, box[2], cellHeight), m, periodic);
            cells.computeIfAbsent(key(cx, cy), k -> new ArrayList<>()).add(p);
            cellOf.put(p.getId(), new int[] {cx, cy});
        }

        Map<Integer, Set<Integer>> neighborSets = new LinkedHashMap<>();
        for (Particle p : particles) {
            neighborSets.put(p.getId(), new LinkedHashSet<>());
        }

        for (Particle p : particles) {
            int[] home = cellOf.get(p.getId());
            int cx = home[0];
            int cy = home[1];

            Set<Long> visited = new HashSet<>();
            for (int dx = -1; dx <= 1; dx++) {
                int nx = cx + dx;
                if (periodic) {
                    nx = Math.floorMod(nx, m);
                } else if (nx < 0 || nx >= m) {
                    continue;
                }
                for (int dy = -1; dy <= 1; dy++) {
                    int ny = cy + dy;
                    if (periodic) {
                        ny = Math.floorMod(ny, m);
                    } else if (ny < 0 || ny >= m) {
                        continue;
                    }

                    long k = key(nx, ny);
                    if (!visited.add(k)) continue; // small M under wraparound can revisit a cell

                    for (Particle q : cells.getOrDefault(k, List.of())) {
                        if (q.getId() == p.getId()) continue;
                        if (p.borderDistanceTo(q, space) < rc) {
                            neighborSets.get(p.getId()).add(q.getId());
                            neighborSets.get(q.getId()).add(p.getId());
                        }
                    }
                }
            }
        }

        Map<Integer, List<Integer>> result = new LinkedHashMap<>();
        for (Particle p : particles) {
            List<Integer> ids = new ArrayList<>(neighborSets.get(p.getId()));
            ids.sort(null);
            result.put(p.getId(), ids);
        }
        return result;
    }

    private static int index(double coord, double origin, double cellSize) {
        return (int) Math.floor((coord - origin) / cellSize);
    }

    private static int clamp(int idx, int m, boolean periodic) {
        return periodic ? Math.floorMod(idx, m) : Math.max(0, Math.min(m - 1, idx));
    }

    private static long key(int cx, int cy) {
        return (long) cx * 1_000_000L + cy;
    }
}
