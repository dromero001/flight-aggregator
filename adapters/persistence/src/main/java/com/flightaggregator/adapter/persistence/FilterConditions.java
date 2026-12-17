package com.flightaggregator.adapter.persistence;

import com.flightaggregator.application.port.in.SearchFilters;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The conditions that select a slot's itineraries for a search's filters: the departures after now
 * (§4.1) and each filter present (§4: Max Price inclusive, Carrier on {@code single_carrier}, the
 * departure date in the origin's local time). The search's keyset page and the price calendar read
 * the same rows.
 */
final class FilterConditions {

  private FilterConditions() {}

  static List<Condition> of(SearchFilters filters, Instant now) {
    return Stream.of(
            Optional.of(new Condition("departure > ?", ProviderTime.instantParameter(now))),
            filters.origin().map(origin -> new Condition("origin = ?", origin.code())),
            filters
                .destination()
                .map(destination -> new Condition("destination = ?", destination.code())),
            filters.maxPrice().map(maxPrice -> new Condition("price <= ?", maxPrice.amount())),
            filters.carrier().map(carrier -> new Condition("single_carrier = ?", carrier.code())),
            filters.departureDate().map(FilterConditions::departingOn))
        .flatMap(Optional::stream)
        .toList();
  }

  /**
   * The trips leaving on a day in their origin's local time: the departure's instant plus its
   * stored offset falls on that day (session 11, Q1). The instant is first bounded to the day at
   * the widest offsets there are, so PostgreSQL reads only the three day partitions around it
   * (§4.3), not the whole horizon.
   */
  private static Condition departingOn(LocalDate day) {
    return new Condition(
        "departure >= ? AND departure < ?"
            + " AND CAST(departure AT TIME ZONE 'UTC' + departure_offset * INTERVAL '1 second'"
            + " AS date) = ?",
        ProviderTime.instantParameter(day.atStartOfDay().toInstant(ZoneOffset.MAX)),
        ProviderTime.instantParameter(day.plusDays(1).atStartOfDay().toInstant(ZoneOffset.MIN)),
        day);
  }
}
