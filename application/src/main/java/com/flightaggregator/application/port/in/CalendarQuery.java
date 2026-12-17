package com.flightaggregator.application.port.in;

import java.time.LocalDate;
import java.util.Objects;

public record CalendarQuery(SearchFilters filters, LocalDate firstDay) {

  public CalendarQuery {
    Objects.requireNonNull(firstDay);
    if (filters.departureDate().isPresent()) {
      throw new IllegalArgumentException("A calendar's filters choose no departure date");
    }
  }
}
