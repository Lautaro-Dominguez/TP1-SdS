"""TP1, punto 4: grafica tiempo de busqueda de vecinos vs N, superponiendo la curva de L fija
(punto 4.1, "densidad libre") con la de densidad fija (punto 4.2), a partir de los CSV que
escribe sim.app.NSweepBenchmark. Usa escala logaritmica en el eje que corresponda si los datos
abarcan mas de una decada.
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


def spans_orders_of_magnitude(values, threshold=10):
    positive = [v for v in values if v > 0]
    if len(positive) < 2:
        return False
    return max(positive) / min(positive) >= threshold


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
    all_x, all_y = [], []

    ns, means = plot_series(ax, read_csv(args.fixedL), "L fija (densidad libre)", "o")
    all_x.extend(ns)
    all_y.extend(means)

    if args.fixedDensity:
        ns, means = plot_series(ax, read_csv(args.fixedDensity), "densidad fija", "s")
        all_x.extend(ns)
        all_y.extend(means)

    if spans_orders_of_magnitude(all_x):
        ax.set_xscale("log")
    if spans_orders_of_magnitude(all_y):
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
