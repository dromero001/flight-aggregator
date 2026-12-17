package com.flightaggregator.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.flightaggregator.application.port.in.CalendarQuery;
import com.flightaggregator.application.port.in.DayPrice;
import com.flightaggregator.application.port.in.InventoryUnavailableException;
import com.flightaggregator.application.port.in.PriceCalendar;
import com.flightaggregator.application.port.in.SearchFilters;
import com.flightaggregator.domain.Airport;
import com.flightaggregator.domain.Money;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PriceCalendarController.class)
@Import(PriceCalendarControllerTest.Calendar.class)
class PriceCalendarControllerTest {

  private static final LocalDate FIRST = LocalDate.of(2027, 2, 11);

  /** Test double: two priced days of seven, recording every query it is asked. */
  static final class RecordingCalendar implements PriceCalendar {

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

  @TestConfiguration(proxyBeanMethods = false)
  static class Calendar {

    @Bean
    RecordingCalendar calendar() {
      return new RecordingCalendar();
    }
  }

  @Autowired private MockMvc mvc;
  @Autowired private RecordingCalendar calendar;

  @BeforeEach
  void startAfresh() {
    calendar.queries.clear();
    calendar.failure = Optional.empty();
  }

  /** A read that outruns its bound is the search's 503, with the same wait (§6.5). */
  @Test
  void answers503WithRetryAfterWhenTheInventoryCannotBeReadInTime() throws Exception {
    calendar.failure =
        Optional.of(
            new InventoryUnavailableException(
                "a calendar read outran its bound",
                new IllegalStateException("statement timeout")));

    mvc.perform(get("/api/itineraries/calendar?firstDate=2027-02-11"))
        .andExpect(status().isServiceUnavailable())
        .andExpect(header().string(HttpHeaders.RETRY_AFTER, "60"))
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(503));
  }

  /**
   * Session 11, Q6: each day with its lowest price, written as the search writes a price, or null.
   */
  @Test
  void answersEachDayWithItsLowestPrice() throws Exception {
    mvc.perform(get("/api/itineraries/calendar?origin=mad&firstDate=2027-02-11"))
        .andExpect(status().isOk())
        .andExpect(
            content()
                .json(
                    """
                    [
                      {"date": "2027-02-11"},
                      {"date": "2027-02-12", "lowestPrice": {"amount": "120.50", "currency": "EUR"}},
                      {"date": "2027-02-13"},
                      {"date": "2027-02-14"},
                      {"date": "2027-02-15"},
                      {"date": "2027-02-16"},
                      {"date": "2027-02-17"}
                    ]
                    """,
                    JsonCompareMode.STRICT));

    assertThat(calendar.queries)
        .containsExactly(
            new CalendarQuery(
                new SearchFilters(
                    Optional.of(new Airport("MAD")),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty()),
                FIRST));
  }

  /** Each bad value is a 400 whose detail names its parameter, as for the search. */
  @ParameterizedTest(name = "{0}={1}")
  @CsvSource({"origin, MADR", "maxPrice, 0", "carrier, IBX", "firstDate, 2027-02-30"})
  void answersAProblemNamingEachBadParameter(String parameter, String value) throws Exception {
    mvc.perform(
            get("/api/itineraries/calendar")
                .param("firstDate", "2027-02-11")
                .param(parameter, value))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.detail").value(startsWith(parameter + " ")));

    assertThat(calendar.queries).isEmpty();
  }

  /** The calendar has no day to start from without firstDate. */
  @Test
  void answersAProblemWithoutAFirstDate() throws Exception {
    mvc.perform(get("/api/itineraries/calendar?origin=MAD"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value("firstDate is required: a date like 2027-02-14"));

    assertThat(calendar.queries).isEmpty();
  }

  /** The search's own parameters mean nothing here, so they are refused like a misspelt one. */
  @Test
  void answersAProblemNamingAParameterItDoesNotTake() throws Exception {
    mvc.perform(get("/api/itineraries/calendar?firstDate=2027-02-11&departureDate=2027-02-14"))
        .andExpect(status().isBadRequest())
        .andExpect(
            jsonPath("$.detail")
                .value(
                    "Unknown parameter: departureDate. The calendar takes origin, destination,"
                        + " carrier, maxPrice and firstDate."));

    assertThat(calendar.queries).isEmpty();
  }
}
