package ch.astro.swisseph3;

import ch.astro.swisseph3.internal.NativeLoader;
import ch.astro.swisseph3.internal.SweLib;
import com.sun.jna.Pointer;

/**
 * The stateless functions of Swiss Ephemeris (manual swephprg3 chapter
 * 20.2): they use no context and may be called from any thread. Everything
 * else is a method of {@link Context}.
 *
 * <p>Wrapped so far (skeleton of 19-dec-2026): julday, revjul, degnorm,
 * houseName, version. The others are in the raw interface
 * {@link SweLib} and still need a wrapper.
 */
public final class SwissEph3 {
  private SwissEph3() {}
  static SweLib lib() {
    return NativeLoader.lib();
  }
  /** Version of the Swiss Ephemeris C library, e.g. "3.02.00" (swe_version). */
  public static String version() {
    byte[] buf = new byte[Buffers.AS_MAXCH];
    lib().swe_version(buf);
    return Buffers.text(buf);
  }
  /**
   * Julian day number of a date and hour (UT or TT, as given) (swe_julday).
   * @param gregorian true = Gregorian calendar (SE_GREG_CAL), false = Julian (SE_JUL_CAL)
   */
  public static double julday(int year, int month, int day, double hour, boolean gregorian) {
    return lib().swe_julday(year, month, day, hour, gregorian ? SweConst.SE_GREG_CAL : SweConst.SE_JUL_CAL);
  }
  /** Calendar date of a Julian day number (swe_revjul). */
  public static CalendarDate revjul(double jd, boolean gregorian) {
    int[] y = new int[1];
    int[] m = new int[1];
    int[] d = new int[1];
    double[] h = new double[1];
    lib().swe_revjul(jd, gregorian ? SweConst.SE_GREG_CAL : SweConst.SE_JUL_CAL, y, m, d, h);
    return new CalendarDate(y[0], m[0], d[0], h[0]);
  }
  /** Angle normalized to 0 &lt;= x &lt; 360 (swe_degnorm). */
  public static double degnorm(double x) {
    return lib().swe_degnorm(x);
  }
  /** Name of a house system, e.g. 'P' = "Placidus" (swe_house_name). */
  public static String houseName(char hsys) {
    Pointer p = lib().swe_house_name(hsys);
    return p == null ? null : p.getString(0, "ISO-8859-1");
  }
}
