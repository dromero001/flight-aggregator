package com.flightaggregator.application.port.in;

import java.time.LocalDate;
import java.util.Optional;

/**
 * What a search asks for: its filters, each optional and combinable (§4), the day it departs, and
 * its sort order. Max Price is inclusive; Carrier matches a trip whose every leg that carrier
 * operates.
 */
public record SearchCriteria(
    SearchFilters filters, Optional<LocalDate> departureDate, SortOrder sort) {

  public SearchCriteria(SearchFilters filters, SortOrder sort) {
    this(filters, Optional.empty(), sort);
  }
}
