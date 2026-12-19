package ch.astro.swisseph3;

/** Limiting magnitude for visibility (swe_vis_limit_mag, manual 8.18). */
public final class VisLimit {
  /** C return code: -2 object below horizon, 0 photopic vision, bit 1 scotopic, bit 2 near the limit photopic/scotopic. */
  public final int code;
  /** dret[0] limiting magnitude, [1] altitude and [2] azimuth of the object, [3] [4] of the Sun, [5] [6] of the Moon, [7] magnitude of the object. */
  public final double[] dret;
  VisLimit(int code, double[] dret) {
    this.code = code;
    this.dret = dret;
  }
}
