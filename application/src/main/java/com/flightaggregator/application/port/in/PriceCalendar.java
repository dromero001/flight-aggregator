package com.flightaggregator.application.port.in;

import java.util.List;

/**
 * The lowest price of each day around a search's date, for the dashboard's strip (session 11, Q6).
 */
public interface PriceCalendar {

  /**
   * The seven days from the query's first day, in order, each with the lowest price of the
   * itineraries that match the filters and leave that day in their origin's local time.
   *
   * @throws InventoryUnavailableException when the inventory cannot be read in time
   */
  List<DayPrice> week(CalendarQuery query);
}
