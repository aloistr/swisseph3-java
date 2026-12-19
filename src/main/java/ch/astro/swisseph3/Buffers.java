package ch.astro.swisseph3;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import java.nio.charset.Charset;

/** Helpers for C buffers (package private); same sizes as serust (util.rs). */
final class Buffers {
  /** AS_MAXCH of sweodef.h: size of serr and of name buffers */
  static final int AS_MAXCH = 256;
  /** star name buffer: twice SE_MAX_STNAME (256, swephexp.h) + 1; the library writes the full name back */
  static final int STAR_LEN = 2 * 256 + 1;
  /** every output array handed to C has this many doubles, more than the largest size of the manual (50) */
  static final int PAD = 100;
  /** SE texts are ASCII or Latin-1 */
  static final Charset LATIN1 = Charset.forName("ISO-8859-1");
  private Buffers() {}
  static byte[] serr() {
    return new byte[AS_MAXCH];
  }
  static double[] buf() {
    return new double[PAD];
  }
  /** input array copied into a padded buffer; at least n values required */
  static double[] pad(double[] a, int n, String what) {
    if (a == null || a.length < n) {
      throw new IllegalArgumentException(what + " needs " + n + " values");
    }
    double[] b = new double[PAD];
    System.arraycopy(a, 0, b, 0, n);
    return b;
  }
  /** first n values of a buffer */
  static double[] head(double[] b, int n) {
    double[] a = new double[n];
    System.arraycopy(b, 0, a, 0, n);
    return a;
  }
  /** C string in a buffer, or null when empty. */
  static String text(byte[] buf) {
    String s = Native.toString(buf, LATIN1);
    return s.isEmpty() ? null : s;
  }
  /** C string at a pointer, or null when NULL or empty. */
  static String text(Pointer p) {
    if (p == null) {
      return null;
    }
    String s = p.getString(0, LATIN1.name());
    return s.isEmpty() ? null : s;
  }
  /** writable star/object name buffer; null name gives null (the C function then uses the body number) */
  static byte[] star(String name) {
    if (name == null) {
      return null;
    }
    byte[] s = name.getBytes(LATIN1);
    if (s.length >= STAR_LEN / 2) {
      throw new IllegalArgumentException("star or object name too long");
    }
    for (byte c : s) {
      if (c == 0) {
        throw new IllegalArgumentException("star or object name contains a NUL byte");
      }
    }
    byte[] b = new byte[STAR_LEN];
    System.arraycopy(s, 0, b, 0, s.length);
    return b;
  }
  static int cal(boolean gregorian) {
    return gregorian ? SweConst.SE_GREG_CAL : SweConst.SE_JUL_CAL;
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
