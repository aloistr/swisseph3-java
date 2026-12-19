package ch.astro.swisseph3;

/** Time of an eclipse or occultation found by a global search (manual chapter 8). Times in UT. */
public final class EclipseWhen {
  /** Eclipse type, SE_ECL_* bits (0 if nothing found, where the C function allows it). */
  public final int flags;
  /** tret[0] time of maximum, then contacts etc. (10 values, manual 8). */
  public final double[] tret;
  EclipseWhen(int flags, double[] tret) {
    this.flags = flags;
    this.tret = tret;
  }
}
