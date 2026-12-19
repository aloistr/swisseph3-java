package ch.astro.swisseph3;

import ch.astro.swisseph3.internal.NativeLoader;
import ch.astro.swisseph3.internal.SweLib;

/**
 * The 28 stateless functions of Swiss Ephemeris (manual swephprg3 chapter
 * 20.2): they use no context and may be called from any thread. Everything
 * else is a method of {@link Context}. Same set as the Rust binding
 * (serust stateless.rs).
 */
public final class SwissEph3 {
  private SwissEph3() {}
  static SweLib lib() {
    return NativeLoader.lib();
  }
  /** Version of the Swiss Ephemeris C library, e.g. "3.02.00" (swe_version). */
  public static String version() {
    byte[] b = new byte[Buffers.AS_MAXCH];
    lib().swe_version(b);
    return Buffers.text(b);
  }
  /** Path of the loaded native library (swe_get_library_path). */
  public static String getLibraryPath() {
    byte[] b = new byte[Buffers.AS_MAXCH];
    lib().swe_get_library_path(b);
    return Buffers.text(b);
  }
  /**
   * Julian day number of a date and decimal hour (swe_julday).
   * @param gregorian true = Gregorian calendar (SE_GREG_CAL), false = Julian (SE_JUL_CAL)
   */
  public static double julday(int year, int month, int day, double hour, boolean gregorian) {
    return lib().swe_julday(year, month, day, hour, Buffers.cal(gregorian));
  }
  /** Calendar date of a Julian day number (swe_revjul). */
  public static CalendarDate revjul(double jd, boolean gregorian) {
    int[] y = new int[1];
    int[] m = new int[1];
    int[] d = new int[1];
    double[] h = new double[1];
    lib().swe_revjul(jd, Buffers.cal(gregorian), y, m, d, h);
    return new CalendarDate(y[0], m[0], d[0], h[0]);
  }
  /** Julian day of a date, with a check that the date is legal (swe_date_conversion); illegal date: SwissEphException. */
  public static double dateConversion(int year, int month, int day, double hour, boolean gregorian) {
    double[] jd = new double[1];
    int ret = lib().swe_date_conversion(year, month, day, hour, (byte) (gregorian ? 'g' : 'j'), jd);
    if (ret < 0) {
      throw new SwissEphException(ret, "illegal date");
    }
    return jd[0];
  }
  /**
   * Local civil time to UTC with timezone hours east of Greenwich, or UTC to
   * local time with -timezone (swe_utc_time_zone).
   */
  public static DateTime utcTimeZone(DateTime t, double timezone) {
    int[] y = new int[1];
    int[] mo = new int[1];
    int[] d = new int[1];
    int[] h = new int[1];
    int[] mi = new int[1];
    double[] s = new double[1];
    lib().swe_utc_time_zone(t.year, t.month, t.day, t.hour, t.minute, t.second, timezone, y, mo, d, h, mi, s);
    return new DateTime(y[0], mo[0], d[0], h[0], mi[0], s[0]);
  }
  /** Day of week of a Julian day, 0 = Monday ... 6 = Sunday (swe_day_of_week). */
  public static int dayOfWeek(double jd) {
    return lib().swe_day_of_week(jd);
  }
  /** Angle normalized to 0 &lt;= x &lt; 360 degrees (swe_degnorm). */
  public static double degnorm(double x) {
    return lib().swe_degnorm(x);
  }
  /** Angle normalized to 0 &lt;= x &lt; 2 pi (swe_radnorm). */
  public static double radnorm(double x) {
    return lib().swe_radnorm(x);
  }
  /** Midpoint of two angles in degrees (swe_deg_midp). */
  public static double degMidp(double x1, double x0) {
    return lib().swe_deg_midp(x1, x0);
  }
  /** Midpoint of two angles in radians (swe_rad_midp). */
  public static double radMidp(double x1, double x0) {
    return lib().swe_rad_midp(x1, x0);
  }
  /** Distance p1 - p2 in degrees normalized to 0..360 (swe_difdegn). */
  public static double difdegn(double p1, double p2) {
    return lib().swe_difdegn(p1, p2);
  }
  /** Distance p1 - p2 in degrees normalized to -180..180 (swe_difdeg2n). */
  public static double difdeg2n(double p1, double p2) {
    return lib().swe_difdeg2n(p1, p2);
  }
  /** Distance p1 - p2 in radians normalized to -pi..pi (swe_difrad2n). */
  public static double difrad2n(double p1, double p2) {
    return lib().swe_difrad2n(p1, p2);
  }
  /** Centiseconds normalized to 0..360 degrees (swe_csnorm). */
  public static int csnorm(int p) {
    return lib().swe_csnorm(p);
  }
  /** Distance in centiseconds normalized to 0..360 degrees (swe_difcsn). */
  public static int difcsn(int p1, int p2) {
    return lib().swe_difcsn(p1, p2);
  }
  /** Distance in centiseconds normalized to -180..180 degrees (swe_difcs2n). */
  public static int difcs2n(int p1, int p2) {
    return lib().swe_difcs2n(p1, p2);
  }
  /** Centiseconds rounded to seconds, but not over a sign limit (swe_csroundsec). */
  public static int csroundsec(int x) {
    return lib().swe_csroundsec(x);
  }
  /** Double rounded to int32 (swe_d2l). */
  public static int d2l(double x) {
    return lib().swe_d2l(x);
  }
  /** Centiseconds as time string, e.g. "12:34:56" (swe_cs2timestr). */
  public static String cs2timestr(int t, char sep, boolean suppressZero) {
    byte[] b = new byte[Buffers.AS_MAXCH];
    lib().swe_cs2timestr(t, sep, suppressZero ? 1 : 0, b);
    return Buffers.text(b);
  }
  /** Centiseconds as longitude or latitude string, with the characters for plus and minus, e.g. 'E' and 'W' (swe_cs2lonlatstr). */
  public static String cs2lonlatstr(int t, char pchar, char mchar) {
    byte[] b = new byte[Buffers.AS_MAXCH];
    lib().swe_cs2lonlatstr(t, (byte) pchar, (byte) mchar, b);
    return Buffers.text(b);
  }
  /** Centiseconds as degree string (swe_cs2degstr). */
  public static String cs2degstr(int t) {
    byte[] b = new byte[Buffers.AS_MAXCH];
    lib().swe_cs2degstr(t, b);
    return Buffers.text(b);
  }
  /**
   * Coordinate transformation ecliptic &lt;-&gt; equator (swe_cotrans): xpo =
   * [lon, lat, dist]; eps obliquity, positive for ecliptic to equator,
   * negative for equator to ecliptic.
   */
  public static double[] cotrans(double[] xpo, double eps) {
    double[] o = Buffers.buf();
    lib().swe_cotrans(Buffers.pad(xpo, 3, "xpo"), o, eps);
    return Buffers.head(o, 3);
  }
  /** Coordinate transformation of position and speed, 6 values (swe_cotrans_sp). */
  public static double[] cotransSp(double[] xpo, double eps) {
    double[] o = Buffers.buf();
    lib().swe_cotrans_sp(Buffers.pad(xpo, 6, "xpo"), o, eps);
    return Buffers.head(o, 6);
  }
  /** Refraction (swe_refrac): calcFlag SE_TRUE_TO_APP or SE_APP_TO_TRUE. */
  public static double refrac(double inalt, double atpress, double attemp, int calcFlag) {
    return lib().swe_refrac(inalt, atpress, attemp, calcFlag);
  }
  /** Refraction for an observer above sea level (swe_refrac_extended, manual 8.16). */
  public static Refraction refracExtended(double inalt, double geoalt, double atpress, double attemp, double lapseRate, int calcFlag) {
    double[] d = Buffers.buf();
    double v = lib().swe_refrac_extended(inalt, geoalt, atpress, attemp, lapseRate, calcFlag, d);
    return new Refraction(v, Buffers.head(d, 4));
  }
  /** Name of a house system, e.g. 'P' = "Placidus" (swe_house_name). */
  public static String houseName(char hsys) {
    return Buffers.text(lib().swe_house_name(hsys));
  }
  /** Name of a sidereal mode, e.g. SE_SIDM_LAHIRI = "Lahiri" (swe_get_ayanamsa_name); null if unknown. */
  public static String getAyanamsaName(int sidMode) {
    return Buffers.text(lib().swe_get_ayanamsa_name(sidMode));
  }
}
