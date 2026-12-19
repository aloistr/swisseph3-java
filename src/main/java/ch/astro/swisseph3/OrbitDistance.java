package ch.astro.swisseph3;

/** Result of {@link Context#orbitMaxMinTrueDistance}: distances from the Earth in AU. */
public final class OrbitDistance {
  public final double max;
  public final double min;
  /** Current true distance. */
  public final double trueDistance;
  OrbitDistance(double max, double min, double trueDistance) {
    this.max = max;
    this.min = min;
    this.trueDistance = trueDistance;
  }
}
