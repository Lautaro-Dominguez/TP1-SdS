package sim.generation;

import sim.core.Particle;
import sim.core.Space;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal uniform grid used ONLY to speed up "is there an already-placed particle near this
 * candidate point" queries while generating the initial configuration.
 *
 * This is intentionally a separate, simpler thing from the Cell Index Method a teammate will
 * implement for neighbor search: it doesn't take rc, it doesn't build a neighbor list, and its
 * cell size comes from 2*rMax rather than rc. It exists purely so that placing a few thousand
 * non-overlapping particles doesn't degrade into an O(N^2) rejection loop. Conceptually it's the
 * same trick as CIM (bin particles into cells, only look at nearby cells) applied to a different
 * problem (insertion + overlap query instead of exhaustive pairwise neighbor listing) - which is
 * exactly the kind of "this pattern will show up again" reuse the assignment was pointing at.
 */
final class SpatialHashGrid {

    private final double cellWidth;
    private final double cellHeight;
    private final int cols;
    private final int rows;
    private final double originX;
    private final double originY;
    private final boolean periodic;
    private final Map<Long, List<Particle>> cells = new HashMap<>();

    SpatialHashGrid(Space space, double cellSize) {
        double[] box = space.boundingBox(); // {xMin, xMax, yMin, yMax}
        this.originX = box[0];
        this.originY = box[2];
        this.periodic = space.isPeriodic();

        double width = box[1] - box[0];
        double height = box[3] - box[2];

        if (periodic) {
            // Periodic wraparound treats column cols-1 as adjacent to column 0. If the grid
            // doesn't tile the domain evenly (width isn't a multiple of cellSize), that seam
            // glues together two cells whose real wrapped separation is less than cellSize,
            // while their *index* distance is 2 - outside the ringWidth=1 Moore neighborhood
            // nearby() checks. Sizing cells as width/cols (floor -> cols*cellWidth == width
            // exactly, and cellWidth >= cellSize) removes the seam instead of papering over it.
            this.cols = Math.max(1, (int) Math.floor(width / cellSize));
            this.rows = Math.max(1, (int) Math.floor(height / cellSize));
            this.cellWidth = width / this.cols;
            this.cellHeight = height / this.rows;
        } else {
            // No wraparound seam to worry about: it's fine for the last row/column to be a
            // shorter leftover cell, so cols/rows just need to cover the domain (ceil).
            this.cols = Math.max(1, (int) Math.ceil(width / cellSize));
            this.rows = Math.max(1, (int) Math.ceil(height / cellSize));
            this.cellWidth = cellSize;
            this.cellHeight = cellSize;
        }
    }

    void insert(Particle p) {
        int cx = clampOrWrapCol(col(p.getPosition().x));
        int cy = clampOrWrapRow(row(p.getPosition().y));
        cells.computeIfAbsent(key(cx, cy), k -> new ArrayList<>()).add(p);
    }

    /** Particles in the (2*ringWidth+1)^2 block of cells around (x, y). ringWidth=1 -> Moore neighborhood. */
    List<Particle> nearby(double x, double y, int ringWidth) {
        List<Particle> result = new ArrayList<>();
        int cx = col(x);
        int cy = row(y);
        for (int dx = -ringWidth; dx <= ringWidth; dx++) {
            int nx = cx + dx;
            if (!periodic && (nx < 0 || nx >= cols)) continue;
            nx = Math.floorMod(nx, cols);
            for (int dy = -ringWidth; dy <= ringWidth; dy++) {
                int ny = cy + dy;
                if (!periodic && (ny < 0 || ny >= rows)) continue;
                ny = Math.floorMod(ny, rows);
                List<Particle> bucket = cells.get(key(nx, ny));
                if (bucket != null) result.addAll(bucket);
            }
        }
        return result;
    }

    private long key(int cx, int cy) { return (long) cx * 1_000_000L + cy; }

    private int col(double x) { return (int) Math.floor((x - originX) / cellWidth); }

    private int row(double y) { return (int) Math.floor((y - originY) / cellHeight); }

    private int clampOrWrapCol(int c) {
        return periodic ? Math.floorMod(c, cols) : Math.max(0, Math.min(cols - 1, c));
    }

    private int clampOrWrapRow(int r) {
        return periodic ? Math.floorMod(r, rows) : Math.max(0, Math.min(rows - 1, r));
    }
}
