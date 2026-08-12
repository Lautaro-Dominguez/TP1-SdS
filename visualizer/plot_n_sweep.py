"""TP1, punto 4: grafica tiempo de busqueda de vecinos vs N, superponiendo la curva de L fija
(punto 4.1, "densidad libre") con la de densidad fija (punto 4.2), a partir de los CSV que
escribe sim.app.NSweepBenchmark. N en escala logaritmica, tiempo (ms) en escala lineal.

Opcionalmente superpone tambien la curva de fuerza bruta (sim.app.NSweepBenchmark --algorithm
bruteforce), para comparar contra el Cell Index Method.
"""
import argparse
import csv

import matplotlib.pyplot as plt


def read_csv(path):
    with open(path) as f:
        rows = list(csv.DictReader(f))
    points = [(int(r["N"]), float(r["meanMs"]), float(r["stdDevMs"])) for r in rows]
    points.sort(key=lambda t: t[0])
    if not rows:
        return points, None, None, None
    ms = sorted({int(r["M"]) for r in rows})
    # M puede variar fila a fila (NSweepBenchmark --scaleM true, que mantiene el tamano de celda
    # constante mientras L crece); en ese caso lo que identifica a la serie es la celda, no M.
    if len(ms) == 1:
        m_label = f"M={ms[0]}"
    else:
        cells = [float(r["cellSize"]) for r in rows] if "cellSize" in rows[0] else []
        cell = f", celda≈{sum(cells) / len(cells):.2f}" if cells else ""
        m_label = f"M={ms[0]}..{ms[-1]}{cell}"
    return points, m_label, float(rows[0]["L"]), float(rows[0]["density"])


def read_bruteforce_csv(path):
    with open(path) as f:
        rows = list(csv.DictReader(f))
    points = [(int(r["N"]), float(r["meanMs"]), float(r["stdDevMs"])) for r in rows]
    points.sort(key=lambda t: t[0])
    return points


def plot_series(ax, points, label, marker):
    ns = [p[0] for p in points]
    means = [p[1] for p in points]
    stds = [p[2] for p in points]
    ax.errorbar(ns, means, yerr=stds, marker=marker, capsize=3, label=label)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--fixedL", required=True, help="CSV de --mode fixedL (punto 4.1, densidad libre)")
    parser.add_argument("--fixedDensity", default=None,
                         help="CSV de --mode fixedDensity (punto 4.2, densidad fija) - opcional")
    parser.add_argument("--bruteForce", default=None,
                         help="CSV de --algorithm bruteforce (para comparar contra el CIM) - opcional")
    parser.add_argument("--output", default=None, help="ruta para guardar la figura como PNG")
    parser.add_argument("--ymax", type=float, default=None, help="limite superior del eje Y (ms), para comparar contra otra escala")
    args = parser.parse_args()

    points, m_label, l, _density = read_csv(args.fixedL)
    if not points:
        raise SystemExit(
            f"{args.fixedL} no tiene filas de datos - probablemente el M usado no era valido "
            "para ningun N de ese barrido (revisa los mensajes de 'se omite' que imprimio "
            "NSweepBenchmark)")

    fig, ax = plt.subplots(figsize=(9, 6))
    plot_series(ax, points, f"densidad libre (L={l:g}, {m_label})", "o")

    if args.fixedDensity:
        points_fd, m_label_fd, _l_fd, density_fd = read_csv(args.fixedDensity)
        if not points_fd:
            raise SystemExit(
                f"{args.fixedDensity} no tiene filas de datos - probablemente el M usado no era "
                "valido para ningun N de ese barrido (revisa los mensajes de 'se omite' que "
                "imprimio NSweepBenchmark)")
        plot_series(ax, points_fd, f"densidad fija (ρ={density_fd:g}, {m_label_fd})", "s")

    if args.bruteForce:
        points_bf = read_bruteforce_csv(args.bruteForce)
        if not points_bf:
            raise SystemExit(f"{args.bruteForce} no tiene filas de datos")
        plot_series(ax, points_bf, "fuerza bruta", "^")

    ax.set_xscale("log")
    if args.ymax is not None:
        ax.set_ylim(0, args.ymax)

    ax.set_xlabel("N")
    ax.set_ylabel("tiempo (ms)")
    ax.set_title("Tiempo de busqueda de vecinos vs N — puntos 4.1 y 4.2")
    ax.legend()
    ax.grid(True, which="both", alpha=0.3)

    if args.output:
        fig.savefig(args.output, dpi=150)
        print(f"Figura guardada en {args.output}")
    else:
        plt.show()


if __name__ == "__main__":
    main()
