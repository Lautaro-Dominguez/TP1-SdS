"""TP1, punto 3: grafica tiempo de busqueda de vecinos vs M, para uno o mas N, con barras de
error (desvio estandar) a partir del CSV que escribe sim.app.MSweepBenchmark. Usa escala
logaritmica en el eje que corresponda si los datos abarcan mas de una decada.
"""
import argparse
import csv
from collections import defaultdict

import matplotlib.pyplot as plt


def read_csv(path):
    by_n = defaultdict(list)
    with open(path) as f:
        for row in csv.DictReader(f):
            n = int(row["N"])
            by_n[n].append((int(row["M"]), float(row["meanMs"]), float(row["stdDevMs"])))
    for n in by_n:
        by_n[n].sort(key=lambda t: t[0])
    return by_n


def spans_orders_of_magnitude(values, threshold=10):
    positive = [v for v in values if v > 0]
    if len(positive) < 2:
        return False
    return max(positive) / min(positive) >= threshold


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--csv", required=True, help="CSV generado por sim.app.MSweepBenchmark")
    parser.add_argument("--output", default=None, help="ruta para guardar la figura como PNG")
    args = parser.parse_args()

    data = read_csv(args.csv)
    if not data:
        raise SystemExit(f"{args.csv} no tiene filas")

    fig, ax = plt.subplots(figsize=(7, 5))
    all_times = []

    for n, points in sorted(data.items()):
        ms = [p[0] for p in points]
        means = [p[1] for p in points]
        stds = [p[2] for p in points]
        all_times.extend(means)
        ax.errorbar(ms, means, yerr=stds, marker="o", capsize=3, label=f"N={n}")

        best_m, best_mean, _ = min(points, key=lambda t: t[1])
        print(f"N={n}: M optimo sugerido = {best_m} (mean={best_mean:.4f} ms)")

    if spans_orders_of_magnitude(all_times):
        ax.set_yscale("log")

    ax.set_xlabel("M")
    ax.set_ylabel("tiempo de busqueda de vecinos (ms)")
    ax.set_title("Cell Index Method: tiempo vs M")
    ax.legend()
    ax.grid(True, which="both", alpha=0.3)

    if args.output:
        fig.savefig(args.output, dpi=150)
        print(f"Figura guardada en {args.output}")
    else:
        plt.show()


if __name__ == "__main__":
    main()
