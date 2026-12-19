package ch.astro.swisseph3;

/**
 * House cusps and angles of {@link Context#houses}, C numbering as in all
 * Swiss Ephemeris bindings: cusps[1] = house 1 .. cusps[12] = house 12,
 * cusps[0] = 0 (13 elements; 37 for house system 'G', Gauquelin sectors).
 * ascmc: [SE_ASC] Ascendant, [SE_MC] MC, [SE_ARMC] ARMC, [SE_VERTEX] Vertex,
 * ... (10 elements, manual swephprg3 chapter on swe_houses()).
 */
public final class Houses {
  public final double[] cusps;
  public final double[] ascmc;
  /** Speeds of the cusps (same numbering), null if not computed. */
  public final double[] cuspSpeed;
  /** Speeds of ascmc, null if not computed. */
  public final double[] ascmcSpeed;
  /**
   * True if the library could not compute the house system asked (e.g.
   * Placidus or Koch beyond the polar circle) and returned Porphyry cusps
   * instead (C return code ERR; manual: "the house functions return error but
   * nevertheless provide Porphyry house cusps"). Same as serust.
   */
  public final boolean porphyryFallback;
  /** Text of serr (swe_houses_ex2 only), or null. */
  public final String warning;
  Houses(double[] cusps, double[] ascmc, double[] cuspSpeed, double[] ascmcSpeed, boolean porphyryFallback, String warning) {
    this.cusps = cusps;
    this.ascmc = ascmc;
    this.cuspSpeed = cuspSpeed;
    this.ascmcSpeed = ascmcSpeed;
    this.porphyryFallback = porphyryFallback;
    this.warning = warning;
  }
}
