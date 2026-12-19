package ch.astro.swisseph3.examples;

import static ch.astro.swisseph3.SweConst.*;

import ch.astro.swisseph3.Calc;
import ch.astro.swisseph3.Context;
import ch.astro.swisseph3.FileData;
import ch.astro.swisseph3.Houses;
import ch.astro.swisseph3.SwissEph3;
import ch.astro.swisseph3.SwissEphException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Minimal natal chart calculation with swisseph3-java (Java binding of
 * Swiss Ephemeris 3). Port of chart_example.rs of the Rust binding (itself a
 * port of chart_example.py of pyswisseph3); the output is the same. It uses
 * the constant names of the C library (SE_SUN, SEFLG_SPEED, ...) and the
 * house cusps in C numbering (cusps[1] is house 1).
 *
 * <pre>
 *   java ... ch.astro.swisseph3.examples.ChartExample [date [time [lat [lon [place]]]]]
 *
 *   date  YYYY-MM-DD (Gregorian calendar)
 *   time  HH:MM or HH:MM:SS in UTC (no time zones)
 *   lat   geographic latitude, degrees and minutes: 47n20 (s for south)
 *   lon   geographic longitude, degrees and minutes: 8e35 (w for west)
 *         (decimal degrees also work, north and east positive: 47.3333)
 *   place name of the place, only for the output; in quotes if it has
 *         spaces (default: Zollikon, Switzerland with the default
 *         coordinates, else none)
 * </pre>
 *
 * Missing arguments are taken from the built-in example, the Swiss
 * Ephemeris birth chart: 30 Sept 1997, 16:00 local time = 14:00 UTC,
 * Zollikon, Switzerland (47n20, 8e35),
 * https://www.astro.com/swisseph/swephchart_e.htm
 *
 * <p>Swiss Ephemeris 3 has the planets of 1200-2400 compiled into the
 * library; for this period no ephemeris files are needed. The program
 * reports whether the compiled-in data or a file in EPHE_PATH was used.
 */
public final class ChartExample {
  /** Directory with sepl_*.se3 etc.; adjust. */
  static final String EPHE_PATH = "/usr/share/sweph/ephe";
  static final String[] SIGNS = {"Ari", "Tau", "Gem", "Cnc", "Leo", "Vir", "Lib", "Sco", "Sgr", "Cap", "Aqr", "Psc"};
  static final int[] PLANETS = {
    SE_SUN, SE_MOON, SE_MERCURY, SE_VENUS, SE_MARS, SE_JUPITER,
    SE_SATURN, SE_URANUS, SE_NEPTUNE, SE_PLUTO, SE_MEAN_NODE, SE_CHIRON,
  };
  /** Aspect name, angle, orb. */
  static final Object[][] ASPECTS = {
    {"Conjunction", 0.0, 8.0},
    {"Opposition", 180.0, 8.0},
    {"Trine", 120.0, 7.0},
    {"Square", 90.0, 7.0},
    {"Sextile", 60.0, 5.0},
  };
  private ChartExample() {}
  /** Position of one planet. */
  static final class Planet {
    final String name;
    final double lon;
    final double speed;
    Planet(String name, double lon, double speed) {
      this.name = name;
      this.lon = lon;
      this.speed = speed;
    }
  }
  /** Ecliptic longitude -> 15°23'07" Ari. */
  static String fmtLon(double lon) {
    int sign = (int) Math.floor(lon / 30.0);
    double d = lon % 30.0;
    int deg = (int) d;
    double m = (d - deg) * 60.0;
    int mi = (int) m;
    int sec = (int) Math.round((m - mi) * 60.0);
    if (sec == 60) {
      sec = 0;
      mi += 1;
    }
    if (mi == 60) {
      mi = 0;
      deg += 1;
    }
    return String.format(Locale.ROOT, "%2d°%02d'%02d\" %s", deg, mi, sec, SIGNS[sign % 12]);
  }
  /** 47n20 or 8e35 (degrees, letter, minutes) or decimal -> degrees; null if invalid. */
  static Double parseCoord(String s, char pos, char neg) {
    s = s.toLowerCase(Locale.ROOT);
    char[] letters = {pos, neg};
    double[] signs = {1.0, -1.0};
    try {
      for (int k = 0; k < 2; k++) {
        int i = s.indexOf(letters[k]);
        if (i >= 0) {
          int d = Integer.parseInt(s.substring(0, i));
          String minute = s.substring(i + 1);
          int m = minute.isEmpty() ? 0 : Integer.parseInt(minute);
          return signs[k] * (d + m / 60.0);
        }
      }
      return Double.parseDouble(s);
    } catch (NumberFormatException e) {
      return null;
    }
  }
  /** Degrees -> 47n20 / 8e35 (rounded to the minute). */
  static String fmtCoord(double x, char pos, char neg) {
    long m = Math.round(Math.abs(x) * 60.0);
    char letter = x >= 0.0 ? pos : neg;
    return String.format(Locale.ROOT, "%d%c%02d", m / 60, letter, m % 60);
  }
  static List<Planet> planetPositions(Context ctx, double jdUt, PrintWriter out) {
    int flags = SEFLG_SWIEPH | SEFLG_SPEED;
    List<Planet> result = new ArrayList<>();
    for (int p : PLANETS) {
      String name = ctx.getPlanetName(p);
      try {
        Calc c = ctx.calcUt(jdUt, p, flags);
        result.add(new Planet(name, c.xx[0], c.xx[3]));
      } catch (SwissEphException e) {
        // e.g. outside 1200-2400 without sepl_*.se3
        out.println("  skipped " + name + ": " + e.getMessage());
      }
    }
    return result;
  }
  /** Aspects between all pairs of planets, printed. */
  static void printAspects(List<Planet> pos, PrintWriter out) {
    for (int i = 0; i < pos.size(); i++) {
      for (int j = i + 1; j < pos.size(); j++) {
        double diff = Math.abs(pos.get(i).lon - pos.get(j).lon) % 360.0;
        if (diff > 180.0) {
          diff = 360.0 - diff;
        }
        for (Object[] a : ASPECTS) {
          double angle = (Double) a[1];
          double orb = (Double) a[2];
          if (Math.abs(diff - angle) <= orb) {
            out.println(String.format(Locale.ROOT, "  %-12s %-12s %-12s orb %+.2f°",
              pos.get(i).name, a[0], pos.get(j).name, diff - angle));
          }
        }
      }
    }
  }
  static void usage(String msg) {
    System.err.println("error: " + msg);
    System.err.println("usage: ChartExample [date [time [lat [lon [place]]]]]");
    System.err.println("  date YYYY-MM-DD, time HH:MM[:SS] UTC, lat 47n20, lon 8e35, place name");
    System.exit(2);
  }
  static String arg(String[] args, int i, String dflt) {
    return i < args.length ? args[i] : dflt;
  }
  /** The chart for the command line arguments, written to out. */
  static void run(String[] args, PrintWriter out) {
    String date = arg(args, 0, "1997-09-30");
    String time = arg(args, 1, "14:00");
    String latS = arg(args, 2, "47n20");
    String lonS = arg(args, 3, "8e35");
    String[] ymd = date.split("-");
    String[] hms = time.split(":");
    int year = 0;
    int month = 0;
    int day = 0;
    int hour = 0;
    int minute = 0;
    int second = 0;
    try {
      if (ymd.length != 3 || hms.length < 2 || hms.length > 3) {
        throw new NumberFormatException();
      }
      year = Integer.parseInt(ymd[0]);
      month = Integer.parseInt(ymd[1]);
      day = Integer.parseInt(ymd[2]);
      hour = Integer.parseInt(hms[0]);
      minute = Integer.parseInt(hms[1]);
      second = hms.length == 3 ? Integer.parseInt(hms[2]) : 0;
    } catch (NumberFormatException e) {
      usage("date must be YYYY-MM-DD and time HH:MM or HH:MM:SS");
    }
    Double lat = parseCoord(latS, 'n', 's');
    Double lon = parseCoord(lonS, 'e', 'w');
    if (lat == null || lon == null) {
      usage("latitude like 47n20, longitude like 8e35");
    }
    boolean dflt = date.equals("1997-09-30") && time.equals("14:00") && latS.equals("47n20") && lonS.equals("8e35");
    String place;
    if (args.length > 4) {
      place = args[4];
    } else if (latS.equals("47n20") && lonS.equals("8e35")) {
      place = "Zollikon, Switzerland";
    } else {
      place = "";
    }
    if (dflt) {
      out.println("Swiss Ephemeris birth chart");
    }
    try (Context ctx = new Context()) {
      ctx.setEphePath(EPHE_PATH);
      double h = hour + minute / 60.0 + second / 3600.0;
      double jd = SwissEph3.julday(year, month, day, h, true);
      out.println(String.format(Locale.ROOT, "Birth: %04d-%02d-%02d %02d:%02d:%02d UTC  JD(UT) = %.6f",
        year, month, day, hour, minute, second, jd));
      String coord = fmtCoord(lat, 'n', 's') + " " + fmtCoord(lon, 'e', 'w');
      out.println(place.isEmpty() ? "Place: " + coord + "\n" : "Place: " + place + ", " + coord + "\n");
      List<Planet> pos = planetPositions(ctx, jd, out);
      out.println("Planets:");
      for (Planet p : pos) {
        out.println(String.format(Locale.ROOT, "  %-12s %s%s", p.name, fmtLon(p.lon), p.speed < 0.0 ? " R" : ""));
      }
      // SE3 has the planets of 1200-2400 compiled into the library. The file
      // name of the last calculation has no directory if the compiled-in data
      // were used, and the full path if a file was read.
      String eph;
      try {
        ctx.calcUt(jd, SE_SUN, SEFLG_SWIEPH);
        FileData f = ctx.getCurrentFileData(0);
        String path = f == null ? "" : f.path;
        eph = (path.contains("/") || path.contains("\\")) ? "file " + path : "compiled into the library (" + path + ")";
      } catch (SwissEphException e) {
        eph = "none (" + e.getMessage() + ")";
      }
      out.println("\n  ephemeris used: " + eph);
      Houses hs = ctx.houses(jd, lat, lon, 'P');
      out.println("\nHouses (Placidus):");
      out.println("  ASC  " + fmtLon(hs.ascmc[SE_ASC]));
      out.println("  MC   " + fmtLon(hs.ascmc[SE_MC]));
      // C numbering: cusps[1] is house 1 ... cusps[12] is house 12, cusps[0] is 0
      for (int i = 1; i < hs.cusps.length; i++) {
        out.println(String.format(Locale.ROOT, "  %2d   %s", i, fmtLon(hs.cusps[i])));
      }
      out.println("\nAspects:");
      printAspects(pos, out);
    }
    out.flush();
  }
  public static void main(String[] args) {
    PrintWriter out = new PrintWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8));
    run(args, out);
  }
}
