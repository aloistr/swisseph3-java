package ch.astro.swisseph3;

/** Result of {@link Context#fixstarMag} and {@link Context#fixstar2Mag}. */
public final class StarMag {
  /** Star name as returned by the library. */
  public final String name;
  /** Visual magnitude. */
  public final double mag;
  StarMag(String name, double mag) {
    this.name = name;
    this.mag = mag;
  }
}
