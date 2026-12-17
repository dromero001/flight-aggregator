package com.flightaggregator.application.port.out;

import com.flightaggregator.application.port.in.InventoryUnavailableException;
import com.flightaggregator.application.port.in.SearchFilters;
import com.flightaggregator.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

@FunctionalInterface
public interface DailyLowestPrices {

  Map<LocalDate, Money> lowestPrices(
      SearchFilters filters, LocalDate first, LocalDate last, Instant now)
      throws InventoryUnavailableException;
}
