package com.flightaggregator.application.port.out;

import com.flightaggregator.application.port.in.SearchFilters;
import com.flightaggregator.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

/** Reads the lowest price of each day in the active generation (session 11, Q6). */
@FunctionalInterface
public interface DailyLowestPrices {

  /**
   * The lowest price of the itineraries departing after {@code now} that match the filters, for
   * each local departure day from {@code first} to {@code last}, both included, that has any. The
   * filters choose no day of their own.
   *
   * @throws com.flightaggregator.application.port.in.InventoryUnavailableException when the
   *     inventory cannot be read in time
   */
  Map<LocalDate, Money> lowestPrices(
      SearchFilters filters, LocalDate first, LocalDate last, Instant now);
}
