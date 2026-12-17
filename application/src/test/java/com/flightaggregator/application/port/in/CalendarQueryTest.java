package com.flightaggregator.application.port.in;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CalendarQueryTest {

  /** The calendar spans several days, so filters that already choose one are a caller's error. */
  @Test
  void refusesFiltersThatChooseADay() {
    SearchFilters onADay =
        new SearchFilters(
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.of(LocalDate.of(2027, 2, 14)));

    assertThatThrownBy(() -> new CalendarQuery(onADay, LocalDate.of(2027, 2, 11)))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
