package ch.astro.swisseph3;

import ch.astro.swisseph3.internal.SweLib;
import com.sun.jna.Pointer;

/**
 * One Swiss Ephemeris state context (swe_ctx, SE 3.01.00+, manual swephprg3
 * chapter 20). All functions that use the state of the library are methods
 * of this class; contexts are independent of each other.
 *
 * <p>Threads: a context may be created in one thread and used in another,
 * but must not be used by two threads at the same time (manual 20.3). Use
 * one context per thread; there is no global lock.
 *
 * <p>A context holds native memory and open ephemeris files: close it
 * (try-with-resources). Methods called after {@link #close()} throw
 * IllegalStateException.
 *
 * <p>Wrapped so far (skeleton of 19-dec-2026): setEphePath, calcUt, calc,
 * houses, housesEx2, getPlanetName, splitDeg, setSidMode, setTopo,
 * getAyanamsaExUt. The other swe_ctx_* functions are in the raw interface
 * {@link SweLib} and still need a wrapper.
 */
public final class Context implements AutoCloseable {
  private final SweLib lib;
  private Pointer ctx;
  /** New context with the default ephemeris path (swe_ctx_new, swe_ctx_set_ephe_path(NULL)). */
  public Context() {
    lib = SwissEph3.lib();
    Pointer p = lib.swe_ctx_new();
    if (p == null) {
      throw new OutOfMemoryError("swe_ctx_new failed");
    }
    ctx = p;
    lib.swe_ctx_set_ephe_path(ctx, null);
  }
  private Pointer ptr() {
    Pointer p = ctx;
    if (p == null) {
      throw new IllegalStateException("swisseph3 Context is closed");
    }
    return p;
  }
  /** Frees the context (swe_ctx_free). A second call does nothing. */
  @Override
  public void close() {
    Pointer p = ctx;
    if (p != null) {
      ctx = null;
      lib.swe_ctx_free(p);
    }
  }
  /**
   * Directory or list of directories of the ephemeris files
   * (swe_ctx_set_ephe_path); null = default path. Without files the
   * built-in ephemeris of the library is used.
   */
  public void setEphePath(String path) {
    lib.swe_ctx_set_ephe_path(ptr(), path);
  }
  /** Position of a body for a Julian day in UT (swe_ctx_calc_ut). */
  public Calc calcUt(double jdUt, int body, int flags) {
    double[] xx = new double[6];
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_calc_ut(ptr(), jdUt, body, flags, xx, serr);
    return new Calc(xx, ret, Buffers.check(ret, serr));
  }
  /** Position of a body for a Julian day in TT (swe_ctx_calc). */
  public Calc calc(double jdEt, int body, int flags) {
    double[] xx = new double[6];
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_calc(ptr(), jdEt, body, flags, xx, serr);
    return new Calc(xx, ret, Buffers.check(ret, serr));
  }
  /** House cusps and angles, tropical (swe_ctx_houses); see {@link Houses} for the numbering. */
  public Houses houses(double jdUt, double geolat, double geolon, char hsys) {
    double[] cusps = new double[37];
    double[] ascmc = new double[10];
    int ret = lib.swe_ctx_houses(ptr(), jdUt, geolat, geolon, hsys, cusps, ascmc);
    return new Houses(cuspsOf(cusps, hsys), ascmc, null, null, ret < 0, null);
  }
  /**
   * House cusps, angles and their speeds, with flags such as SEFLG_SIDEREAL
   * (swe_ctx_houses_ex2). A negative return of the C function means Porphyry
   * cusps were returned instead ({@link Houses#porphyryFallback}), not an
   * exception.
   */
  public Houses housesEx2(double jdUt, int flags, double geolat, double geolon, char hsys) {
    double[] cusps = new double[37];
    double[] ascmc = new double[10];
    double[] cuspSpeed = new double[37];
    double[] ascmcSpeed = new double[10];
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_houses_ex2(ptr(), jdUt, flags, geolat, geolon, hsys, cusps, ascmc, cuspSpeed, ascmcSpeed, serr);
    return new Houses(cuspsOf(cusps, hsys), ascmc, cuspsOf(cuspSpeed, hsys), ascmcSpeed, ret < 0, Buffers.text(serr));
  }
  // 13 cusps, 37 for Gauquelin sectors (manual: "array for 13 (or 37 for hsys G) doubles")
  private static double[] cuspsOf(double[] buf, char hsys) {
    int n = (hsys == 'G' || hsys == 'g') ? 37 : 13;
    double[] c = new double[n];
    System.arraycopy(buf, 0, c, 0, n);
    return c;
  }
  /** Name of a body, e.g. SE_SUN = "Sun" (swe_ctx_get_planet_name). */
  public String getPlanetName(int body) {
    byte[] buf = new byte[Buffers.AS_MAXCH];
    lib.swe_ctx_get_planet_name(ptr(), body, buf);
    return Buffers.text(buf);
  }
  /** Splits degrees into degrees, minutes, seconds and sign (swe_ctx_split_deg). */
  public SplitDeg splitDeg(double ddeg, int roundflag) {
    int[] d = new int[1];
    int[] m = new int[1];
    int[] s = new int[1];
    double[] fr = new double[1];
    int[] sg = new int[1];
    lib.swe_ctx_split_deg(ptr(), ddeg, roundflag, d, m, s, fr, sg);
    return new SplitDeg(d[0], m[0], s[0], fr[0], sg[0]);
  }
  /** Sidereal mode, e.g. SE_SIDM_LAHIRI (swe_ctx_set_sid_mode); t0, ayanT0 for SE_SIDM_USER. */
  public void setSidMode(int sidMode, double t0, double ayanT0) {
    lib.swe_ctx_set_sid_mode(ptr(), sidMode, t0, ayanT0);
  }
  /** Geographic position for topocentric positions (SEFLG_TOPOCTR) (swe_ctx_set_topo). */
  public void setTopo(double geolon, double geolat, double geoalt) {
    lib.swe_ctx_set_topo(ptr(), geolon, geolat, geoalt);
  }
  /** Ayanamsa for a Julian day in UT (swe_ctx_get_ayanamsa_ex_ut). */
  public double getAyanamsaExUt(double jdUt, int flags) {
    double[] daya = new double[1];
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_get_ayanamsa_ex_ut(ptr(), jdUt, flags, daya, serr);
    Buffers.check(ret, serr);
    return daya[0];
  }
}
