package sim.core;

/** The shape used in this TP: a disk of a given radius. */
public final class CircleShape implements Shape {

    private final double radius;

    public CircleShape(double radius) {
        if (radius < 0) {
            throw new IllegalArgumentException("radius must be >= 0");
        }
        this.radius = radius;
    }

    public double getRadius() {
        return radius;
    }

    @Override
    public double effectiveRadius() {
        return radius;
    }
}
