package ch.astro.swisseph3;

/** Data of an ephemeris file used in the last calculation (swe_get_current_file_data). */
public final class FileData {
  /** Path of the file, or the name of the built-in ephemeris. */
  public final String path;
  /** Start date of the file (Julian day). */
  public final double tfstart;
  /** End date of the file (Julian day). */
  public final double tfend;
  /** JPL ephemeris number the file was derived from. */
  public final int denum;
  FileData(String path, double tfstart, double tfend, int denum) {
    this.path = path;
    this.tfstart = tfstart;
    this.tfend = tfend;
    this.denum = denum;
  }
}
