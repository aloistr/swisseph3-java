#!/bin/sh
# build_native.sh - compile libswe of the submodule native/swisseph3 into the
# JNA resource folder of a platform, under target/native/<jna-prefix>/
#
# usage: tools/build_native.sh            this platform (Maven runs it in
#                                         phase generate-resources)
#        tools/build_native.sh win32-x86-64
#                                         cross build of the Windows x64 DLL
#                                         on Linux with clang-cl, lld-link and
#                                         xwin, as native/swisseph3/windows/build.sh
#                                         builds the official swedll64.dll
#                                         (XW = xwin directory, default $HOME/xwin)
#        tools/build_native.sh            on Windows (Git Bash, after
#                                         vcvars64.bat of Visual Studio): the
#                                         same clang-cl build with the CRT and
#                                         SDK of Visual Studio; used by the CI
#                                         (no xwin in CI, Alois 19-dec-2026)
#        tools/build_native.sh win32-x86-64-release
#                                         no compiling: copies the official
#                                         windows/swedll64.dll of the SE3 release
#                                         (built on as80 by windows/build.sh) as
#                                         swisseph3.dll
# Run from the top of the dev tree.
#
# The library is named swisseph3 (libswisseph3.so, libswisseph3.dylib,
# swisseph3.dll) so that no system libswe (e.g. SE2) is taken by mistake.
# Source list: SWEOBJ of native/swisseph3/makefile.
set -e
SRC=native/swisseph3
test -f $SRC/swephexp.h || { echo "$SRC missing: git submodule update --init" >&2; exit 1; }
# object list of the release makefile
objs=$(sed -n 's/^SWEOBJ *= *//p' $SRC/makefile)
test -n "$objs" || { echo "SWEOBJ not found in $SRC/makefile" >&2; exit 1; }
# up to date? $1 = library file
uptodate() {
  if [ -f "$1" ]; then
    newer=$(find $SRC -maxdepth 1 \( -name '*.c' -o -name '*.h' -o -name makefile \) -newer "$1" | head -1)
    if [ -z "$newer" ]; then echo "build_native.sh: $1 up to date"; return 0; fi
  fi
  return 1
}
# ---- Windows x64: the official DLL of the release ----
if [ "$1" = "win32-x86-64-release" ]; then
  OUT=target/native/win32-x86-64
  mkdir -p $OUT
  cp $SRC/windows/swedll64.dll $OUT/swisseph3.dll
  echo "build_native.sh: copied $SRC/windows/swedll64.dll to $OUT/swisseph3.dll, $(wc -c < $OUT/swisseph3.dll) bytes"
  exit 0
fi
# ---- Windows x64 DLL with clang-cl and lld-link, compiler settings of
# windows/build.sh; $1 = include flags, $2 = library path flags (both empty
# on Windows, where vcvars64.bat sets INCLUDE and LIB) ----
build_win() {
  OUT=target/native/win32-x86-64
  lib=$OUT/swisseph3.dll
  uptodate $lib && exit 0
  od=target/native-obj/win32-x86-64
  mkdir -p $OUT $od
  echo "build_native.sh: compiling $(echo $objs | wc -w) files into $lib ($(clang-cl --version | head -1), x64)"
  for o in $objs; do
    f=${o%.o}
    clang-cl --target=x86_64-pc-windows-msvc /nologo /O2 /MT /DWIN32 /DNDEBUG /D_WINDOWS /DMAKE_DLL \
      $1 /I$SRC /c $SRC/$f.c /Fo$od/$f.obj
  done
  lld-link /nologo /dll /machine:x64 /out:$lib $od/*.obj $2
  rm -f $OUT/swisseph3.lib $OUT/swisseph3.exp
  echo "build_native.sh: done, $(wc -c < $lib) bytes"
  exit 0
}
# cross build on Linux with the CRT and SDK of xwin
if [ "$1" = "win32-x86-64" ]; then
  XW=${XW:-$HOME/xwin}
  test -d $XW/crt || { echo "build_native.sh: xwin not found in $XW" >&2; exit 1; }
  build_win "/imsvc $XW/crt/include /imsvc $XW/sdk/include/ucrt /imsvc $XW/sdk/include/um /imsvc $XW/sdk/include/shared" \
    "/libpath:$XW/crt/lib/x86_64 /libpath:$XW/sdk/lib/um/x86_64 /libpath:$XW/sdk/lib/ucrt/x86_64"
fi
test -z "$1" || { echo "build_native.sh: unknown target $1" >&2; exit 1; }
# ---- this platform; JNA resource prefix (com.sun.jna.Platform.RESOURCE_PREFIX) ----
os=$(uname -s); cpu=$(uname -m)
# Windows (Git Bash) with Visual Studio: run after vcvars64.bat (INCLUDE, LIB set)
case "$os" in
  MINGW64*|MSYS*)
    test -n "$INCLUDE" || { echo "build_native.sh: INCLUDE not set; run vcvars64.bat of Visual Studio first" >&2; exit 1; }
    # Git Bash (MSYS) rewrites arguments that look like Unix paths, also the
    # options /nologo, /c ... (CI run 50511767600: "cannot open input file
    # 'C:\Program Files\Git\nologo.obj'"); switch that off
    export MSYS_NO_PATHCONV=1 MSYS2_ARG_CONV_EXCL='*'
    build_win "" "" ;;
esac
case "$os-$cpu" in
  Linux-x86_64)   prefix=linux-x86-64;   lib=libswisseph3.so;    shared="-shared" ;;
  Linux-aarch64)  prefix=linux-aarch64;  lib=libswisseph3.so;    shared="-shared" ;;
  Darwin-x86_64)  prefix=darwin-x86-64;  lib=libswisseph3.dylib; shared="-dynamiclib" ;;
  Darwin-arm64)   prefix=darwin-aarch64; lib=libswisseph3.dylib; shared="-dynamiclib" ;;
  *) echo "build_native.sh: platform $os-$cpu not supported (Windows: cross build win32-x86-64 on Linux)" >&2; exit 1 ;;
esac
OUT=target/native/$prefix
# macOS: lowest macOS that loads the library (default 11.0, as JNA's own
# darwin-aarch64 part); without it the build machine's version is taken
# (3.2.0 built on macos-15: minos 15.0). Linux: the glibc of the build
# machine counts, so the CI builds in the manylinux2014 container (glibc 2.17).
case "$os" in
  Darwin) export MACOSX_DEPLOYMENT_TARGET=${MACOSX_DEPLOYMENT_TARGET:-11.0} ;;
esac
uptodate $OUT/$lib && exit 0
srcs=""
for o in $objs; do srcs="$srcs $SRC/${o%.o}.c"; done
mkdir -p $OUT
echo "build_native.sh: compiling $(echo $objs | wc -w) files into $OUT/$lib"
${CC:-cc} -O2 -fPIC $shared -o $OUT/$lib $srcs -lm
echo "build_native.sh: done, $(wc -c < $OUT/$lib) bytes"
