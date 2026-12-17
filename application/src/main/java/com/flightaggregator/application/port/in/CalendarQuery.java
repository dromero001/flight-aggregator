package com.flightaggregator.application.port.in;

import java.time.LocalDate;
import java.util.Objects;

/**
 * What a price calendar asks for: the search's filters, which choose no day since the calendar
 * spans several, and its first day (session 11, Q6).
 */
public record CalendarQuery(SearchFilters filters, LocalDate firstDay) {

  public CalendarQuery {
    Objects.requireNonNull(firstDay);
    if (filters.departureDate().isPresent()) {
      throw new IllegalArgumentException("A calendar's filters choose no departure date");
    }
  }
}
