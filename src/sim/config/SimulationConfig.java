package sim.config;

/**
 * Single source of truth for every hyperparameter of the simulation (N, L, M, rc, radius
 * distribution bounds, boundary condition, RNG seed, output location). Generation only
 * actually *uses* N, L, rMin, rMax, periodic and seed - M and rc are carried through anyway so
 * this one object can be handed off as-is to whoever implements the Cell Index Method, instead
 * of every stage of the pipeline re-parsing its own copy of the same command-line arguments.
 */
public final class SimulationConfig {

    public final int n;
    public final double l;
    public final int m;
    public final double rc;
    public final double rMin;
    public final double rMax;
    public final boolean periodic;
    public final long seed;
    public final String outputDir;

    public SimulationConfig(int n, double l, int m, double rc, double rMin, double rMax,
                             boolean periodic, long seed, String outputDir) {
        this.n = n;
        this.l = l;
        this.m = m;
        this.rc = rc;
        this.rMin = rMin;
        this.rMax = rMax;
        this.periodic = periodic;
        this.seed = seed;
        this.outputDir = outputDir;
    }

    /**
     * Modified Cell Index Method criterion for non-punctual particles.
     *
     * With point particles, checking only the Moore neighborhood (adjacent cells) is correct
     * as long as cellSize = L/M > rc, because two particles closer than rc must then fall
     * within one cell of each other.
     *
     * With particles that have radius, "distance" for the neighbor criterion is border-to-border,
     * not center-to-center: two particles are neighbors when centerDistance - ri - rj < rc, i.e.
     * centerDistance < rc + ri + rj. The worst case (a particle's *border* poking into a cell
     * that its *center* isn't in) happens when both radii are as large as possible, so the grid
     * has to be built for centerDistance < rc + 2*rMax. That's why the criterion becomes
     * L/M > rc + 2*rMax instead of L/M > rc.
     */
    public double minCellSize() {
        return rc + 2 * rMax;
    }

    /** Largest M for which the modified criterion above still holds. */
    public int maxValidM() {
        return (int) Math.floor(l / minCellSize());
    }
}
