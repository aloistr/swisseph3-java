package ch.astro.swisseph3;

import static ch.astro.swisseph3.SweConst.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

/**
 * Tests of the wrappers added after the skeleton. Reference values from
 * swetest of the SE 3.02.00 release, built-in ephemeris, 19-dec-2026:
 *   swetest -edir/nonexistent -solecl -b1.1.2026 -n1 -head
 *   swetest -edir/nonexistent -lunecl -b1.1.2026 -n1 -head
 *   swetest -edir/nonexistent -solecl -local -geopos8.55,47.3667,400 -b1.1.2026 -n1 -head
 *   swetest -edir/nonexistent -rise -p0 -geopos8.55,47.3667,400 -b1.1.2026 -n1 -head
 *   swetest -edir/nonexistent -b30.9.1997 -ut14:00 -pf -xfAldebaran -fPls -head
 *   swetest -edir/nonexistent -b30.9.1997 -utc14:00 -p0 -fPl
 *   swetest -edir/nonexistent -b30.9.1997 -ut14:00 -p4 -orbel -head
 * Where swetest has no direct output, the test checks consistency with
 * other functions of the library (e.g. the Sun is at 0 deg at the time
 * returned by solcrossUt).
 */
class AllFunctionsTest {
  static final double EPS = 1e-7;
  static final String NO_FILES = "/nonexistent";
  static final double JD = SwissEph3.julday(1997, 9, 30, 14.0, true);
  static final double JD_TT = 2450722.084060242;   // swetest header "TT:"
  static final double LAT = 47.333333333;
  static final double LON = 8.583333333;
  static final double JD2026 = SwissEph3.julday(2026, 1, 1, 0.0, true);
  static final double[] ZURICH = {8.55, 47.3667, 400};
  static Context ctx() {
    Context c = new Context();
    c.setEphePath(NO_FILES);
    return c;
  }
  // ---------------- stateless ----------------
  @Test
  void statelessFunctions() {
    assertEquals("Lahiri", SwissEph3.getAyanamsaName(SE_SIDM_LAHIRI));
    assertNull(SwissEph3.getAyanamsaName(-5));
    // day of week: 0 = Monday (manual), checked against java.time
    int dow = LocalDate.of(1997, 9, 30).getDayOfWeek().getValue() - 1;
    assertEquals(dow, SwissEph3.dayOfWeek(JD));
    assertEquals(JD, SwissEph3.dateConversion(1997, 9, 30, 14.0, true), 1e-9);
    assertThrows(SwissEphException.class, () -> SwissEph3.dateConversion(1997, 2, 30, 0.0, true));
    assertEquals(Math.PI / 2, SwissEph3.radnorm(Math.PI / 2 + 2 * Math.PI), 1e-12);
    assertEquals(5.0, SwissEph3.degMidp(10.0, 0.0), 1e-12);
    assertEquals(355.0, SwissEph3.degMidp(350.0, 0.0), 1e-12);
    assertEquals(350.0, SwissEph3.difdegn(10.0, 20.0), 1e-12);
    assertEquals(-10.0, SwissEph3.difdeg2n(10.0, 20.0), 1e-12);
    assertEquals(-0.5, SwissEph3.difrad2n(1.0, 1.5), 1e-12);
    assertEquals(0.25, SwissEph3.radMidp(0.5, 0.0), 1e-12);
    int deg360 = 360 * 3600 * 100;
    assertEquals(100, SwissEph3.csnorm(deg360 + 100));
    assertEquals(deg360 - 100, SwissEph3.difcsn(0, 100));
    assertEquals(-100, SwissEph3.difcs2n(0, 100));
    assertEquals(3, SwissEph3.d2l(2.6));
    assertNotNull(SwissEph3.cs2timestr(12 * 360000 + 34 * 6000 + 56 * 100, ':', false));
    assertNotNull(SwissEph3.cs2degstr(12 * 360000));
    assertNotNull(SwissEph3.cs2lonlatstr(8 * 360000, 'E', 'W'));
    assertTrue(SwissEph3.getLibraryPath().contains("swisseph3"));
  }
  @Test
  void utcTimeZone() {
    // 14:00 local time at UTC+2 is 12:00 UTC
    DateTime u = SwissEph3.utcTimeZone(new DateTime(1997, 9, 30, 14, 0, 0.0), 2.0);
    assertEquals(30, u.day);
    assertEquals(12, u.hour);
    assertEquals(0, u.minute);
  }
  @Test
  void cotransRoundTrip() {
    double eps = 23.4392911;
    double[] equ = SwissEph3.cotrans(new double[] {100.0, 5.0, 1.0}, -eps);
    double[] ecl = SwissEph3.cotrans(equ, eps);
    assertEquals(100.0, ecl[0], 1e-9);
    assertEquals(5.0, ecl[1], 1e-9);
    assertEquals(6, SwissEph3.cotransSp(new double[] {100.0, 5.0, 1.0, 1.0, 0.0, 0.0}, eps).length);
    assertThrows(IllegalArgumentException.class, () -> SwissEph3.cotrans(new double[] {1.0}, eps));
  }
  @Test
  void refraction() {
    double app = SwissEph3.refrac(10.0, 1013.25, 15.0, SE_TRUE_TO_APP);
    assertTrue(app > 10.0 && app < 10.2, "apparent altitude " + app);
    Refraction r = SwissEph3.refracExtended(10.0, 0.0, 1013.25, 15.0, 0.0065, SE_TRUE_TO_APP);
    assertEquals(4, r.dret.length);
    assertEquals(10.0, r.dret[0], 1e-9);
  }
  // ---------------- time ----------------
  @Test
  void utcAndDeltaT() {
    try (Context c = ctx()) {
      UtcJd u = c.utcToJd(1997, 9, 30, 14, 0, 0.0, true);
      assertEquals(2450722.084064630, u.jdTt, 1e-9);
      assertEquals(2450722.083337721, u.jdUt1, 1e-9);
      DateTime back = c.jdetToUtc(u.jdTt, true);
      assertEquals(14, back.hour);
      assertEquals(0.0, back.minute * 60 + back.second, 1e-3);
      DateTime back1 = c.jdut1ToUtc(u.jdUt1, true);
      assertEquals(14, back1.hour);
      // swetest header: delta t: 62.804908 sec
      assertEquals(62.804908, c.deltat(JD) * 86400, 1e-6);
      assertEquals(62.804908, c.deltatEx(JD, SEFLG_SWIEPH).value * 86400, 1e-6);
      // sidereal time from ARMC of swetest -house (227.9373059) minus longitude
      assertEquals((227.9373059 - LON) / 15.0, c.sidtime(JD), 1e-7);
      assertEquals(c.timeEqu(JD), c.lmtToLat(JD, 0.0) - JD, 1e-6);
      assertEquals(JD, c.latToLmt(c.lmtToLat(JD, LON), LON), 1e-6);
      double tid = c.getTidAcc();
      c.setTidAcc(-25.8);
      assertEquals(-25.8, c.getTidAcc(), 1e-12);
      c.setTidAcc(tid);
      c.setDeltaTUserdef(0.001);
      assertEquals(0.001, c.deltat(JD), 1e-12);
      c.setDeltaTUserdef(SE_DELTAT_AUTOMATIC);
      assertEquals(62.804908, c.deltat(JD) * 86400, 1e-6);
      c.setInterpolateNut(true);
      c.setInterpolateNut(false);
      double[] nut = c.calcUt(JD, SE_ECL_NUT, 0).xx;
      assertEquals(c.sidtime(JD), c.sidtime0(JD, nut[0], nut[2]), 1e-6);
    }
  }
  // ---------------- positions ----------------
  @Test
  void ayanamsaVariants() {
    try (Context c = ctx()) {
      c.setSidMode(SE_SIDM_LAHIRI, 0, 0);
      double aya = 23 + 49 / 60.0 + 28.2828 / 3600.0;   // swetest header, Lahiri
      assertEquals(aya, c.getAyanamsaExUt(JD, 0), 1e-7);
      assertEquals(aya, c.getAyanamsaEx(JD_TT, 0), 1e-7);
      assertEquals(c.getAyanamsaUt(JD), c.getAyanamsa(JD_TT), 1e-9);
    }
  }
  @Test
  void calcVariants() {
    try (Context c = ctx()) {
      Calc ut = c.calcUt(JD, SE_MARS, 0);
      Calc tt = c.calc(JD_TT, SE_MARS, 0);
      assertEquals(ut.longitude(), tt.longitude(), 1e-8);
      // planetocentric Mars from the Earth = geocentric Mars (light-time aside: compare loosely)
      Calc pc = c.calcPctr(JD_TT, SE_MARS, SE_EARTH, 0);
      assertEquals(tt.longitude(), pc.longitude(), 0.01);
      c.setTopo(LON, LAT, 400);
      Calc topo = c.calcUt(JD, SE_MOON, SEFLG_TOPOCTR);
      Calc geo = c.calcUt(JD, SE_MOON, 0);
      assertNotEquals(geo.longitude(), topo.longitude(), 1e-3);
    }
  }
  @Test
  void orbitalElements() {
    try (Context c = ctx()) {
      double[] el = c.getOrbitalElements(JD_TT, SE_MARS, 0);
      assertEquals(50, el.length);
      // swetest -orbel: semiaxis 1.523673, eccentricity 0.093443, inclination 1.849926
      assertEquals(1.523673, el[0], 1e-6);
      assertEquals(0.093443, el[1], 1e-6);
      assertEquals(1.849926, el[2], 1e-6);
      OrbitDistance d = c.orbitMaxMinTrueDistance(JD_TT, SE_MARS, 0);
      assertTrue(d.min < d.trueDistance && d.trueDistance < d.max);
    }
  }
  @Test
  void phenoAndNodes() {
    try (Context c = ctx()) {
      double[] p = c.phenoUt(JD, SE_MOON, 0);
      assertEquals(20, p.length);
      assertTrue(p[1] >= 0 && p[1] <= 1, "phase " + p[1]);
      assertArrayEquals(p, c.pheno(JD_TT, SE_MOON, 0), 1e-9);
      // mean node of the Moon by nod_aps = SE_MEAN_NODE of swe_calc (swetest: 168.6199572)
      NodAps n = c.nodApsUt(JD, SE_MOON, 0, SE_NODBIT_MEAN);
      assertEquals(168.6199572, n.asc[0], 1e-6);
      assertEquals(n.asc[0], c.nodAps(JD_TT, SE_MOON, 0, SE_NODBIT_MEAN).asc[0], 1e-8);
    }
  }
  @Test
  void fileData() {
    try (Context c = ctx()) {
      c.calcUt(JD, SE_SUN, 0);
      FileData f = c.getCurrentFileData(0);
      assertNotNull(f);
      assertNotNull(f.path);
      assertNull(c.getCurrentFileData(1));   // unused in SE3 (manual)
      c.getDenum();
    }
  }
  // ---------------- houses ----------------
  @Test
  void housesVariants() {
    try (Context c = ctx()) {
      Houses h = c.houses(JD, LAT, LON, 'P');
      double eps = c.calcUt(JD, SE_ECL_NUT, 0).xx[0];   // true obliquity
      Houses ha = c.housesArmc(h.ascmc[SE_ARMC], LAT, eps, 'P');
      Houses hx = c.housesEx(JD, 0, LAT, LON, 'P');
      Houses hae = c.housesArmcEx2(h.ascmc[SE_ARMC], LAT, eps, 'P');
      for (int i = 1; i <= 12; i++) {
        assertEquals(h.cusps[i], ha.cusps[i], 1e-7, "armc house " + i);
        assertEquals(h.cusps[i], hx.cusps[i], 1e-9, "ex house " + i);
        assertEquals(h.cusps[i], hae.cusps[i], 1e-7, "armc_ex2 house " + i);
      }
      assertEquals(0.0, ha.cusps[0], 0.0);
      // a point on cusp 1 (ecliptic latitude 0) is at house position 1.0
      ValueWarning hp = c.housePos(h.ascmc[SE_ARMC], LAT, eps, 'P', new double[] {h.cusps[1], 0.0});
      assertEquals(1.0, hp.value, 1e-6);
      double g = c.gauquelinSector(JD, SE_SUN, null, 0, 0, new double[] {LON, LAT, 400}, 1013.25, 15);
      assertTrue(g >= 1 && g < 37, "sector " + g);
      // swetest -house8.583333333,47.333333333,P -sid1: house 1 266.6112602, house 2 317.2358697
      c.setSidMode(SE_SIDM_LAHIRI, 0, 0);
      Houses hs = c.housesEx(JD, SEFLG_SIDEREAL, LAT, LON, 'P');
      assertEquals(266.6112602, hs.cusps[1], EPS);
      assertEquals(317.2358697, hs.cusps[2], EPS);
    }
  }
  // ---------------- fixed stars ----------------
  @Test
  void fixedStars() {
    try (Context c = ctx()) {
      // swetest: Aldebaran,alTau  69.7593417   0.0000856
      Star s = c.fixstarUt("Aldebaran", JD, SEFLG_SPEED);
      assertEquals("Aldebaran,alTau", s.name);
      assertEquals(69.7593417, s.calc.longitude(), EPS);
      assertEquals(0.0000856, s.calc.longitudeSpeed(), EPS);
      assertEquals(69.7593417, c.fixstar2Ut("Aldebaran", JD, 0).calc.longitude(), EPS);
      assertEquals(69.7593417, c.fixstar("Aldebaran", JD_TT, 0).calc.longitude(), 1e-6);
      assertEquals(69.7593417, c.fixstar2(",alTau", JD_TT, 0).calc.longitude(), 1e-6);
      StarMag m = c.fixstarMag("Aldebaran");
      assertEquals(m.mag, c.fixstar2Mag("Aldebaran").mag, 0.0);
      assertThrows(SwissEphException.class, () -> c.fixstarUt("NoSuchStarXyz", JD, 0));
    }
  }
  // ---------------- crossings ----------------
  @Test
  void crossings() {
    try (Context c = ctx()) {
      double eq = c.solcrossUt(0.0, JD2026, 0);
      assertEquals(0.0, SwissEph3.difdeg2n(c.calcUt(eq, SE_SUN, 0).longitude(), 0.0), 1e-6);
      double eqTt = c.solcross(0.0, JD2026, 0);
      assertEquals(eqTt - eq, c.deltat(eq), 1e-6);
      double mc = c.mooncrossUt(90.0, JD2026, 0);
      assertEquals(0.0, SwissEph3.difdeg2n(c.calcUt(mc, SE_MOON, 0).longitude(), 90.0), 1e-6);
      assertTrue(c.mooncross(90.0, JD2026, 0) > JD2026);
      MoonNodeCross n = c.mooncrossNodeUt(JD2026, 0);
      assertEquals(0.0, n.lat, 1e-6);
      assertTrue(c.mooncrossNode(JD2026, 0).jd > JD2026);
      double hc = c.helioCrossUt(SE_MARS, 0.0, JD2026, 0, 1);
      assertEquals(0.0, SwissEph3.difdeg2n(c.calcUt(hc, SE_MARS, SEFLG_HELCTR).longitude(), 0.0), 1e-5);
      assertTrue(c.helioCross(SE_MARS, 0.0, JD2026, 0, 1) > JD2026);
    }
  }
  // ---------------- eclipses ----------------
  @Test
  void eclipses() {
    try (Context c = ctx()) {
      // swetest: annular solar 17.02.2026 ... 2461089.008295
      EclipseWhen s = c.solEclipseWhenGlob(JD2026, 0, 0, false);
      assertEquals(2461089.008295, s.tret[0], 1e-6);
      assertTrue((s.flags & SE_ECL_ANNULAR) != 0);
      EclipseWhere w = c.solEclipseWhere(s.tret[0], 0);
      assertEquals(10, w.geopos.length);
      EclipseAttr how = c.solEclipseHow(s.tret[0], 0, new double[] {w.geopos[0], w.geopos[1], 0});
      assertTrue(how.flags != 0);
      // swetest: total lunar eclipse 3.03.2026 ... 2461102.981747
      EclipseWhen l = c.lunEclipseWhen(JD2026, 0, 0, false);
      assertEquals(2461102.981747, l.tret[0], 1e-6);
      assertTrue((l.flags & SE_ECL_TOTAL) != 0);
      EclipseAttr lh = c.lunEclipseHow(l.tret[0], 0, ZURICH);
      assertTrue(lh.attr[0] > 1.0, "umbral magnitude " + lh.attr[0]);
      // swetest -local Zurich: partial 12.08.2026 ... 2461265.262532
      EclipseLocal loc = c.solEclipseWhenLoc(JD2026, 0, ZURICH, false);
      assertEquals(2461265.262532, loc.tret[0], 1e-6);
      assertTrue((loc.flags & SE_ECL_PARTIAL) != 0);
      EclipseLocal ll = c.lunEclipseWhenLoc(JD2026, 0, ZURICH, false);
      assertTrue(ll.tret[0] > JD2026);
      EclipseWhen back = c.lunEclipseWhen(JD2026, 0, 0, true);
      assertTrue(back.tret[0] < JD2026);
    }
  }
  @Test
  void occultations() {
    try (Context c = ctx()) {
      // one try: only the next conjunction of the Moon with Aldebaran
      EclipseWhen g = c.lunOccultWhenGlob(JD2026, 0, "Aldebaran", 0, 0, false, true);
      assertTrue(g.tret[0] > JD2026);
      EclipseLocal l = c.lunOccultWhenLoc(JD2026, 0, "Aldebaran", 0, ZURICH, false, true);
      assertTrue(l.tret[0] > JD2026);
      if (g.flags != 0) {
        assertEquals(10, c.lunOccultWhere(g.tret[0], 0, "Aldebaran", 0).geopos.length);
      }
    }
  }
  // ---------------- rise, set, horizon ----------------
  @Test
  void riseSetAndHorizon() {
    try (Context c = ctx()) {
      // swetest -rise: rise 1.01.2026 07:13:06.3, set 15:45:46.5 (UT);
      // swetest passes atpress 1013.25, attemp 15 (swetest.c:886, 2958)
      OptionalDouble rise = c.riseTrans(JD2026, SE_SUN, null, 0, SE_CALC_RISE, ZURICH, 1013.25, 15);
      OptionalDouble set = c.riseTrans(JD2026, SE_SUN, null, 0, SE_CALC_SET, ZURICH, 1013.25, 15);
      assertEquals(SwissEph3.julday(2026, 1, 1, 7 + 13 / 60.0 + 6.3 / 3600, true), rise.getAsDouble(), 1e-6);
      assertEquals(SwissEph3.julday(2026, 1, 1, 15 + 45 / 60.0 + 46.5 / 3600, true), set.getAsDouble(), 1e-6);
      assertTrue(c.riseTransTrueHor(JD2026, SE_SUN, null, 0, SE_CALC_RISE, ZURICH, 0, 0, 0).isPresent());
      // Sun circumpolar in the polar night at 80 deg north: no rising
      OptionalDouble polar = c.riseTrans(JD2026, SE_SUN, null, 0, SE_CALC_RISE, new double[] {0, 80, 0}, 0, 0);
      assertFalse(polar.isPresent());
      double[] pos = c.calcUt(JD, SE_SUN, 0).xx;
      double[] hor = c.azalt(JD, SE_ECL2HOR, ZURICH, 1013.25, 15, new double[] {pos[0], pos[1], pos[2]});
      assertEquals(3, hor.length);
      double[] ecl = c.azaltRev(JD, SE_HOR2ECL, ZURICH, new double[] {hor[0], hor[1]});
      assertEquals(pos[0], ecl[0], 1e-6);
      c.setLapseRate(0.0065);
    }
  }
  // ---------------- heliacal ----------------
  @Test
  void heliacal() {
    try (Context c = ctx()) {
      double[] dgeo = {8.55, 47.3667, 400};
      double[] datm = {1013.25, 15, 40, 0};
      double[] dobs = {36, 1, 0, 0, 0, 0};
      VisLimit v = c.visLimitMag(JD, dgeo, datm, dobs, "Venus", 0);
      assertEquals(8, v.dret.length);
      double[] h = c.heliacalUt(JD2026, dgeo, datm, dobs, "Venus", SE_HELIACAL_RISING, 0);
      assertTrue(h[0] > JD2026);
      assertEquals(50, c.heliacalPhenoUt(h[0], dgeo, datm, dobs, "Venus", SE_HELIACAL_RISING, 0).length);
    }
  }
  // ---------------- settings ----------------
  @Test
  void settings() {
    try (Context c = ctx()) {
      double before = c.calcUt(JD, SE_SUN, 0).longitude();
      c.closeFiles();
      c.setEphePath(NO_FILES);
      assertEquals(before, c.calcUt(JD, SE_SUN, 0).longitude(), 0.0);
      c.setJplFile("de441.eph");
      assertNotNull(c.rawPointer());
    }
  }
}
