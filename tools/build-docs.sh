#!/bin/bash
# Build the API documentation of swisseph3-java with javadoc for
# www.astro.com/swisseph/bindings/java/ (brief of se3work,
# /home/se3work/doc/binding_docs_brief.md, decisions of Alois 18-dec-2026;
# model: serust tools/build-docs.sh).
#
# Usage: tools/build-docs.sh OUTDIR [SRCDIR]
#   OUTDIR  e.g. /wwd/swisseph/bindings/java (its content is replaced)
#   SRCDIR  source tree to document, default: the tree of this script;
#           at a release the release clone at the release tag, e.g.
#           tools/build-docs.sh /wwd/swisseph/bindings/java /home/projects/jna
#
# - Refuses if SRCDIR is not exactly at a tag or has local changes
#   (no documentation of unreleased states); FORCE=1 overrides this for tests.
# - Every page starts with the standard bar "Java binding for Swiss
#   Ephemeris 3" with the link to the overview of all bindings,
#   /swisseph/bindings/ (javadoc -top); page titles contain "Java Swisseph3".
# - Start page: src/main/javadoc/overview.html (chart, asteroids, more,
#   other functions). The package ch.astro.swisseph3.internal (raw JNA) is
#   left out, as in the javadoc jar of Maven.
# - OUTDIR/index.htm leads to overview-summary.html (the page without
#   frames). All links are relative, so the output works under any base
#   path (wwi.astro.ch and www.astro.com).
# - OUTDIR must be empty, new, or an earlier output of this script
#   (marker file .build-docs-swisseph3); then its content is replaced.
# - Needs javadoc (JDK 8 or newer) and the JNA jar in ~/.m2 (any earlier
#   mvn build of the tree has put it there).
set -e
OUT="$1"
SRC="${2:-$(cd "$(dirname "$0")/.." && pwd)}"
if [ -z "$OUT" ]; then
  echo "usage: $0 OUTDIR [SRCDIR]" >&2
  exit 1
fi
SRC=$(cd "$SRC" && pwd)
if [ ! -f "$SRC/pom.xml" ] || [ ! -f "$SRC/src/main/java/ch/astro/swisseph3/Context.java" ]; then
  echo "$SRC is not a swisseph3-java tree" >&2
  exit 1
fi
TAG=$(git -C "$SRC" describe --tags --exact-match 2>/dev/null || true)
DIRTY=$(git -C "$SRC" status --porcelain --untracked-files=no)
if [ "$FORCE" != 1 ]; then
  if [ -z "$TAG" ]; then
    echo "$SRC is not at a release tag ($(git -C "$SRC" log --oneline -1)); aborting" >&2
    exit 1
  fi
  if [ -n "$DIRTY" ]; then
    echo "$SRC has local changes; aborting" >&2
    exit 1
  fi
fi
if [ -e "$OUT" ] && [ -n "$(ls -A "$OUT")" ] && [ ! -f "$OUT/.build-docs-swisseph3" ]; then
  echo "$OUT is not empty and not an earlier output of this script; aborting" >&2
  exit 1
fi
# versions from the pom: the project version is the first <version> after
# <artifactId>swisseph3</artifactId>
VERSION=$(sed -n '/<artifactId>swisseph3<\/artifactId>/,/<version>/s/.*<version>\(.*\)<\/version>.*/\1/p' "$SRC/pom.xml" | head -1)
JNAV=$(sed -n 's/.*<jna.version>\(.*\)<\/jna.version>.*/\1/p' "$SRC/pom.xml")
JNAJAR="${M2_REPO:-$HOME/.m2/repository}/net/java/dev/jna/jna/$JNAV/jna-$JNAV.jar"
if [ -z "$VERSION" ] || [ ! -f "$JNAJAR" ]; then
  echo "version ($VERSION) or JNA jar ($JNAJAR) not found; run mvn compile once" >&2
  exit 1
fi
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
# Standard bar (brief rule 10, model serust): the first element of every
# page, with the CSS of the brief; javadoc -top puts it before the
# navigation bar.
BAR="<style>.se3-bar{box-sizing:border-box;display:flex;flex-wrap:wrap;justify-content:space-between;gap:4px 16px;padding:6px 14px;background:#2b4a6f;color:#fff;font:600 15px sans-serif;}.se3-bar a{color:#fff;text-decoration:underline;font-weight:400;}</style><div class=\"se3-bar\"><span>Java binding for Swiss Ephemeris 3 &nbsp;-&nbsp; swisseph3 $VERSION${TAG:+ ($TAG)}</span><a href=\"/swisseph/bindings/\">All Swiss Ephemeris bindings</a></div>"
DOC="$WORK/doc"
javadoc -quiet -d "$DOC" -encoding UTF-8 -charset UTF-8 -docencoding UTF-8 \
  -sourcepath "$SRC/src/main/java" -classpath "$JNAJAR" \
  -subpackages ch.astro.swisseph3 -exclude ch.astro.swisseph3.internal \
  -overview "$SRC/src/main/javadoc/overview.html" \
  -Xdoclint:all,-missing \
  -windowtitle "Java Swisseph3 $VERSION" \
  -doctitle "Java Swisseph3 $VERSION - Java binding for Swiss Ephemeris 3.02.00" \
  -top "$BAR" 2>&1 | grep -v '^Loading\|^Constructing\|^Generating\|^Building\|^Standard Doclet' || true
test -f "$DOC/overview-summary.html" || { echo "javadoc failed" >&2; exit 1; }
# javadoc 8 frames: index.html is a frameset of the fragments
# allclasses-frame.html and package-frame.html, which have no -top bar.
# Without frames: index.html leads to overview-summary.html (also the
# target of the "Frames" link), the fragments are removed;
# allclasses-noframe.html (link "All Classes") gets the bar, which -top
# leaves out there.
rm -f "$DOC/allclasses-frame.html" "$DOC"/ch/astro/swisseph3/package-frame.html
BAR="$BAR" perl -0pi -e 's/(<body[^>]*>)/$1\n$ENV{BAR}/' "$DOC/allclasses-noframe.html"
cat > "$DOC/index.htm" <<'EOF'
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta http-equiv="refresh" content="0; url=overview-summary.html">
<title>Java Swisseph3 - Java binding for Swiss Ephemeris 3</title>
</head>
<body>
<p>Java binding for Swiss Ephemeris 3: <a href="overview-summary.html">API documentation of swisseph3-java</a>.</p>
</body>
</html>
EOF
cp "$DOC/index.htm" "$DOC/index.html"
# the top address shows index.htm
printf 'DirectoryIndex index.htm index.html\n' > "$DOC/.htaccess"
touch "$DOC/.build-docs-swisseph3"
mkdir -p "$OUT"
rsync -a --delete "$DOC/" "$OUT/"
echo "built swisseph3-java $VERSION ${TAG:-(no tag)} from $SRC into $OUT"
echo "size: $(du -sh --apparent-size "$OUT" | cut -f1), files: $(find "$OUT" -type f | wc -l)"
