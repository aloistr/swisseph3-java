package ch.astro.swisseph3;

/** Nodes and apsides of a body (swe_nod_aps): four positions of 6 doubles each, like xx of swe_calc. */
public final class NodAps {
  /** Ascending node. */
  public final double[] asc;
  /** Descending node. */
  public final double[] dsc;
  /** Perihelion. */
  public final double[] peri;
  /** Aphelion (or second focal point with SE_NODBIT_FOPOINT). */
  public final double[] aphe;
  /** Warning text of the library, or null. */
  public final String warning;
  NodAps(double[] asc, double[] dsc, double[] peri, double[] aphe, String warning) {
    this.asc = asc;
    this.dsc = dsc;
    this.peri = peri;
    this.aphe = aphe;
    this.warning = warning;
  }
}
