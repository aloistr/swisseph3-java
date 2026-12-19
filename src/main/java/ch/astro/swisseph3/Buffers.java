package ch.astro.swisseph3;

import com.sun.jna.Native;

/** Helpers for C buffers (package private). */
final class Buffers {
  /** AS_MAXCH of sweodef.h: size of serr and of name buffers */
  static final int AS_MAXCH = 256;
  private Buffers() {}
  static byte[] serr() {
    return new byte[AS_MAXCH];
  }
  /** C string in a buffer, or null when empty. SE texts are ASCII or Latin-1. */
  static String text(byte[] buf) {
    String s = Native.toString(buf, "ISO-8859-1");
    return s.isEmpty() ? null : s;
  }
  /** Throws SwissEphException when ret is negative; else returns the warning in serr or null. */
  static String check(int ret, byte[] serr) {
    String msg = text(serr);
    if (ret < 0) {
      throw new SwissEphException(ret, msg == null ? "error " + ret : msg);
    }
    return msg;
  }
}
