package ch.astro.swisseph3;

/** Geographic position of the maximum of an eclipse or occultation (manual chapter 8). */
public final class EclipseWhere {
  /** Eclipse type, SE_ECL_* bits. */
  public final int flags;
  /** geopos[0] longitude, [1] latitude of the maximum, [2..9] limits of umbra and penumbra (10 values). */
  public final double[] geopos;
  /** Attributes (20 values, manual 8). */
  public final double[] attr;
  EclipseWhere(int flags, double[] geopos, double[] attr) {
    this.flags = flags;
    this.geopos = geopos;
    this.attr = attr;
  }
}
