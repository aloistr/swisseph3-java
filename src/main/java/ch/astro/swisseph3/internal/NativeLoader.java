package ch.astro.swisseph3.internal;

import com.sun.jna.Native;
import java.io.File;
import java.io.IOException;

/**
 * Loads the native Swiss Ephemeris library once per class loader.
 *
 * <p>Order: the file named by the system property {@code swisseph3.library}
 * (absolute path), else the library of this platform from the classpath,
 * under the JNA resource folder (e.g. {@code linux-x86-64/libswisseph3.so});
 * it comes in the native jar of the platform (Maven classifier = that
 * folder name, e.g. ch.astro:swisseph3:3.2.0:linux-x86-64) and is extracted
 * to a temporary file. The library is named swisseph3, not swe,
 * so that a system libswe (e.g. of SE2) is never taken by mistake; its
 * swe_version() must equal {@link SweLib#SE_VERSION}.
 */
public final class NativeLoader {
  public static final String LIBRARY_NAME = "swisseph3";
  public static final String PROPERTY = "swisseph3.library";
  private static volatile SweLib lib;
  private NativeLoader() {}
  /** The loaded library; loads it on first use. */
  public static SweLib lib() {
    SweLib l = lib;
    if (l == null) {
      synchronized (NativeLoader.class) {
        l = lib;
        if (l == null) {
          l = load();
          lib = l;
        }
      }
    }
    return l;
  }
  private static SweLib load() {
    String path = System.getProperty(PROPERTY);
    if (path == null || path.isEmpty()) {
      try {
        File f = Native.extractFromResourcePath(LIBRARY_NAME, NativeLoader.class.getClassLoader());
        path = f.getAbsolutePath();
      } catch (IOException e) {
        String prefix = com.sun.jna.Platform.RESOURCE_PREFIX;
        throw new UnsatisfiedLinkError("swisseph3: native library for " + prefix + " not found; add the"
          + " dependency ch.astro:swisseph3 with classifier " + prefix + " (or set -D" + PROPERTY
          + "=path): " + e.getMessage());
      }
    }
    SweLib l = Native.load(path, SweLib.class);
    byte[] buf = new byte[256];
    l.swe_version(buf);
    String v = Native.toString(buf, "US-ASCII");
    if (!SweLib.SE_VERSION.equals(v)) {
      throw new UnsatisfiedLinkError("swisseph3: " + path + " is Swiss Ephemeris " + v
        + ", expected " + SweLib.SE_VERSION);
    }
    return l;
  }
}
