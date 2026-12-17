package com.flightaggregator.application.service;

import com.flightaggregator.application.port.in.CalendarQuery;
import com.flightaggregator.application.port.in.DayPrice;
import com.flightaggregator.application.port.in.PriceCalendar;
import com.flightaggregator.application.port.out.Clock;
import com.flightaggregator.application.port.out.DailyLowestPrices;
import com.flightaggregator.domain.Money;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The price calendar: seven days read in one query (session 11, Q6). */
public final class PriceCalendarService implements PriceCalendar {

  private static final int DAYS = 7;

  private final DailyLowestPrices prices;
  private final Clock clock;

  public PriceCalendarService(DailyLowestPrices prices, Clock clock) {
    this.prices = prices;
    this.clock = clock;
  }

  @Override
  public List<DayPrice> week(CalendarQuery query) {
    LocalDate first = query.firstDay();
    LocalDate last = first.plusDays(DAYS - 1);
    Map<LocalDate, Money> lowest = prices.lowestPrices(query.filters(), first, last, clock.now());
    return first
        .datesUntil(last.plusDays(1))
        .map(day -> new DayPrice(day, Optional.ofNullable(lowest.get(day))))
        .toList();
  }
}
