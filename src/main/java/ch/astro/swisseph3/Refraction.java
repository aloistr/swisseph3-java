package ch.astro.swisseph3;

/** Result of {@link SwissEph3#refracExtended} (manual 8.16). */
public final class Refraction {
  /** Converted altitude (return value of swe_refrac_extended). */
  public final double value;
  /** dret: [0] true altitude, [1] apparent altitude, [2] refraction, [3] dip of the horizon. */
  public final double[] dret;
  Refraction(double value, double[] dret) {
    this.value = value;
    this.dret = dret;
  }
}
