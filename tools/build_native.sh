#!/bin/sh
# build_native.sh - compile libswe of the submodule native/swisseph3 into the
# JNA resource folder of this platform, under target/native/<jna-prefix>/
#
# usage: tools/build_native.sh   (run from the top of the dev tree; Maven runs
#                                 it in phase generate-resources)
#
# The library is named swisseph3 (libswisseph3.so, libswisseph3.dylib,
# swisseph3.dll) so that no system libswe (e.g. SE2) is taken by mistake.
# Source list: SWEOBJ of native/swisseph3/makefile.
set -e
SRC=native/swisseph3
test -f $SRC/swephexp.h || { echo "$SRC missing: git submodule update --init" >&2; exit 1; }
# JNA resource prefix (com.sun.jna.Platform.RESOURCE_PREFIX)
os=$(uname -s); cpu=$(uname -m)
case "$os-$cpu" in
  Linux-x86_64)   prefix=linux-x86-64;   lib=libswisseph3.so;    shared="-shared" ;;
  Linux-aarch64)  prefix=linux-aarch64;  lib=libswisseph3.so;    shared="-shared" ;;
  Darwin-x86_64)  prefix=darwin-x86-64;  lib=libswisseph3.dylib; shared="-dynamiclib" ;;
  Darwin-arm64)   prefix=darwin-aarch64; lib=libswisseph3.dylib; shared="-dynamiclib" ;;
  *) echo "build_native.sh: platform $os-$cpu not supported yet" >&2; exit 1 ;;
esac
OUT=target/native/$prefix
# object list of the release makefile, .o -> .c
objs=$(sed -n 's/^SWEOBJ *= *//p' $SRC/makefile)
test -n "$objs" || { echo "SWEOBJ not found in $SRC/makefile" >&2; exit 1; }
srcs=""
for o in $objs; do srcs="$srcs $SRC/${o%.o}.c"; done
# up to date?
if [ -f $OUT/$lib ]; then
  newer=$(find $SRC -maxdepth 1 \( -name '*.c' -o -name '*.h' -o -name makefile \) -newer $OUT/$lib | head -1)
  if [ -z "$newer" ]; then echo "build_native.sh: $OUT/$lib up to date"; exit 0; fi
fi
mkdir -p $OUT
echo "build_native.sh: compiling $(echo $objs | wc -w) files into $OUT/$lib"
${CC:-cc} -O2 -fPIC $shared -o $OUT/$lib $srcs -lm
echo "build_native.sh: done, $(wc -c < $OUT/$lib) bytes"
