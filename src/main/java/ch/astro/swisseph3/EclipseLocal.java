package ch.astro.swisseph3;

/** Eclipse or occultation seen from one place (manual chapter 8). Times in UT. */
public final class EclipseLocal {
  /** Eclipse type, SE_ECL_* bits. */
  public final int flags;
  /** tret[0] time of maximum, [1] first contact ... (10 values, manual 8). */
  public final double[] tret;
  /** Attributes: magnitude, obscuration, ... (20 values, manual 8). */
  public final double[] attr;
  EclipseLocal(int flags, double[] tret, double[] attr) {
    this.flags = flags;
    this.tret = tret;
    this.attr = attr;
  }
}
