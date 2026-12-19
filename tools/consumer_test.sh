#!/bin/sh
# consumer_test.sh - use a release like a user: a separate Maven project with
# only the two dependencies of the README (main jar + native jar of this
# platform), compiled and run. Run it after "mvn -P release deploy" (which
# also installs the release into ~/.m2) and BEFORE publishing in the Central
# Portal, and again after publishing with -U against Maven Central.
# Release 3.2.0 was published without it: its Linux library needed glibc
# 2.38 and did not load on as80 (glibc 2.34).
#
# usage: tools/consumer_test.sh VERSION [CLASSIFIER] [MAVEN-OPTIONS]
#   e.g. tools/consumer_test.sh 3.2.1
#        tools/consumer_test.sh 3.2.1 linux-x86-64 -U
# Prints SE version, Sun, Moon, Chiron and ASC/MC of 30 Sep 1997 14:00 UT,
# Zollikon (expected: Sun 7 Lib 26'31", as in the README).
set -e
V="$1"
C="${2:-linux-x86-64}"
test -n "$V" || { echo "usage: $0 VERSION [CLASSIFIER] [MAVEN-OPTIONS]" >&2; exit 1; }
shift
if [ $# -gt 0 ]; then shift; fi
D=$(mktemp -d)
trap 'rm -rf "$D"' EXIT
mkdir -p "$D/src/main/java/demo"
cat > "$D/pom.xml" <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>demo</groupId>
  <artifactId>consumer</artifactId>
  <version>1</version>
  <properties>
    <maven.compiler.source>1.8</maven.compiler.source>
    <maven.compiler.target>1.8</maven.compiler.target>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
  </properties>
  <dependencies>
    <dependency>
      <groupId>ch.astro</groupId>
      <artifactId>swisseph3</artifactId>
      <version>$V</version>
    </dependency>
    <dependency>
      <groupId>ch.astro</groupId>
      <artifactId>swisseph3</artifactId>
      <version>$V</version>
      <classifier>$C</classifier>
    </dependency>
  </dependencies>
</project>
EOF
cat > "$D/src/main/java/demo/Main.java" <<'EOF'
package demo;
import ch.astro.swisseph3.*;
import static ch.astro.swisseph3.SweConst.*;
public class Main {
  public static void main(String[] args) {
    String[] signs = {"Ari", "Tau", "Gem", "Cnc", "Leo", "Vir", "Lib", "Sco", "Sgr", "Cap", "Aqr", "Psc"};
    double jdUt = SwissEph3.julday(1997, 9, 30, 14.0, true);
    try (Context ctx = new Context()) {
      System.out.println("SE " + SwissEph3.version());
      for (int body : new int[] {SE_SUN, SE_MOON, SE_CHIRON}) {
        Calc p = ctx.calcUt(jdUt, body, SEFLG_SPEED);
        SplitDeg d = ctx.splitDeg(p.longitude(), SE_SPLIT_DEG_ZODIACAL | SE_SPLIT_DEG_ROUND_SEC);
        System.out.printf("%-8s %2d %s %02d'%02d\"%n", ctx.getPlanetName(body), d.deg, signs[d.sign], d.min, d.sec);
      }
      Houses h = ctx.houses(jdUt, 47 + 20 / 60.0, 8 + 35 / 60.0, 'P');
      System.out.printf("ASC %.4f  MC %.4f%n", h.ascmc[SE_ASC], h.ascmc[SE_MC]);
    }
  }
}
EOF
cd "$D"
mvn -q -B "$@" package dependency:build-classpath -Dmdep.outputFile=cp.txt
echo "consumer_test.sh: ch.astro:swisseph3:$V + classifier $C"
tr ':' '\n' < cp.txt | sed 's/^/  /'; echo
java -cp "target/classes:$(cat cp.txt)" demo.Main
