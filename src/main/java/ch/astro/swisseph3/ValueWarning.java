package ch.astro.swisseph3;

/** A value with the message of the library, if any (deltatEx, housePos). */
public final class ValueWarning {
  public final double value;
  /** Message of serr, or null. */
  public final String warning;
  ValueWarning(double value, String warning) {
    this.value = value;
    this.warning = warning;
  }
}
