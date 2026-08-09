import argparse
import re
import sys

import matplotlib.pyplot as plt
import numpy as np
from matplotlib.patches import Circle, Rectangle

COLOR_DEFAULT = "#8fa8c9"
COLOR_SELECTED = "#d62728"
COLOR_NEIGHBOR = "#ff9d1a"
EDGE_COLOR = "black"


def parse_static(path):
    """Devuelve (N, L, radii, properties). radii/properties son arrays 1-indexados por posicion (indice 0 = particula id 1)."""
    with open(path) as f:
        tokens = [line.strip() for line in f if line.strip()]

    n = int(float(tokens[0]))
    l = float(tokens[1])

    radii = np.empty(n)
    properties = np.empty(n)
    for i in range(n):
        parts = tokens[2 + i].split()
        radii[i] = float(parts[0])
        properties[i] = float(parts[1]) if len(parts) > 1 else np.nan

    return n, l, radii, properties


def parse_dynamic(path, n):
    """Devuelve dict {tiempo: (positions Nx2, velocities Nx2 o None)} leyendo todos los bloques.

    Cada linea de particula puede traer 2 columnas (x y) o 4 (x y vx vy); si el bloque no trae
    velocidades, ese bloque devuelve velocities=None.
    """
    with open(path) as f:
        tokens = [line.strip() for line in f if line.strip()]

    blocks = {}
    i = 0
    while i < len(tokens):
        t = float(tokens[i])
        i += 1
        positions = np.empty((n, 2))
        velocities = np.empty((n, 2))
        has_velocity = True
        for p in range(n):
            values = [float(v) for v in tokens[i].split()]
            positions[p] = (values[0], values[1])
            if len(values) >= 4:
                velocities[p] = (values[2], values[3])
            else:
                has_velocity = False
            i += 1
        blocks[t] = (positions, velocities if has_velocity else None)

    return blocks


def parse_neighbors(path):
    """Devuelve dict {id: [ids vecinos]} (ids 1-indexados).

    Cada linea representa una particula: el primer numero es su id y el resto (si los hay) son
    sus vecinos. Acepta tanto "[id id1 id2]" (formato tentativo del enunciado, con corchetes y
    espacios) como "id,id1,id2" sin corchetes (formato real de catedra, donde ademas la coma
    separa el id de sus vecinos). Una linea con un unico numero significa que esa particula no
    tiene vecinos.

    El resultado se simetriza: si el archivo solo lista cada par una vez (p.ej. la fila de 16
    incluye a 30 pero la fila de 30 no llegara a incluir a 16), se completa la relacion inversa,
    ya que "estar a distancia < rc" es una relacion simetrica.
    """
    neighbors = {}

    def add(a, b):
        bucket = neighbors.setdefault(a, [])
        if b not in bucket:
            bucket.append(b)

    with open(path) as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            cleaned = line.strip("[]")
            ids = [int(v) for v in re.split(r"[,\s]+", cleaned) if v]
            if not ids:
                continue
            pid, *neigh_ids = ids
            neighbors.setdefault(pid, [])
            for nid in neigh_ids:
                add(pid, nid)
                add(nid, pid)

    return neighbors


def resolve_time(blocks, requested_time):
    if requested_time is not None:
        if requested_time in blocks:
            return requested_time
        # tolerancia a error de punto flotante en la comparacion
        for t in blocks:
            if abs(t - requested_time) < 1e-9:
                return t
        available = ", ".join(str(t) for t in sorted(blocks))
        raise SystemExit(
            f"--time {requested_time} no encontrado en el archivo dinamico. "
            f"Tiempos disponibles: {available}"
        )

    if len(blocks) == 1:
        return next(iter(blocks))

    available = ", ".join(str(t) for t in sorted(blocks))
    raise SystemExit(
        f"El archivo dinamico tiene varios bloques de tiempo ({available}); "
        f"especifica cual usar con --time"
    )


class NeighborViewer:
    def __init__(self, n, l, radii, positions, neighbors, initial_id=None):
        self.n = n
        self.l = l
        self.positions = positions
        self.neighbors = neighbors
        self.selected = None

        self.fig, self.ax = plt.subplots(figsize=(7, 7))
        self.ax.set_aspect("equal")
        self.ax.set_xlim(-0.5, l + 0.5)
        self.ax.set_ylim(-0.5, l + 0.5)
        self.ax.add_patch(
            Rectangle((0, 0), l, l, fill=False, edgecolor="black", linewidth=1.2)
        )

        self.circles = {}
        for idx in range(n):
            pid = idx + 1
            x, y = positions[idx]
            circle = Circle(
                (x, y), radii[idx], facecolor=COLOR_DEFAULT, edgecolor=EDGE_COLOR, linewidth=0.5
            )
            self.ax.add_patch(circle)
            self.circles[pid] = circle

        legend_handles = [
            Circle((0, 0), 1, facecolor=COLOR_SELECTED, edgecolor=EDGE_COLOR, label="Seleccionada"),
            Circle((0, 0), 1, facecolor=COLOR_NEIGHBOR, edgecolor=EDGE_COLOR, label="Vecina"),
            Circle((0, 0), 1, facecolor=COLOR_DEFAULT, edgecolor=EDGE_COLOR, label="Otra"),
        ]
        self.ax.legend(handles=legend_handles, loc="upper right", fontsize=8)

        self.fig.canvas.mpl_connect("button_press_event", self._on_click)

        if initial_id is not None:
            self.select(initial_id)
        else:
            self._update_title()

    def _update_title(self):
        if self.selected is None:
            self.ax.set_title(f"N={self.n}, L={self.l}  (click una particula)")
        else:
            n_neigh = len(self.neighbors.get(self.selected, []))
            self.ax.set_title(
                f"N={self.n}, L={self.l}  |  particula {self.selected}: {n_neigh} vecinos"
            )

    def select(self, pid):
        if pid not in self.circles:
            print(f"id {pid} fuera de rango, se ignora", file=sys.stderr)
            return

        if self.selected is not None:
            self.circles[self.selected].set_facecolor(COLOR_DEFAULT)
            for nid in self.neighbors.get(self.selected, []):
                if nid in self.circles:
                    self.circles[nid].set_facecolor(COLOR_DEFAULT)

        self.selected = pid
        for nid in self.neighbors.get(pid, []):
            if nid in self.circles:
                self.circles[nid].set_facecolor(COLOR_NEIGHBOR)
        self.circles[pid].set_facecolor(COLOR_SELECTED)

        self._update_title()
        self.fig.canvas.draw_idle()

    def _on_click(self, event):
        if event.inaxes != self.ax or event.xdata is None:
            return

        click = np.array([event.xdata, event.ydata])
        dists = np.linalg.norm(self.positions - click, axis=1)
        nearest_idx = int(np.argmin(dists))
        self.select(nearest_idx + 1)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--static", required=True, help="archivo estatico (N, L, radios)")
    parser.add_argument("--dynamic", required=True, help="archivo dinamico (posiciones/velocidades)")
    parser.add_argument("--neighbors", required=True, help="archivo de salida de vecinos del CIM")
    parser.add_argument("--id", type=int, default=None, help="id de particula inicial a resaltar")
    parser.add_argument(
        "--time", type=float, default=None, help="tiempo del archivo dinamico a graficar"
    )
    parser.add_argument("--output", default=None, help="ruta para guardar la figura inicial como PNG")
    args = parser.parse_args()

    n, l, radii, _properties = parse_static(args.static)
    dynamic_blocks = parse_dynamic(args.dynamic, n)
    neighbors = parse_neighbors(args.neighbors)

    t = resolve_time(dynamic_blocks, args.time)
    positions, _velocities = dynamic_blocks[t]

    viewer = NeighborViewer(n, l, radii, positions, neighbors, initial_id=args.id)

    if args.output:
        viewer.fig.savefig(args.output, dpi=150)
        print(f"Figura guardada en {args.output}")

    plt.show()


if __name__ == "__main__":
    main()
