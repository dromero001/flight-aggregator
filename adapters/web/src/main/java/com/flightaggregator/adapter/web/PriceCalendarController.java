package com.flightaggregator.adapter.web;

import com.flightaggregator.application.port.in.PriceCalendar;
import com.flightaggregator.application.port.in.RateLimitedAction;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The public price calendar (session 11, Q6): the lowest price of each of seven days, for the
 * dashboard's strip above a dated search. It takes the search's filters, read by the same rules,
 * and the first day; the dashboard chooses that day, since only it knows the horizon (Q5).
 */
@RestController
public final class PriceCalendarController {

  private final PriceCalendar calendar;

  public PriceCalendarController(PriceCalendar calendar) {
    this.calendar = calendar;
  }

  @GetMapping(path = "/api/itineraries/calendar", produces = MediaType.APPLICATION_JSON_VALUE)
  @RateLimited(RateLimitedAction.CALENDAR)
  @ApiResponse(responseCode = "200", description = "Seven days from firstDate, in order")
  @ApiResponse(
      responseCode = "400",
      description = "A parameter is not valid or firstDate is missing; the detail names it",
      content =
          @Content(
              mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "503",
      description = "The calendar took too long to read; try again after Retry-After",
      headers =
          @Header(
              name = HttpHeaders.RETRY_AFTER,
              required = true,
              description = "How many seconds to wait before asking again",
              schema = @Schema(type = "integer", minimum = "0")),
      content =
          @Content(
              mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
              schema = @Schema(implementation = ProblemDetail.class)))
  List<DayPriceResponse> calendar(
      @Parameter(
              description = "The airport the trip departs from: a three-letter code, in any case",
              schema = @Schema(pattern = FilterParameters.AIRPORT))
          @RequestParam(name = "origin", required = false)
          String origin,
      @Parameter(
              description = "The airport the trip arrives at: a three-letter code, in any case",
              schema = @Schema(pattern = FilterParameters.AIRPORT))
          @RequestParam(name = "destination", required = false)
          String destination,
      @Parameter(
              description = "The highest final price in euros, inclusive, above 0",
              schema = @Schema(pattern = FilterParameters.AMOUNT))
          @RequestParam(name = "maxPrice", required = false)
          String maxPrice,
      @Parameter(
              description =
                  "The airline that operates every leg: a two-character code, in any case",
              schema = @Schema(pattern = FilterParameters.CARRIER))
          @RequestParam(name = "carrier", required = false)
          String carrier,
      @Parameter(
              required = true,
              description =
                  "The first of the seven days, in the origin airport's local time: an ISO date",
              schema = @Schema(type = "string", format = "date", pattern = FilterParameters.DATE))
          @RequestParam(name = "firstDate", required = false)
          String firstDate,
      HttpServletRequest request) {
    CalendarParameters.refuseUnknown(request.getParameterMap().keySet());
    CalendarParameters parameters =
        new CalendarParameters(origin, destination, carrier, maxPrice, firstDate);
    return calendar.week(parameters.toQuery()).stream().map(DayPriceResponse::of).toList();
  }
}
