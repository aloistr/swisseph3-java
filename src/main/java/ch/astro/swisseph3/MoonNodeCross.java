package ch.astro.swisseph3;

/** Result of {@link Context#mooncrossNode} and {@link Context#mooncrossNodeUt}. */
public final class MoonNodeCross {
  /** Julian day of the crossing (TT or UT, as the function). */
  public final double jd;
  /** Longitude of the Moon at the crossing. */
  public final double lon;
  /** Latitude of the Moon at the crossing. */
  public final double lat;
  MoonNodeCross(double jd, double lon, double lat) {
    this.jd = jd;
    this.lon = lon;
    this.lat = lat;
  }
}
