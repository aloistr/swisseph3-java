package ch.astro.swisseph3;

/** Result of {@link SwissEph3#revjul}: calendar date and decimal hour. */
public final class CalendarDate {
  public final int year;
  public final int month;
  public final int day;
  public final double hour;
  CalendarDate(int year, int month, int day, double hour) {
    this.year = year;
    this.month = month;
    this.day = day;
    this.hour = hour;
  }
}
