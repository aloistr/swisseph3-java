package ch.astro.swisseph3;

/** Calendar date and time (UTC or local), as used by swe_utc_to_jd and related functions. */
public final class DateTime {
  /** Year, astronomical numbering: 0 = 1 BCE, -1 = 2 BCE. */
  public final int year;
  /** Month 1 .. 12. */
  public final int month;
  /** Day of the month. */
  public final int day;
  /** Hour 0 .. 23. */
  public final int hour;
  /** Minute 0 .. 59. */
  public final int minute;
  /** Seconds with decimals. */
  public final double second;
  public DateTime(int year, int month, int day, int hour, int minute, double second) {
    this.year = year;
    this.month = month;
    this.day = day;
    this.hour = hour;
    this.minute = minute;
    this.second = second;
  }
  @Override
  public String toString() {
    return String.format("%d-%02d-%02d %02d:%02d:%07.4f", year, month, day, hour, minute, second);
  }
}
