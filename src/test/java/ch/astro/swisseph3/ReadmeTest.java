package ch.astro.swisseph3;

import static ch.astro.swisseph3.SweConst.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/**
 * The code examples of README.md, unchanged apart from the asserts, so that
 * `mvn test` compiles and runs them (as serust runs its README examples).
 * Keep this file and README.md in step.
 */
class ReadmeTest {
  @Test
  void calculatingAChart() {
    String[] signs = {"Ari", "Tau", "Gem", "Cnc", "Leo", "Vir", "Lib", "Sco", "Sgr", "Cap", "Aqr", "Psc"};
    // 30 Sep 1997, 14:00 UT, Zollikon 47n20 8e35
    double jdUt = SwissEph3.julday(1997, 9, 30, 14.0, true);
    try (Context ctx = new Context()) {
      int[] planets = {SE_SUN, SE_MOON, SE_MERCURY, SE_VENUS, SE_MARS, SE_JUPITER,
                       SE_SATURN, SE_URANUS, SE_NEPTUNE, SE_PLUTO, SE_MEAN_NODE};
      for (int body : planets) {
        Calc p = ctx.calcUt(jdUt, body, SEFLG_SPEED);
        SplitDeg d = ctx.splitDeg(p.longitude(), SE_SPLIT_DEG_ZODIACAL | SE_SPLIT_DEG_ROUND_SEC);
        String retro = p.longitudeSpeed() < 0 ? " R" : "";
        System.out.printf("%-10s %2d %s %02d'%02d\"%s%n", ctx.getPlanetName(body),
                          d.deg, signs[d.sign], d.min, d.sec, retro);
        if (body == SE_SUN) {
          // chart_example.txt: Sun 7°26'31" Lib
          assertEquals("7 Lib 26 31", d.deg + " " + signs[d.sign] + " " + d.min + " " + d.sec);
        }
      }
      // houses: Placidus; cusps[1] = house 1 .. cusps[12] = house 12
      Houses h = ctx.houses(jdUt, 47 + 20 / 60.0, 8 + 35 / 60.0, 'P');
      System.out.printf("ASC %.4f  MC %.4f%n", h.ascmc[SE_ASC], h.ascmc[SE_MC]);
      for (int i = 1; i <= 12; i++) {
        System.out.printf("house %2d  %.4f%n", i, h.cusps[i]);
      }
      // chart_example.txt: ASC 20°26'09" Cap
      assertEquals(270 + 20 + 26 / 60.0 + 9 / 3600.0, h.cusps[1], 0.0002);
      // section Asteroids
      int[] asteroids = {SE_CHIRON, SE_PHOLUS, SE_CERES, SE_PALLAS, SE_JUNO, SE_VESTA};
      for (int body : asteroids) {
        System.out.println(ctx.getPlanetName(body) + " " + ctx.calcUt(jdUt, body, 0).longitude());
      }
    }
  }
  @Test
  void datesAndTimes() {
    try (Context ctx = new Context()) {
      java.time.ZonedDateTime t = java.time.ZonedDateTime.of(1997, 9, 30, 16, 0, 0, 0,
          java.time.ZoneId.of("Europe/Zurich")).withZoneSameInstant(java.time.ZoneOffset.UTC);
      UtcJd jd = ctx.utcToJd(t.getYear(), t.getMonthValue(), t.getDayOfMonth(),
                             t.getHour(), t.getMinute(), t.getSecond(), true);
      Calc moon = ctx.calcUt(jd.jdUt1, SE_MOON, 0);
      DateTime back = ctx.jdut1ToUtc(jd.jdUt1, true);
      // swetest -utc14:00: UT 2450722.083337721
      assertEquals(2450722.083337721, jd.jdUt1, 1e-9);
      assertEquals(14, back.hour);
      assertTrue(moon.longitude() > 0);
    }
  }
  @Test
  void threadSafety() throws Exception {
    double jdUt = SwissEph3.julday(1997, 9, 30, 14.0, true);
    java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(4);
    java.util.List<java.util.concurrent.Future<Double>> results = new java.util.ArrayList<>();
    for (int body : new int[] {SE_SUN, SE_MOON, SE_MARS}) {
      results.add(pool.submit(() -> {
        try (Context c = new Context()) {      // one context per task
          return c.calcUt(jdUt, body, 0).longitude();
        }
      }));
    }
    for (java.util.concurrent.Future<Double> f : results) {
      System.out.println(f.get());
    }
    pool.shutdown();
    // swetest: Sun 187.4420566
    assertEquals(187.4420566, results.get(0).get(), 1e-7);
  }
}
