# swisseph3-java - Java binding for Swiss Ephemeris 3

Java library for the Swiss Ephemeris 3 of Astrodienst: compute
astrological charts with planets, houses and asteroids.

- Swiss Ephemeris version: **3.02.00** (the C library is compiled from the
  sources of the release and loaded with JNA)
- Thread safe by design: built on the state contexts of Swiss Ephemeris 3
- Java 8 or newer; JNA 5.19.1
- Built and tested by GitHub Actions on Linux x86-64 and aarch64, macOS
  Intel and arm64, Windows x64; Java 8 and 17

> Version 3.2.1, contains Swiss Ephemeris 3.02.00. On Maven Central:
> `ch.astro:swisseph3:3.2.1`.
>
> Do not use 3.2.0: its native libraries for Linux need glibc 2.38 (they do
> not load on RHEL 9, Ubuntu 22.04 and other older systems) and those for
> macOS need macOS 15. 3.2.1 fixes this (Linux: glibc 2.17 or newer, macOS
> 11 or newer); the Java code is the same.

API documentation: <https://www.astro.com/swisseph/bindings/java/>
(from the first release on). All Swiss Ephemeris bindings:
<https://www.astro.com/swisseph/bindings/>.

## Installation

Maven: the main jar plus the native jar of your platform. The classifier
of the native jar is the platform name used by JNA:
`linux-x86-64`, `linux-aarch64`, `darwin-x86-64`, `darwin-aarch64`,
`win32-x86-64`.

```xml
<dependency>
  <groupId>ch.astro</groupId>
  <artifactId>swisseph3</artifactId>
  <version>3.2.1</version>
</dependency>
<dependency>
  <groupId>ch.astro</groupId>
  <artifactId>swisseph3</artifactId>
  <version>3.2.1</version>
  <classifier>linux-x86-64</classifier>
</dependency>
```

The version follows the Swiss Ephemeris version: 3.2.x contains Swiss
Ephemeris 3.02.00; the last number counts fixes of the binding itself. The library checks at load time that the native library
has exactly this version. Without the native jar, the first call throws an
`UnsatisfiedLinkError` that names the classifier to add. A library built
elsewhere can be given with `-Dswisseph3.library=/path/to/libswisseph3.so`.

## Calculating a chart

The usual planets, geocentric and tropical (the defaults), and the houses:

```java
import ch.astro.swisseph3.*;
import static ch.astro.swisseph3.SweConst.*;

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
  }
  // houses: Placidus; cusps[1] = house 1 .. cusps[12] = house 12
  Houses h = ctx.houses(jdUt, 47 + 20 / 60.0, 8 + 35 / 60.0, 'P');
  System.out.printf("ASC %.4f  MC %.4f%n", h.ascmc[SE_ASC], h.ascmc[SE_MC]);
  for (int i = 1; i <= 12; i++) {
    System.out.printf("house %2d  %.4f%n", i, h.cusps[i]);
  }
}
```

- A `Context` holds native memory: use it with try-with-resources (or call
  `close()`).
- `longitude()` is the ecliptic longitude in degrees (0 = 0 Aries); a
  negative `longitudeSpeed()` means retrograde. `xx` holds all 6 values of
  the C array.
- House cusps are numbered as in the C library: `cusps[1]` is house 1 ..
  `cusps[12]` house 12, `cusps[0]` is 0 (37 elements for the Gauquelin
  sectors, `'G'`). If a house system cannot be computed (Placidus or Koch
  beyond the polar circle), the library returns Porphyry cusps and
  `porphyryFallback` is true.
- Julian days are in UT for the methods ending in `Ut` and for houses, else
  in TT.
- Errors throw `SwissEphException` (unchecked) with the return code and the
  error text of the C library; warnings are in the `warning` field of the
  result.
- The constants have the names of the C library (`SE_SUN`, `SEFLG_SPEED`,
  ...), in the class `SweConst`.

## Asteroids

Chiron, Pholus, Ceres, Pallas, Juno and Vesta are built in and computed
like the planets:

```java
int[] asteroids = {SE_CHIRON, SE_PHOLUS, SE_CERES, SE_PALLAS, SE_JUNO, SE_VESTA};
for (int body : asteroids) {
  System.out.println(ctx.getPlanetName(body) + " " + ctx.calcUt(jdUt, body, 0).longitude());
}
```

Numbered asteroids (`SE_AST_OFFSET + number`) need their ephemeris file.

## Example program

`src/test/java/ch/astro/swisseph3/examples/ChartExample.java` prints a
complete natal chart (planets, Placidus houses, aspects); without
arguments the Swiss Ephemeris birth chart, 30 Sep 1997, 14:00 UTC,
Zollikon. Its output is the same as that of `chart_example` of the other
Swiss Ephemeris 3 bindings (Python, Node.js, Rust, Dart, Swift); a test
compares it with `src/test/resources/chart_example.txt`.

```
mvn -q exec:java -Dexec.classpathScope=test \
  -Dexec.mainClass=ch.astro.swisseph3.examples.ChartExample \
  -Dexec.args="2000-01-01 12:00 51n30 0w07 London"
```

## Dates and times

For a UTC date and time, `utcToJd` gives the Julian days in TT and UT1
(leap seconds and Delta T, `swe_utc_to_jd`); with `java.time`:

```java
java.time.ZonedDateTime t = java.time.ZonedDateTime.of(1997, 9, 30, 16, 0, 0, 0,
    java.time.ZoneId.of("Europe/Zurich")).withZoneSameInstant(java.time.ZoneOffset.UTC);
UtcJd jd = ctx.utcToJd(t.getYear(), t.getMonthValue(), t.getDayOfMonth(),
                       t.getHour(), t.getMinute(), t.getSecond(), true);
Calc moon = ctx.calcUt(jd.jdUt1, SE_MOON, 0);
DateTime back = ctx.jdut1ToUtc(jd.jdUt1, true);
```

`SwissEph3.julday` and `SwissEph3.revjul` convert between a calendar date
with decimal hour and a Julian day without time scales.

## Thread safety

Swiss Ephemeris 3 keeps all its state (ephemeris path, sidereal mode,
observer, open files, cached positions) in a *context*. A `Context` owns
one context; contexts are independent of each other.

- Create one `Context` per thread or task; there is no global lock.
- A context must not be used by two threads at the same time. It may be
  created in one thread and used in another.
- The classic C functions without context, which keep their state per
  thread, are not part of the Java API. The stateless functions (Julian
  day, angle normalization, house names, ...) are static methods of
  `SwissEph3` and may be called from any thread.

```java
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
```

## Ephemeris files

The planets of 1200 - 2400 CE, the built-in asteroids, the fixed stars and
the fictitious bodies need no files. Other years and numbered asteroids
need the data files of the Swiss Ephemeris 3 repository (`ephe/`); the
built-in data is used when the ephemeris path has no such file:

```java
ctx.setEphePath("/path/to/ephe");
```

`ctx.getCurrentFileData(0)` tells which planetary data the last
calculation used.

## Other functions

The library wraps all functions of the C library except the four marked
"secret" in `swephexp.h` (`swe_heliacal_angle`, `swe_topo_arcus_visionis`,
`swe_set/get_astro_models`): sidereal zodiac, fixed stars, numbered
asteroids, topocentric and heliocentric positions, eclipses and
occultations, risings and settings, heliacal events, crossings, orbital
elements, Delta T and more. The methods of `Context` and `SwissEph3` have
the names of the C functions in camel case (`swe_sol_eclipse_when_glob` ->
`solEclipseWhenGlob`), and each names the C function it calls. The
manuals describe them: <https://www.astro.com/swisseph/swephprg3.htm>
(programmer's manual), <https://www.astro.com/swisseph/swisseph3.htm>
(general documentation).

The raw JNA interface `ch.astro.swisseph3.internal.SweLib` (generated from
`swephexp.h`) and `Context.rawPointer()` give access to the C functions
directly.

## Building and testing

```
git clone --recurse-submodules <repository>
mvn test
mvn package
```

`mvn package` builds the main jar and the native jar of the build machine
(`target/swisseph3-3.2.1.jar`, `target/swisseph3-3.2.1-<platform>.jar`).
The C library is compiled from the Swiss Ephemeris 3 release in the git
submodule `native/swisseph3` (tag v3.02.00) by `tools/build_native.sh`,
which Maven runs before compiling (Linux and macOS; a C compiler is
needed). On Windows, `tools/build_native.sh` runs in Git Bash after
`vcvars64.bat` of Visual Studio and builds `swisseph3.dll` with clang-cl
and lld-link, with the compiler settings of the official Swiss Ephemeris
DLLs (`native/swisseph3/windows/build.sh`); then:

```
mvn package -Dnative.skip=true -Dnative.prefix=win32-x86-64
```

`tools/build_native.sh win32-x86-64` cross builds the DLL on Linux, with
the same settings and the Windows CRT and SDK of xwin; `tools/build_native.sh
win32-x86-64-release` takes the official `windows/swedll64.dll` of the
Swiss Ephemeris 3 release instead.

`tools/gen_jna.pl` generates the constants `SweConst` and the raw
interface `SweLib` from `swephexp.h`. `.github/workflows/build.yml` builds
and tests the native jars of all platforms. `tools/build-docs.sh OUTDIR` builds
the API documentation with javadoc (start page
`src/main/javadoc/overview.html`).

## License

As the Swiss Ephemeris itself: dual license, either the GNU Affero
General Public License (AGPL) or the Swiss Ephemeris Professional License;
see the file `LICENSE`.
