package ch.astro.swisseph3;

import ch.astro.swisseph3.internal.SweLib;
import com.sun.jna.Pointer;
import java.util.OptionalDouble;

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
 * <p>Wraps the 77 swe_ctx_* functions of SE 3.02.00 except the 4 marked
 * secret in swephexp.h (heliacal_angle, topo_arcus_visionis,
 * set/get_astro_models), as the Rust binding. Errors (negative C return
 * code) throw {@link SwissEphException}; warnings of the library are in
 * the result objects. Julian days: "Ut" methods take UT, the others TT.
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
  // ------------------------------------------------------------------
  // Settings, files, raw access
  // ------------------------------------------------------------------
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
   * Closes the ephemeris files of the context and frees its caches
   * (swe_ctx_close); the context stays usable. As the manual (20.1) asks,
   * the default ephemeris path is set again afterwards; call
   * {@link #setEphePath} again for another directory.
   */
  public void closeFiles() {
    lib.swe_ctx_close(ptr());
    lib.swe_ctx_set_ephe_path(ptr(), null);
  }
  /**
   * Directory or list of directories of the ephemeris files
   * (swe_ctx_set_ephe_path); null = default path. Without files the
   * built-in ephemeris of the library is used.
   */
  public void setEphePath(String path) {
    lib.swe_ctx_set_ephe_path(ptr(), path);
  }
  /** Name of the JPL ephemeris file for SEFLG_JPLEPH (swe_ctx_set_jpl_file). */
  public void setJplFile(String fname) {
    lib.swe_ctx_set_jpl_file(ptr(), fname);
  }
  /**
   * The raw C context, for functions of {@link SweLib} not wrapped here.
   * It stays owned by this Context: do not free it, do not use it after close().
   */
  public Pointer rawPointer() {
    return ptr();
  }
  // ------------------------------------------------------------------
  // Planets
  // ------------------------------------------------------------------
  /** Position of a body, Julian day in UT (swe_ctx_calc_ut). */
  public Calc calcUt(double jdUt, int body, int flags) {
    double[] xx = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_calc_ut(ptr(), jdUt, body, flags, xx, serr);
    return new Calc(Buffers.head(xx, 6), ret, Buffers.check(ret, serr));
  }
  /** Position of a body, Julian day in TT (swe_ctx_calc). */
  public Calc calc(double jdEt, int body, int flags) {
    double[] xx = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_calc(ptr(), jdEt, body, flags, xx, serr);
    return new Calc(Buffers.head(xx, 6), ret, Buffers.check(ret, serr));
  }
  /** Planetocentric position of body as seen from center, Julian day in TT (swe_ctx_calc_pctr). */
  public Calc calcPctr(double jdEt, int body, int center, int flags) {
    double[] xx = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_calc_pctr(ptr(), jdEt, body, center, flags, xx, serr);
    return new Calc(Buffers.head(xx, 6), ret, Buffers.check(ret, serr));
  }
  /** Name of a body, e.g. SE_SUN = "Sun" (swe_ctx_get_planet_name). */
  public String getPlanetName(int body) {
    byte[] b = new byte[Buffers.AS_MAXCH];
    lib.swe_ctx_get_planet_name(ptr(), body, b);
    return Buffers.text(b);
  }
  /** Splits degrees into degrees, minutes, seconds and sign (swe_ctx_split_deg, manual 18.6.8). */
  public SplitDeg splitDeg(double ddeg, int roundflag) {
    int[] d = new int[1];
    int[] m = new int[1];
    int[] s = new int[1];
    double[] fr = new double[1];
    int[] sg = new int[1];
    lib.swe_ctx_split_deg(ptr(), ddeg, roundflag, d, m, s, fr, sg);
    return new SplitDeg(d[0], m[0], s[0], fr[0], sg[0]);
  }
  // ------------------------------------------------------------------
  // Houses (cusps in C numbering, see Houses)
  // ------------------------------------------------------------------
  // cusps [0] .. [12] as in C ([0..36] for Gauquelin sectors), [0] = 0
  private static double[] cuspsOf(double[] buf, char hsys) {
    int n = (hsys == 'G' || hsys == 'g') ? 37 : 13;
    double[] c = Buffers.head(buf, n);
    c[0] = 0.0;
    return c;
  }
  /** House cusps and angles, tropical (swe_ctx_houses). */
  public Houses houses(double jdUt, double geolat, double geolon, char hsys) {
    double[] c = Buffers.buf();
    double[] a = Buffers.buf();
    int ret = lib.swe_ctx_houses(ptr(), jdUt, geolat, geolon, hsys, c, a);
    return new Houses(cuspsOf(c, hsys), Buffers.head(a, 10), null, null, ret < 0, null);
  }
  /** House cusps and angles with flags such as SEFLG_SIDEREAL (swe_ctx_houses_ex). */
  public Houses housesEx(double jdUt, int flags, double geolat, double geolon, char hsys) {
    double[] c = Buffers.buf();
    double[] a = Buffers.buf();
    int ret = lib.swe_ctx_houses_ex(ptr(), jdUt, flags, geolat, geolon, hsys, c, a);
    return new Houses(cuspsOf(c, hsys), Buffers.head(a, 10), null, null, ret < 0, null);
  }
  /**
   * House cusps, angles and their speeds, with flags (swe_ctx_houses_ex2).
   * A negative C return means Porphyry cusps were returned instead
   * ({@link Houses#porphyryFallback}), not an exception.
   */
  public Houses housesEx2(double jdUt, int flags, double geolat, double geolon, char hsys) {
    double[] c = Buffers.buf();
    double[] a = Buffers.buf();
    double[] cs = Buffers.buf();
    double[] as = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_houses_ex2(ptr(), jdUt, flags, geolat, geolon, hsys, c, a, cs, as, serr);
    return new Houses(cuspsOf(c, hsys), Buffers.head(a, 10), cuspsOf(cs, hsys), Buffers.head(as, 10), ret < 0, Buffers.text(serr));
  }
  /** House cusps from ARMC, latitude and obliquity eps (swe_ctx_houses_armc). */
  public Houses housesArmc(double armc, double geolat, double eps, char hsys) {
    double[] c = Buffers.buf();
    double[] a = Buffers.buf();
    int ret = lib.swe_ctx_houses_armc(ptr(), armc, geolat, eps, hsys, c, a);
    return new Houses(cuspsOf(c, hsys), Buffers.head(a, 10), null, null, ret < 0, null);
  }
  /** House cusps from ARMC with speeds (swe_ctx_houses_armc_ex2). */
  public Houses housesArmcEx2(double armc, double geolat, double eps, char hsys) {
    double[] c = Buffers.buf();
    double[] a = Buffers.buf();
    double[] cs = Buffers.buf();
    double[] as = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_houses_armc_ex2(ptr(), armc, geolat, eps, hsys, c, a, cs, as, serr);
    return new Houses(cuspsOf(c, hsys), Buffers.head(a, 10), cuspsOf(cs, hsys), Buffers.head(as, 10), ret < 0, Buffers.text(serr));
  }
  /**
   * House position of a body with ecliptic longitude and latitude xpin =
   * [lon, lat] (swe_ctx_house_pos): 1.0 .. 12.999 (1.0 .. 36.999 for 'G').
   * With Koch houses the value can be 0 if it cannot be computed (manual 16).
   */
  public ValueWarning housePos(double armc, double geolat, double eps, char hsys, double[] xpin) {
    byte[] serr = Buffers.serr();
    double v = lib.swe_ctx_house_pos(ptr(), armc, geolat, eps, hsys, Buffers.pad(xpin, 2, "xpin"), serr);
    return new ValueWarning(v, Buffers.text(serr));
  }
  /**
   * Gauquelin sector position of a body or star (swe_ctx_gauquelin_sector);
   * star null uses body; imeth 0..5 (manual 16.1); geopos = [longitude,
   * latitude, altitude in m].
   */
  public double gauquelinSector(double jdUt, int body, String star, int flags, int imeth, double[] geopos, double atpress, double attemp) {
    double[] d = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_gauquelin_sector(ptr(), jdUt, body, Buffers.star(star), flags, imeth, Buffers.pad(geopos, 3, "geopos"), atpress, attemp, d, serr);
    Buffers.check(ret, serr);
    return d[0];
  }
  // ------------------------------------------------------------------
  // Sidereal zodiac, topocentric, other positions
  // ------------------------------------------------------------------
  /** Sidereal mode (ayanamsa) for SEFLG_SIDEREAL (swe_ctx_set_sid_mode); t0, ayanT0 only with SE_SIDM_USER. */
  public void setSidMode(int sidMode, double t0, double ayanT0) {
    lib.swe_ctx_set_sid_mode(ptr(), sidMode, t0, ayanT0);
  }
  /** Geographic position for SEFLG_TOPOCTR (swe_ctx_set_topo). */
  public void setTopo(double geolon, double geolat, double geoalt) {
    lib.swe_ctx_set_topo(ptr(), geolon, geolat, geoalt);
  }
  /** Ayanamsa, Julian day in UT, with ephemeris flags (swe_ctx_get_ayanamsa_ex_ut). */
  public double getAyanamsaExUt(double jdUt, int flags) {
    double[] daya = new double[1];
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_get_ayanamsa_ex_ut(ptr(), jdUt, flags, daya, serr), serr);
    return daya[0];
  }
  /** Ayanamsa, Julian day in TT, with ephemeris flags (swe_ctx_get_ayanamsa_ex). */
  public double getAyanamsaEx(double jdEt, int flags) {
    double[] daya = new double[1];
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_get_ayanamsa_ex(ptr(), jdEt, flags, daya, serr), serr);
    return daya[0];
  }
  /** Ayanamsa, Julian day in UT (swe_ctx_get_ayanamsa_ut). */
  public double getAyanamsaUt(double jdUt) {
    return lib.swe_ctx_get_ayanamsa_ut(ptr(), jdUt);
  }
  /** Ayanamsa, Julian day in TT (swe_ctx_get_ayanamsa). */
  public double getAyanamsa(double jdEt) {
    return lib.swe_ctx_get_ayanamsa(ptr(), jdEt);
  }
  /**
   * Phenomena of a body, Julian day in UT (swe_ctx_pheno_ut), 20 values:
   * [0] phase angle, [1] phase, [2] elongation, [3] apparent diameter,
   * [4] apparent magnitude (manual 8.13).
   */
  public double[] phenoUt(double jdUt, int body, int flags) {
    double[] attr = Buffers.buf();
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_pheno_ut(ptr(), jdUt, body, flags, attr, serr), serr);
    return Buffers.head(attr, 20);
  }
  /** Phenomena of a body, Julian day in TT (swe_ctx_pheno). */
  public double[] pheno(double jdEt, int body, int flags) {
    double[] attr = Buffers.buf();
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_pheno(ptr(), jdEt, body, flags, attr, serr), serr);
    return Buffers.head(attr, 20);
  }
  /** Nodes and apsides, Julian day in UT (swe_ctx_nod_aps_ut); method: SE_NODBIT_* (manual 7.1). */
  public NodAps nodApsUt(double jdUt, int body, int flags, int method) {
    double[] a = Buffers.buf();
    double[] d = Buffers.buf();
    double[] p = Buffers.buf();
    double[] h = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_nod_aps_ut(ptr(), jdUt, body, flags, method, a, d, p, h, serr);
    String w = Buffers.check(ret, serr);
    return new NodAps(Buffers.head(a, 6), Buffers.head(d, 6), Buffers.head(p, 6), Buffers.head(h, 6), w);
  }
  /** Nodes and apsides, Julian day in TT (swe_ctx_nod_aps). */
  public NodAps nodAps(double jdEt, int body, int flags, int method) {
    double[] a = Buffers.buf();
    double[] d = Buffers.buf();
    double[] p = Buffers.buf();
    double[] h = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_nod_aps(ptr(), jdEt, body, flags, method, a, d, p, h, serr);
    String w = Buffers.check(ret, serr);
    return new NodAps(Buffers.head(a, 6), Buffers.head(d, 6), Buffers.head(p, 6), Buffers.head(h, 6), w);
  }
  /**
   * Osculating orbital elements, Julian day in TT
   * (swe_ctx_get_orbital_elements), 50 values: [0] semimajor axis,
   * [1] eccentricity, [2] inclination, ... (manual 7.2).
   */
  public double[] getOrbitalElements(double jdEt, int body, int flags) {
    double[] d = Buffers.buf();
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_get_orbital_elements(ptr(), jdEt, body, flags, d, serr), serr);
    return Buffers.head(d, 50);
  }
  /** Maximum, minimum and current true distance of a body from the Earth, Julian day in TT (swe_ctx_orbit_max_min_true_distance). */
  public OrbitDistance orbitMaxMinTrueDistance(double jdEt, int body, int flags) {
    double[] mx = new double[1];
    double[] mn = new double[1];
    double[] tr = new double[1];
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_orbit_max_min_true_distance(ptr(), jdEt, body, flags, mx, mn, tr, serr), serr);
    return new OrbitDistance(mx[0], mn[0], tr[0]);
  }
  /**
   * Data of the ephemeris file used in the last calculation
   * (swe_ctx_get_current_file_data); ifno 0 planet file sepl_xxx or jpl
   * file, 1 and 2 unused in SE3, 3 other asteroid or planetary moon file,
   * 4 star file (manual, swe_get_current_file_data). Null if there are no
   * data.
   */
  public FileData getCurrentFileData(int ifno) {
    double[] s = new double[1];
    double[] e = new double[1];
    int[] dn = new int[1];
    String path = Buffers.text(lib.swe_ctx_get_current_file_data(ptr(), ifno, s, e, dn));
    return path == null ? null : new FileData(path, s[0], e[0], dn[0]);
  }
  /** JPL ephemeris number of the ephemeris in use (swe_ctx_get_denum). */
  public int getDenum() {
    return lib.swe_ctx_get_denum(ptr());
  }
  // ------------------------------------------------------------------
  // Fixed stars (manual chapter 6)
  // ------------------------------------------------------------------
  private Star fixstarResult(byte[] s, double[] xx, int ret, byte[] serr) {
    String w = Buffers.check(ret, serr);
    return new Star(Buffers.text(s), new Calc(Buffers.head(xx, 6), ret, w));
  }
  /** Fixed star, Julian day in TT (swe_ctx_fixstar); star: name, nomenclature (",alTau") or line number. */
  public Star fixstar(String star, double jdEt, int flags) {
    byte[] s = Buffers.star(star);
    double[] xx = Buffers.buf();
    byte[] serr = Buffers.serr();
    return fixstarResult(s, xx, lib.swe_ctx_fixstar(ptr(), s, jdEt, flags, xx, serr), serr);
  }
  /** Fixed star, Julian day in UT (swe_ctx_fixstar_ut). */
  public Star fixstarUt(String star, double jdUt, int flags) {
    byte[] s = Buffers.star(star);
    double[] xx = Buffers.buf();
    byte[] serr = Buffers.serr();
    return fixstarResult(s, xx, lib.swe_ctx_fixstar_ut(ptr(), s, jdUt, flags, xx, serr), serr);
  }
  /** Fixed star, Julian day in TT (swe_ctx_fixstar2, faster search). */
  public Star fixstar2(String star, double jdEt, int flags) {
    byte[] s = Buffers.star(star);
    double[] xx = Buffers.buf();
    byte[] serr = Buffers.serr();
    return fixstarResult(s, xx, lib.swe_ctx_fixstar2(ptr(), s, jdEt, flags, xx, serr), serr);
  }
  /** Fixed star, Julian day in UT (swe_ctx_fixstar2_ut, faster search). */
  public Star fixstar2Ut(String star, double jdUt, int flags) {
    byte[] s = Buffers.star(star);
    double[] xx = Buffers.buf();
    byte[] serr = Buffers.serr();
    return fixstarResult(s, xx, lib.swe_ctx_fixstar2_ut(ptr(), s, jdUt, flags, xx, serr), serr);
  }
  /** Magnitude of a fixed star (swe_ctx_fixstar_mag). */
  public StarMag fixstarMag(String star) {
    byte[] s = Buffers.star(star);
    double[] mag = new double[1];
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_fixstar_mag(ptr(), s, mag, serr), serr);
    return new StarMag(Buffers.text(s), mag[0]);
  }
  /** Magnitude of a fixed star (swe_ctx_fixstar2_mag). */
  public StarMag fixstar2Mag(String star) {
    byte[] s = Buffers.star(star);
    double[] mag = new double[1];
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_fixstar2_mag(ptr(), s, mag, serr), serr);
    return new StarMag(Buffers.text(s), mag[0]);
  }
  // ------------------------------------------------------------------
  // Crossings (manual chapter 4)
  // ------------------------------------------------------------------
  // a crossing time before the start time is an error (manual 4; as serust)
  private static double crossResult(double jx, double jd, byte[] serr) {
    if (jx < jd) {
      String m = Buffers.text(serr);
      throw new SwissEphException(-1, m == null ? "crossing not found" : m);
    }
    return jx;
  }
  /** Next crossing of the Sun over longitude x2cross, Julian day in TT (swe_ctx_solcross). */
  public double solcross(double x2cross, double jdEt, int flags) {
    byte[] serr = Buffers.serr();
    return crossResult(lib.swe_ctx_solcross(ptr(), x2cross, jdEt, flags, serr), jdEt, serr);
  }
  /** Next crossing of the Sun, Julian day in UT (swe_ctx_solcross_ut). */
  public double solcrossUt(double x2cross, double jdUt, int flags) {
    byte[] serr = Buffers.serr();
    return crossResult(lib.swe_ctx_solcross_ut(ptr(), x2cross, jdUt, flags, serr), jdUt, serr);
  }
  /** Next crossing of the Moon over longitude x2cross, Julian day in TT (swe_ctx_mooncross). */
  public double mooncross(double x2cross, double jdEt, int flags) {
    byte[] serr = Buffers.serr();
    return crossResult(lib.swe_ctx_mooncross(ptr(), x2cross, jdEt, flags, serr), jdEt, serr);
  }
  /** Next crossing of the Moon, Julian day in UT (swe_ctx_mooncross_ut). */
  public double mooncrossUt(double x2cross, double jdUt, int flags) {
    byte[] serr = Buffers.serr();
    return crossResult(lib.swe_ctx_mooncross_ut(ptr(), x2cross, jdUt, flags, serr), jdUt, serr);
  }
  /** Next crossing of the Moon over its true node, Julian day in TT (swe_ctx_mooncross_node). */
  public MoonNodeCross mooncrossNode(double jdEt, int flags) {
    double[] lon = new double[1];
    double[] lat = new double[1];
    byte[] serr = Buffers.serr();
    double jx = lib.swe_ctx_mooncross_node(ptr(), jdEt, flags, lon, lat, serr);
    return new MoonNodeCross(crossResult(jx, jdEt, serr), lon[0], lat[0]);
  }
  /** Next crossing of the Moon over its node, Julian day in UT (swe_ctx_mooncross_node_ut). */
  public MoonNodeCross mooncrossNodeUt(double jdUt, int flags) {
    double[] lon = new double[1];
    double[] lat = new double[1];
    byte[] serr = Buffers.serr();
    double jx = lib.swe_ctx_mooncross_node_ut(ptr(), jdUt, flags, lon, lat, serr);
    return new MoonNodeCross(crossResult(jx, jdUt, serr), lon[0], lat[0]);
  }
  /** Heliocentric crossing of a body over longitude x2cross, Julian day in TT (swe_ctx_helio_cross); dir 1 forward, -1 backward. */
  public double helioCross(int body, double x2cross, double jdEt, int flags, int dir) {
    double[] jx = new double[1];
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_helio_cross(ptr(), body, x2cross, jdEt, flags, dir, jx, serr), serr);
    return jx[0];
  }
  /** Heliocentric crossing, Julian day in UT (swe_ctx_helio_cross_ut). */
  public double helioCrossUt(int body, double x2cross, double jdUt, int flags, int dir) {
    double[] jx = new double[1];
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_helio_cross_ut(ptr(), body, x2cross, jdUt, flags, dir, jx, serr), serr);
    return jx[0];
  }
  // ------------------------------------------------------------------
  // Time: UTC, Delta T, sidereal time (manual chapters 9, 10)
  // ------------------------------------------------------------------
  /** Julian days in TT and UT1 from a UTC date (swe_ctx_utc_to_jd). */
  public UtcJd utcToJd(int year, int month, int day, int hour, int minute, double second, boolean gregorian) {
    double[] d = Buffers.buf();
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_utc_to_jd(ptr(), year, month, day, hour, minute, second, Buffers.cal(gregorian), d, serr), serr);
    return new UtcJd(d[0], d[1]);
  }
  private static DateTime dateTime(int[] y, int[] mo, int[] d, int[] h, int[] mi, double[] s) {
    return new DateTime(y[0], mo[0], d[0], h[0], mi[0], s[0]);
  }
  /** UTC date from a Julian day in TT (swe_ctx_jdet_to_utc). */
  public DateTime jdetToUtc(double jdEt, boolean gregorian) {
    int[] y = new int[1];
    int[] mo = new int[1];
    int[] d = new int[1];
    int[] h = new int[1];
    int[] mi = new int[1];
    double[] s = new double[1];
    lib.swe_ctx_jdet_to_utc(ptr(), jdEt, Buffers.cal(gregorian), y, mo, d, h, mi, s);
    return dateTime(y, mo, d, h, mi, s);
  }
  /** UTC date from a Julian day in UT1 (swe_ctx_jdut1_to_utc). */
  public DateTime jdut1ToUtc(double jdUt, boolean gregorian) {
    int[] y = new int[1];
    int[] mo = new int[1];
    int[] d = new int[1];
    int[] h = new int[1];
    int[] mi = new int[1];
    double[] s = new double[1];
    lib.swe_ctx_jdut1_to_utc(ptr(), jdUt, Buffers.cal(gregorian), y, mo, d, h, mi, s);
    return dateTime(y, mo, d, h, mi, s);
  }
  /** Delta T in days (swe_ctx_deltat). */
  public double deltat(double jdUt) {
    return lib.swe_ctx_deltat(ptr(), jdUt);
  }
  /** Delta T in days for the ephemeris selected by flags (swe_ctx_deltat_ex), with a warning, if any. */
  public ValueWarning deltatEx(double jdUt, int flags) {
    byte[] serr = Buffers.serr();
    double v = lib.swe_ctx_deltat_ex(ptr(), jdUt, flags, serr);
    return new ValueWarning(v, Buffers.text(serr));
  }
  /** Equation of time LAT - LMT in days (swe_ctx_time_equ). */
  public double timeEqu(double jdUt) {
    double[] te = new double[1];
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_time_equ(ptr(), jdUt, te, serr), serr);
    return te[0];
  }
  /** Local apparent time from local mean time (swe_ctx_lmt_to_lat). */
  public double lmtToLat(double jdLmt, double geolon) {
    double[] r = new double[1];
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_lmt_to_lat(ptr(), jdLmt, geolon, r, serr), serr);
    return r[0];
  }
  /** Local mean time from local apparent time (swe_ctx_lat_to_lmt). */
  public double latToLmt(double jdLat, double geolon) {
    double[] r = new double[1];
    byte[] serr = Buffers.serr();
    Buffers.check(lib.swe_ctx_lat_to_lmt(ptr(), jdLat, geolon, r, serr), serr);
    return r[0];
  }
  /** Sidereal time at Greenwich in hours (swe_ctx_sidtime). */
  public double sidtime(double jdUt) {
    return lib.swe_ctx_sidtime(ptr(), jdUt);
  }
  /** Sidereal time with given obliquity and nutation (swe_ctx_sidtime0). */
  public double sidtime0(double jdUt, double eps, double nut) {
    return lib.swe_ctx_sidtime0(ptr(), jdUt, eps, nut);
  }
  /** Tidal acceleration of the Moon used for Delta T (swe_ctx_get_tid_acc). */
  public double getTidAcc() {
    return lib.swe_ctx_get_tid_acc(ptr());
  }
  /** Sets the tidal acceleration (swe_ctx_set_tid_acc). */
  public void setTidAcc(double tAcc) {
    lib.swe_ctx_set_tid_acc(ptr(), tAcc);
  }
  /** Sets a fixed Delta T in days (swe_ctx_set_delta_t_userdef); SE_DELTAT_AUTOMATIC returns to the computed value. */
  public void setDeltaTUserdef(double dt) {
    lib.swe_ctx_set_delta_t_userdef(ptr(), dt);
  }
  /** Interpolation of the nutation (swe_ctx_set_interpolate_nut). */
  public void setInterpolateNut(boolean interpolate) {
    lib.swe_ctx_set_interpolate_nut(ptr(), interpolate ? 1 : 0);
  }
  // ------------------------------------------------------------------
  // Eclipses and occultations (manual chapter 8); times in UT
  // ------------------------------------------------------------------
  // C parameter backward of the occultation searches: 1 for backward, plus
  // SE_ECL_ONE_TRY for one conjunction only (manual 8.6; as serust)
  private static int occultBackward(boolean backward, boolean oneTry) {
    return (backward ? 1 : 0) | (oneTry ? SweConst.SE_ECL_ONE_TRY : 0);
  }
  /** Next solar eclipse anywhere on Earth (swe_ctx_sol_eclipse_when_glob); eclType SE_ECL_* or 0 for any. */
  public EclipseWhen solEclipseWhenGlob(double jdStart, int flags, int eclType, boolean backward) {
    double[] t = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_sol_eclipse_when_glob(ptr(), jdStart, flags, eclType, t, backward ? 1 : 0, serr);
    Buffers.check(ret, serr);
    return new EclipseWhen(ret, Buffers.head(t, 10));
  }
  /** Next solar eclipse visible at geopos = [longitude, latitude, altitude in m] (swe_ctx_sol_eclipse_when_loc). */
  public EclipseLocal solEclipseWhenLoc(double jdStart, int flags, double[] geopos, boolean backward) {
    double[] t = Buffers.buf();
    double[] a = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_sol_eclipse_when_loc(ptr(), jdStart, flags, Buffers.pad(geopos, 3, "geopos"), t, a, backward ? 1 : 0, serr);
    Buffers.check(ret, serr);
    return new EclipseLocal(ret, Buffers.head(t, 10), Buffers.head(a, 20));
  }
  /** Where the solar eclipse at jdUt is maximal (swe_ctx_sol_eclipse_where). */
  public EclipseWhere solEclipseWhere(double jdUt, int flags) {
    double[] g = Buffers.buf();
    double[] a = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_sol_eclipse_where(ptr(), jdUt, flags, g, a, serr);
    Buffers.check(ret, serr);
    return new EclipseWhere(ret, Buffers.head(g, 10), Buffers.head(a, 20));
  }
  /** Attributes of a solar eclipse at jdUt and geopos (swe_ctx_sol_eclipse_how). */
  public EclipseAttr solEclipseHow(double jdUt, int flags, double[] geopos) {
    double[] a = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_sol_eclipse_how(ptr(), jdUt, flags, Buffers.pad(geopos, 3, "geopos"), a, serr);
    Buffers.check(ret, serr);
    return new EclipseAttr(ret, Buffers.head(a, 20));
  }
  /** Next lunar eclipse (swe_ctx_lun_eclipse_when). */
  public EclipseWhen lunEclipseWhen(double jdStart, int flags, int eclType, boolean backward) {
    double[] t = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_lun_eclipse_when(ptr(), jdStart, flags, eclType, t, backward ? 1 : 0, serr);
    Buffers.check(ret, serr);
    return new EclipseWhen(ret, Buffers.head(t, 10));
  }
  /** Next lunar eclipse visible at geopos (swe_ctx_lun_eclipse_when_loc). */
  public EclipseLocal lunEclipseWhenLoc(double jdStart, int flags, double[] geopos, boolean backward) {
    double[] t = Buffers.buf();
    double[] a = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_lun_eclipse_when_loc(ptr(), jdStart, flags, Buffers.pad(geopos, 3, "geopos"), t, a, backward ? 1 : 0, serr);
    Buffers.check(ret, serr);
    return new EclipseLocal(ret, Buffers.head(t, 10), Buffers.head(a, 20));
  }
  /** Attributes of a lunar eclipse at jdUt (swe_ctx_lun_eclipse_how). */
  public EclipseAttr lunEclipseHow(double jdUt, int flags, double[] geopos) {
    double[] a = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_lun_eclipse_how(ptr(), jdUt, flags, Buffers.pad(geopos, 3, "geopos"), a, serr);
    Buffers.check(ret, serr);
    return new EclipseAttr(ret, Buffers.head(a, 20));
  }
  /**
   * Next occultation of a body or star (star null: use body) by the Moon,
   * anywhere on Earth (swe_ctx_lun_occult_when_glob).
   *
   * <p>oneTry adds SE_ECL_ONE_TRY (manual 8.6): only the next conjunction
   * of the Moon with the object is tested; flags 0 in the result means no
   * occultation there, and tret[0] is the time of that conjunction. Without
   * it the search runs until it finds an occultation, for objects rarely or
   * never occulted possibly to the end of the ephemeris.
   */
  public EclipseWhen lunOccultWhenGlob(double jdStart, int body, String star, int flags, int eclType, boolean backward, boolean oneTry) {
    double[] t = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_lun_occult_when_glob(ptr(), jdStart, body, Buffers.star(star), flags, eclType, t, occultBackward(backward, oneTry), serr);
    Buffers.check(ret, serr);
    return new EclipseWhen(ret, Buffers.head(t, 10));
  }
  /** Next occultation by the Moon visible at geopos (swe_ctx_lun_occult_when_loc); oneTry as in {@link #lunOccultWhenGlob}. */
  public EclipseLocal lunOccultWhenLoc(double jdStart, int body, String star, int flags, double[] geopos, boolean backward, boolean oneTry) {
    double[] t = Buffers.buf();
    double[] a = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_lun_occult_when_loc(ptr(), jdStart, body, Buffers.star(star), flags, Buffers.pad(geopos, 3, "geopos"), t, a, occultBackward(backward, oneTry), serr);
    Buffers.check(ret, serr);
    return new EclipseLocal(ret, Buffers.head(t, 10), Buffers.head(a, 20));
  }
  /** Where an occultation by the Moon at jdUt is maximal (swe_ctx_lun_occult_where). */
  public EclipseWhere lunOccultWhere(double jdUt, int body, String star, int flags) {
    double[] g = Buffers.buf();
    double[] a = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_lun_occult_where(ptr(), jdUt, body, Buffers.star(star), flags, g, a, serr);
    Buffers.check(ret, serr);
    return new EclipseWhere(ret, Buffers.head(g, 10), Buffers.head(a, 20));
  }
  // ------------------------------------------------------------------
  // Rising, setting, transits, horizon (manual 8.12, 8.14, 8.15)
  // ------------------------------------------------------------------
  /**
   * Next rising, setting or meridian transit after jdUt (swe_ctx_rise_trans);
   * star null uses body; rsmi SE_CALC_RISE, SE_CALC_SET, SE_CALC_MTRANSIT,
   * SE_CALC_ITRANSIT with SE_BIT_* bits; geopos = [longitude, latitude,
   * altitude in m]. Empty if the body is circumpolar (C return code -2,
   * manual 8.12).
   */
  public OptionalDouble riseTrans(double jdUt, int body, String star, int epheflag, int rsmi, double[] geopos, double atpress, double attemp) {
    double[] t = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_rise_trans(ptr(), jdUt, body, Buffers.star(star), epheflag, rsmi, Buffers.pad(geopos, 3, "geopos"), atpress, attemp, t, serr);
    if (ret == -2) {
      return OptionalDouble.empty();
    }
    Buffers.check(ret, serr);
    return OptionalDouble.of(t[0]);
  }
  /** As {@link #riseTrans} for a local horizon of height horhgt degrees (swe_ctx_rise_trans_true_hor). */
  public OptionalDouble riseTransTrueHor(double jdUt, int body, String star, int epheflag, int rsmi, double[] geopos, double atpress, double attemp, double horhgt) {
    double[] t = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_rise_trans_true_hor(ptr(), jdUt, body, Buffers.star(star), epheflag, rsmi, Buffers.pad(geopos, 3, "geopos"), atpress, attemp, horhgt, t, serr);
    if (ret == -2) {
      return OptionalDouble.empty();
    }
    Buffers.check(ret, serr);
    return OptionalDouble.of(t[0]);
  }
  /**
   * Horizontal coordinates (swe_ctx_azalt): calcFlag SE_ECL2HOR or
   * SE_EQU2HOR, xin = [lon or RA, lat or decl, distance]; returns
   * [azimuth from south, true altitude, apparent altitude] (manual 8.14).
   */
  public double[] azalt(double jdUt, int calcFlag, double[] geopos, double atpress, double attemp, double[] xin) {
    double[] xaz = Buffers.buf();
    lib.swe_ctx_azalt(ptr(), jdUt, calcFlag, Buffers.pad(geopos, 3, "geopos"), atpress, attemp, Buffers.pad(xin, 3, "xin"), xaz);
    return Buffers.head(xaz, 3);
  }
  /** Ecliptic or equatorial coordinates from xin = [azimuth, true altitude] (swe_ctx_azalt_rev): calcFlag SE_HOR2ECL or SE_HOR2EQU. */
  public double[] azaltRev(double jdUt, int calcFlag, double[] geopos, double[] xin) {
    double[] xout = Buffers.buf();
    lib.swe_ctx_azalt_rev(ptr(), jdUt, calcFlag, Buffers.pad(geopos, 3, "geopos"), Buffers.pad(xin, 2, "xin"), xout);
    return Buffers.head(xout, 2);
  }
  /** Temperature lapse rate dT/dh in K/m used by azalt (default 0.0065) (swe_ctx_set_lapse_rate). */
  public void setLapseRate(double lapseRate) {
    lib.swe_ctx_set_lapse_rate(ptr(), lapseRate);
  }
  // ------------------------------------------------------------------
  // Heliacal events and visibility (manual 8.17 - 8.19)
  // dgeo = [longitude, latitude, altitude in m]; datm = [pressure hPa,
  // temperature C, relative humidity %, meteorological range or ktot];
  // dobs = [age, Snellen ratio, binocular, magnification, aperture mm,
  // transmission] (manual 8.17)
  // ------------------------------------------------------------------
  /**
   * Next heliacal event of a planet or star (swe_ctx_heliacal_ut);
   * eventType SE_HELIACAL_RISING etc. Returns [0] start, [1] optimum,
   * [2] end of visibility (manual 8.17).
   */
  public double[] heliacalUt(double jdStart, double[] dgeo, double[] datm, double[] dobs, String object, int eventType, int helflag) {
    double[] d = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_heliacal_ut(ptr(), jdStart, Buffers.pad(dgeo, 3, "dgeo"), Buffers.pad(datm, 4, "datm"), Buffers.pad(dobs, 6, "dobs"), Buffers.star(object), eventType, helflag, d, serr);
    Buffers.check(ret, serr);
    return Buffers.head(d, 3);
  }
  /** Details of a heliacal event (swe_ctx_heliacal_pheno_ut), 50 values (manual 8.19). */
  public double[] heliacalPhenoUt(double jdUt, double[] dgeo, double[] datm, double[] dobs, String object, int eventType, int helflag) {
    double[] d = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_heliacal_pheno_ut(ptr(), jdUt, Buffers.pad(dgeo, 3, "dgeo"), Buffers.pad(datm, 4, "datm"), Buffers.pad(dobs, 6, "dobs"), Buffers.star(object), eventType, helflag, d, serr);
    Buffers.check(ret, serr);
    return Buffers.head(d, 50);
  }
  /** Limiting visual magnitude (swe_ctx_vis_limit_mag); exception only for C return code -1, "below horizon" (-2) is in {@link VisLimit#code}. */
  public VisLimit visLimitMag(double jdUt, double[] dgeo, double[] datm, double[] dobs, String object, int helflag) {
    double[] d = Buffers.buf();
    byte[] serr = Buffers.serr();
    int ret = lib.swe_ctx_vis_limit_mag(ptr(), jdUt, Buffers.pad(dgeo, 3, "dgeo"), Buffers.pad(datm, 4, "datm"), Buffers.pad(dobs, 6, "dobs"), Buffers.star(object), helflag, d, serr);
    if (ret != -2) {
      Buffers.check(ret, serr);
    }
    return new VisLimit(ret, Buffers.head(d, 8));
  }
}
