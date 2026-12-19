package ch.astro.swisseph3;

/** Result of {@link Context#calcUt} and {@link Context#calc}. */
public final class Calc {
  /**
   * The 6 values of the C array xx: longitude, latitude, distance, and their
   * speeds (or the equatorial / cartesian values, by the flags).
   */
  public final double[] xx;
  /** Return flag of the C function (the flags actually used). */
  public final int retflag;
  /** Warning text of serr (e.g. fallback to another ephemeris), or null. */
  public final String warning;
  Calc(double[] xx, int retflag, String warning) {
    this.xx = xx;
    this.retflag = retflag;
    this.warning = warning;
  }
  public double longitude() {
    return xx[0];
  }
  public double latitude() {
    return xx[1];
  }
  public double distance() {
    return xx[2];
  }
  public double longitudeSpeed() {
    return xx[3];
  }
}
