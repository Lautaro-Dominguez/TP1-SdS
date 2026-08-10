"""TP1, punto 4: grafica tiempo de busqueda de vecinos vs N, superponiendo la curva de L fija
(punto 4.1, "densidad libre") con la de densidad fija (punto 4.2), a partir de los CSV que
escribe sim.app.NSweepBenchmark. Log-log: N abarca dos ordenes de magnitud (10 a ~1000+) y el
tiempo tambien varia en varios ordenes de magnitud en ese rango.
"""
import argparse
import csv

import matplotlib.pyplot as plt


def read_csv(path):
    points = []
    with open(path) as f:
        for row in csv.DictReader(f):
            points.append((int(row["N"]), float(row["meanMs"]), float(row["stdDevMs"])))
    points.sort(key=lambda t: t[0])
    return points


def plot_series(ax, points, label, marker):
    ns = [p[0] for p in points]
    means = [p[1] for p in points]
    stds = [p[2] for p in points]
    ax.errorbar(ns, means, yerr=stds, marker=marker, capsize=3, label=label)
    return ns, means


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--fixedL", required=True, help="CSV de --mode fixedL (punto 4.1, densidad libre)")
    parser.add_argument("--fixedDensity", default=None,
                         help="CSV de --mode fixedDensity (punto 4.2, densidad fija) - opcional")
    parser.add_argument("--output", default=None, help="ruta para guardar la figura como PNG")
    args = parser.parse_args()

    fig, ax = plt.subplots(figsize=(7, 5))

    plot_series(ax, read_csv(args.fixedL), "L fija (densidad libre)", "o")

    if args.fixedDensity:
        plot_series(ax, read_csv(args.fixedDensity), "densidad fija", "s")

    ax.set_xscale("log")
    ax.set_yscale("log")

    ax.set_xlabel("N")
    ax.set_ylabel("tiempo de busqueda de vecinos (ms)")
    ax.set_title("Cell Index Method: tiempo vs N")
    ax.legend()
    ax.grid(True, which="both", alpha=0.3)

    if args.output:
        fig.savefig(args.output, dpi=150)
        print(f"Figura guardada en {args.output}")
    else:
        plt.show()


if __name__ == "__main__":
    main()
