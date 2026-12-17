package com.flightaggregator.application.port.in;

import com.flightaggregator.domain.Airport;
import com.flightaggregator.domain.Carrier;
import com.flightaggregator.domain.Money;
import java.time.LocalDate;
import java.util.Optional;

/**
 * The filters of a search, each optional and combinable (§4): Max Price is inclusive; Carrier
 * matches a trip whose every leg that carrier operates; the departure date is the day the trip
 * leaves in its origin airport's local time (session 11, Q1). The search and the price calendar
 * read the same filters.
 */
public record SearchFilters(
    Optional<Airport> origin,
    Optional<Airport> destination,
    Optional<Money> maxPrice,
    Optional<Carrier> carrier,
    Optional<LocalDate> departureDate) {

  /** No filter at all: every itinerary. */
  public static final SearchFilters NONE =
      new SearchFilters(
          Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
}
