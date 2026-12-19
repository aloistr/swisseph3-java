package ch.astro.swisseph3;

/** Result of {@link Context#utcToJd}: Julian days in TT and UT1. */
public final class UtcJd {
  public final double jdTt;
  public final double jdUt1;
  UtcJd(double jdTt, double jdUt1) {
    this.jdTt = jdTt;
    this.jdUt1 = jdUt1;
  }
}
