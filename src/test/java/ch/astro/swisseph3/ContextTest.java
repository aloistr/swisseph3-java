package ch.astro.swisseph3;

import static ch.astro.swisseph3.SweConst.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

/**
 * Reference values: swetest of the SE 3.02.00 release (tag v3.02.00,
 * fe807f3), built-in ephemeris (-edir/nonexistent), 19-dec-2026:
 *   swetest -b30.9.1997 -ut14:00 -p0123456789m -fPlsj -head -eswe -edir/nonexistent
 *   swetest -b30.9.1997 -ut14:00 -p -house8.583333333,47.333333333,P -fPl -head -edir/nonexistent
 *   swetest -b30.9.1997 -ut14:00 -p0 -sid1 -fPl -edir/nonexistent
 *   swetest -b30.9.1997 -ut14:00 -p -house8.583333333,70,P -fPl -head -edir/nonexistent
 * swetest prints 7 decimals: tolerance 1e-7 degrees.
 */
class ContextTest {
  static final double EPS = 1e-7;
  // 30 Sep 1997 14:00 UT, Zollikon 47n20 8e35 (as the serust README example)
  static final double JD = SwissEph3.julday(1997, 9, 30, 14.0, true);
  static final double LAT = 47.333333333;
  static final double LON = 8.583333333;
  static final String NO_FILES = "/nonexistent";
  // Sun .. Pluto, mean node: longitude, speed (swetest -fPlsj)
  static final double[][] PLANETS = {
    {SE_SUN, 187.4420566, 0.9832471},
    {SE_MOON, 175.3105292, 11.7943242},
    {SE_MERCURY, 177.0345500, 1.7908906},
    {SE_VENUS, 231.2516664, 1.1342465},
    {SE_MARS, 241.1545516, 0.7004551},
    {SE_JUPITER, 312.1890159, -0.0253421},
    {SE_SATURN, 17.6599721, -0.0770806},
    {SE_URANUS, 304.8163326, -0.0114528},
    {SE_NEPTUNE, 297.2003234, -0.0047181},
    {SE_PLUTO, 243.4607621, 0.0253703},
    {SE_MEAN_NODE, 168.6199572, -0.0529937},
  };
  @Test
  void version() {
    assertEquals("3.02.00", SwissEph3.version());
  }
  @Test
  void juldayRevjul() {
    assertEquals(2450722.083333333, JD, 1e-9);
    CalendarDate d = SwissEph3.revjul(JD, true);
    assertEquals(1997, d.year);
    assertEquals(9, d.month);
    assertEquals(30, d.day);
    assertEquals(14.0, d.hour, 1e-6);
  }
  @Test
  void stateless() {
    assertEquals(10.0, SwissEph3.degnorm(370.0), 0.0);
    assertEquals("Placidus", SwissEph3.houseName('P'));
  }
  @Test
  void planets() {
    try (Context ctx = new Context()) {
      ctx.setEphePath(NO_FILES);
      for (double[] p : PLANETS) {
        Calc c = ctx.calcUt(JD, (int) p[0], SEFLG_SPEED);
        String name = ctx.getPlanetName((int) p[0]);
        assertEquals(p[1], c.longitude(), EPS, name);
        assertEquals(p[2], c.longitudeSpeed(), EPS, name);
      }
    }
  }
  @Test
  void splitDeg() {
    try (Context ctx = new Context()) {
      ctx.setEphePath(NO_FILES);
      Calc sun = ctx.calcUt(JD, SE_SUN, SEFLG_SPEED);
      // swetest -fPZ: "Sun 7 li 26'31.4038"
      SplitDeg d = ctx.splitDeg(sun.longitude(), SE_SPLIT_DEG_ZODIACAL | SE_SPLIT_DEG_ROUND_SEC);
      assertEquals(7, d.deg);
      assertEquals(26, d.min);
      assertEquals(31, d.sec);
      assertEquals(6, d.sign);   // Libra
      assertEquals("Sun", ctx.getPlanetName(SE_SUN));
    }
  }
  @Test
  void housesPlacidus() {
    double[] cusps = {0, 290.4357832, 341.0603927, 22.9183368, 50.3773791, 70.8229673, 89.2980287,
      110.4357832, 161.0603927, 202.9183368, 230.3773791, 250.8229673, 269.2980287};
    try (Context ctx = new Context()) {
      Houses h = ctx.houses(JD, LAT, LON, 'P');
      assertEquals(13, h.cusps.length);
      assertFalse(h.porphyryFallback);
      assertEquals(0.0, h.cusps[0], 0.0);
      for (int i = 1; i <= 12; i++) {
        assertEquals(cusps[i], h.cusps[i], EPS, "house " + i);
      }
      assertEquals(290.4357832, h.ascmc[SE_ASC], EPS);
      assertEquals(230.3773791, h.ascmc[SE_MC], EPS);
      assertEquals(227.9373059, h.ascmc[SE_ARMC], EPS);
      assertEquals(147.4049316, h.ascmc[SE_VERTEX], EPS);
      Houses h2 = ctx.housesEx2(JD, 0, LAT, LON, 'P');
      assertEquals(cusps[1], h2.cusps[1], EPS);
      assertNotNull(h2.cuspSpeed);
    }
  }
  @Test
  void housesPolarFallback() {
    // swetest: "error: House method Placidus failed, Porphyry calculated instead"
    try (Context ctx = new Context()) {
      Houses h = ctx.houses(JD, 70.0, LON, 'P');
      assertTrue(h.porphyryFallback);
      assertEquals(238.4322667, h.cusps[1], EPS);
      assertEquals(295.7473042, h.cusps[2], EPS);
      Houses h2 = ctx.housesEx2(JD, 0, 70.0, LON, 'P');
      assertTrue(h2.porphyryFallback);
      assertNotNull(h2.warning);
    }
  }
  @Test
  void gauquelinHas37Sectors() {
    try (Context ctx = new Context()) {
      assertEquals(37, ctx.houses(JD, LAT, LON, 'G').cusps.length);
    }
  }
  @Test
  void sidereal() {
    try (Context ctx = new Context()) {
      ctx.setEphePath(NO_FILES);
      ctx.setSidMode(SE_SIDM_LAHIRI, 0, 0);
      Calc sun = ctx.calcUt(JD, SE_SUN, SEFLG_SIDEREAL);
      assertEquals(163.6175336, sun.longitude(), EPS);
      // swetest: ayanamsa = 23 deg 49'28.2828 (Lahiri)
      double aya = 23 + 49 / 60.0 + 28.2828 / 3600.0;
      assertEquals(aya, ctx.getAyanamsaExUt(JD, 0), 1e-7);
    }
  }
  @Test
  void contextsAreIndependent() {
    // a sidereal mode in one context does not change another context
    try (Context a = new Context(); Context b = new Context()) {
      a.setEphePath(NO_FILES);
      b.setEphePath(NO_FILES);
      a.setSidMode(SE_SIDM_LAHIRI, 0, 0);
      assertEquals(163.6175336, a.calcUt(JD, SE_SUN, SEFLG_SIDEREAL).longitude(), EPS);
      assertEquals(187.4420566, b.calcUt(JD, SE_SUN, 0).longitude(), EPS);
    }
  }
  @Test
  void oneContextPerThread() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(8);
    try {
      List<Future<Double>> results = new ArrayList<>();
      for (int t = 0; t < 32; t++) {
        final int sid = (t % 2 == 0) ? -1 : SE_SIDM_LAHIRI;
        results.add(pool.submit(() -> {
          try (Context ctx = new Context()) {
            ctx.setEphePath(NO_FILES);
            int flags = 0;
            if (sid >= 0) {
              ctx.setSidMode(sid, 0, 0);
              flags = SEFLG_SIDEREAL;
            }
            double lon = 0;
            for (int i = 0; i < 200; i++) {
              lon = ctx.calcUt(JD, SE_SUN, flags).longitude();
            }
            return lon;
          }
        }));
      }
      for (int t = 0; t < results.size(); t++) {
        double expected = (t % 2 == 0) ? 187.4420566 : 163.6175336;
        assertEquals(expected, results.get(t).get(), EPS, "task " + t);
      }
    } finally {
      pool.shutdown();
    }
  }
  @Test
  void closedContextThrows() {
    Context ctx = new Context();
    ctx.close();
    ctx.close();
    assertThrows(IllegalStateException.class, () -> ctx.calcUt(JD, SE_SUN, 0));
  }
  @Test
  void errorBecomesException() {
    // asteroid file not available: the C function returns ERR with a message
    try (Context ctx = new Context()) {
      ctx.setEphePath(NO_FILES);
      SwissEphException e = assertThrows(SwissEphException.class,
        () -> ctx.calcUt(JD, SE_AST_OFFSET + 433, 0));
      assertTrue(e.getCode() < 0);
      assertNotNull(e.getMessage());
    }
  }
}
