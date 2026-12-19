package ch.astro.swisseph3;

/**
 * Error reported by the Swiss Ephemeris: a negative return code (ERR = -1
 * in most functions) and the text of the C error buffer serr.
 */
public class SwissEphException extends RuntimeException {
  private static final long serialVersionUID = 1L;
  private final int code;
  public SwissEphException(int code, String message) {
    super(message);
    this.code = code;
  }
  /** Return code of the C function (negative). */
  public int getCode() {
    return code;
  }
}
