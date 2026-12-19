#!/bin/sh
# check_native.sh - fail if a native library needs a newer system than the
# minimum this binding supports (lesson of release 3.2.0, 19-dec-2026: the
# CI built on ubuntu-24.04 and macos-15, so the libraries needed glibc 2.38
# (fmod) and macOS 15.0 and did not load on RHEL 9 or older macOS)
#
# usage: tools/check_native.sh FILE...
#   Linux .so:      highest GLIBC_x.y symbol version <= GLIBC_MAX (default 2.17,
#                   the glibc of manylinux2014 and of JNA's linux-aarch64 part)
#   macOS .dylib:   minimum macOS (LC_BUILD_VERSION minos or
#                   LC_VERSION_MIN_MACOSX version) <= MACOS_MAX (default 11.0)
# Needs objdump (Linux) or otool (macOS), or llvm-objdump for both.
GLIBC_MAX=${GLIBC_MAX:-2.17}
MACOS_MAX=${MACOS_MAX:-11.0}
# version a <= version b (numeric, dot separated)
vle() {
  [ "$(printf '%s\n%s\n' "$1" "$2" | sort -t. -k1,1n -k2,2n -k3,3n | head -1)" = "$1" ]
}
st=0
for f in "$@"; do
  case "$f" in
    *.so)
      need=$(objdump -T "$f" | grep -o 'GLIBC_[0-9.]*' | sed 's/GLIBC_//' | sort -t. -k1,1n -k2,2n -k3,3n -u | tail -1)
      if vle "$need" "$GLIBC_MAX"; then
        echo "check_native.sh: $f needs glibc $need, ok (max $GLIBC_MAX)"
      else
        echo "check_native.sh: $f needs glibc $need, more than $GLIBC_MAX:" >&2
        objdump -T "$f" | grep -E "GLIBC_$need" >&2
        st=1
      fi ;;
    *.dylib)
      if command -v otool >/dev/null 2>&1; then hdr=$(otool -l "$f"); else hdr=$(llvm-objdump --macho --private-headers "$f"); fi
      need=$(echo "$hdr" | awk '/LC_BUILD_VERSION/{b=1} b&&$1=="minos"{print $2; exit} /LC_VERSION_MIN_MACOSX/{m=1} m&&$1=="version"{print $2; exit}')
      if [ -n "$need" ] && vle "$need" "$MACOS_MAX"; then
        echo "check_native.sh: $f needs macOS $need, ok (max $MACOS_MAX)"
      else
        echo "check_native.sh: $f needs macOS ${need:-unknown}, more than $MACOS_MAX" >&2
        st=1
      fi ;;
    *.dll)
      echo "check_native.sh: $f: Windows, not checked" ;;
    *)
      echo "check_native.sh: $f: unknown type" >&2; st=1 ;;
  esac
done
exit $st
