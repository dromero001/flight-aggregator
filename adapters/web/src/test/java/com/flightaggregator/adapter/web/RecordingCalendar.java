package com.flightaggregator.adapter.web;

import com.flightaggregator.application.port.in.CalendarQuery;
import com.flightaggregator.application.port.in.DayPrice;
import com.flightaggregator.application.port.in.PriceCalendar;
import com.flightaggregator.domain.Money;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Test double: seven days from the first, the second priced at 120.50 when the first is {@link
 * #FIRST}, recording every query it is asked, or throwing the failure the test sets.
 */
final class RecordingCalendar implements PriceCalendar {

  static final LocalDate FIRST = LocalDate.of(2027, 2, 11);

  final List<CalendarQuery> queries = new ArrayList<>();
  Optional<RuntimeException> failure = Optional.empty();

  @Override
  public List<DayPrice> week(CalendarQuery query) {
    queries.add(query);
    failure.ifPresent(
        e -> {
          throw e;
        });
    return query
        .firstDay()
        .datesUntil(query.firstDay().plusDays(7))
        .map(
            day ->
                new DayPrice(
                    day,
                    day.equals(FIRST.plusDays(1))
                        ? Optional.of(Money.euros("120.5"))
                        : Optional.empty()))
        .toList();
  }
}
