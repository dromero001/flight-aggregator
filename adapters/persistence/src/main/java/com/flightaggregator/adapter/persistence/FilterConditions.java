package com.flightaggregator.adapter.persistence;

import com.flightaggregator.application.port.in.SearchFilters;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

final class FilterConditions {

  static final String LOCAL_DEPARTURE_DAY =
      "CAST(departure AT TIME ZONE 'UTC' + departure_offset * INTERVAL '1 second' AS date)";

  private FilterConditions() {}

  static Condition of(SearchFilters filters, Instant now) {
    return new Condition("departure > ?", ProviderTime.instantParameter(now))
        .and(filters.origin().map(origin -> new Condition("origin = ?", origin.code())))
        .and(
            filters
                .destination()
                .map(destination -> new Condition("destination = ?", destination.code())))
        .and(filters.maxPrice().map(maxPrice -> new Condition("price <= ?", maxPrice.amount())))
        .and(filters.carrier().map(carrier -> new Condition("single_carrier = ?", carrier.code())));
  }

  static Condition departingBetween(LocalDate first, LocalDate last) {
    return partitionsCovering(first, last).and(localDayBetween(first, last));
  }

  private static Condition partitionsCovering(LocalDate first, LocalDate last) {
    return new Condition(
        "departure >= ? AND departure < ?",
        ProviderTime.instantParameter(earliestStartAnywhere(first)),
        ProviderTime.instantParameter(latestEndAnywhere(last)));
  }

  private static Condition localDayBetween(LocalDate first, LocalDate last) {
    return new Condition(LOCAL_DEPARTURE_DAY + " BETWEEN ? AND ?", first, last);
  }

  private static Instant earliestStartAnywhere(LocalDate day) {
    return day.atStartOfDay().toInstant(ZoneOffset.MAX);
  }

  private static Instant latestEndAnywhere(LocalDate day) {
    return day.plusDays(1).atStartOfDay().toInstant(ZoneOffset.MIN);
  }
}
