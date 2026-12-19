package ch.astro.swisseph3;

/** Attributes of an eclipse at a given time (manual chapter 8). */
public final class EclipseAttr {
  /** Eclipse type, SE_ECL_* bits (0 if no eclipse at that time). */
  public final int flags;
  /** Attributes (20 values, manual 8). */
  public final double[] attr;
  EclipseAttr(int flags, double[] attr) {
    this.flags = flags;
    this.attr = attr;
  }
}
