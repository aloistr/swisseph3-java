package ch.astro.swisseph3;

/** Result of {@link Context#splitDeg}: degrees, minutes, seconds, sign (or nakshatra). */
public final class SplitDeg {
  public final int deg;
  public final int min;
  public final int sec;
  /** Fraction of the second (seconds with fraction, by the round flags). */
  public final double secfr;
  /** Sign 0..11 (or nakshatra 0..26), if a zodiacal/nakshatra flag was given. */
  public final int sign;
  SplitDeg(int deg, int min, int sec, double secfr, int sign) {
    this.deg = deg;
    this.min = min;
    this.sec = sec;
    this.secfr = secfr;
    this.sign = sign;
  }
}
