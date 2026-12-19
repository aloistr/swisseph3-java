package ch.astro.swisseph3;

/** Result of the fixed star functions {@link Context#fixstarUt} etc. */
public final class Star {
  /** Star name as returned by the library ("traditional name,nomenclature"). */
  public final String name;
  /** Position of the star. */
  public final Calc calc;
  Star(String name, Calc calc) {
    this.name = name;
    this.calc = calc;
  }
}
