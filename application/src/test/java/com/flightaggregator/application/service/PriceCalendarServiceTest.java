package com.flightaggregator.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.flightaggregator.application.port.in.CalendarQuery;
import com.flightaggregator.application.port.in.DayPrice;
import com.flightaggregator.application.port.in.SearchFilters;
import com.flightaggregator.domain.Airport;
import com.flightaggregator.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PriceCalendarServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
  private static final LocalDate FIRST = LocalDate.of(2027, 2, 11);
  private static final SearchFilters FROM_MADRID =
      new SearchFilters(
          Optional.of(new Airport("MAD")),
          Optional.empty(),
          Optional.empty(),
          Optional.empty(),
          Optional.empty());

  /** Session 11, Q6: seven days from the first, each with its lowest price or none. */
  @Test
  void listsTheSevenDaysFromTheFirstWithTheirLowestPrice() {
    List<String> asked = new ArrayList<>();
    var service =
        new PriceCalendarService(
            (filters, first, last, now) -> {
              asked.add(filters + " " + first + ".." + last + " at " + now);
              return Map.of(
                  FIRST.plusDays(1), Money.euros("120.00"), FIRST.plusDays(6), Money.euros("80"));
            },
            () -> NOW);

    List<DayPrice> week = service.week(new CalendarQuery(FROM_MADRID, FIRST));

    assertThat(week)
        .containsExactly(
            new DayPrice(FIRST, Optional.empty()),
            new DayPrice(FIRST.plusDays(1), Optional.of(Money.euros("120.00"))),
            new DayPrice(FIRST.plusDays(2), Optional.empty()),
            new DayPrice(FIRST.plusDays(3), Optional.empty()),
            new DayPrice(FIRST.plusDays(4), Optional.empty()),
            new DayPrice(FIRST.plusDays(5), Optional.empty()),
            new DayPrice(FIRST.plusDays(6), Optional.of(Money.euros("80.00"))));
    assertThat(asked).containsExactly(FROM_MADRID + " 2027-02-11..2027-02-17 at " + NOW);
  }
}
