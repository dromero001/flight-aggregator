package com.flightaggregator.application.port.in;

import com.flightaggregator.domain.Airport;
import com.flightaggregator.domain.Carrier;
import com.flightaggregator.domain.Money;
import java.time.LocalDate;
import java.util.Optional;

public record SearchFilters(
    Optional<Airport> origin,
    Optional<Airport> destination,
    Optional<Money> maxPrice,
    Optional<Carrier> carrier,
    Optional<LocalDate> departureDate) {

  public static final SearchFilters NONE =
      new SearchFilters(
          Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
}
