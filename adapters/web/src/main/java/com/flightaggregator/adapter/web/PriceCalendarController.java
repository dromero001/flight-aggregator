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
              description = QueryParameters.ORIGIN_DESCRIPTION,
              schema = @Schema(pattern = QueryParameters.AIRPORT))
          @RequestParam(name = "origin", required = false)
          String origin,
      @Parameter(
              description = QueryParameters.DESTINATION_DESCRIPTION,
              schema = @Schema(pattern = QueryParameters.AIRPORT))
          @RequestParam(name = "destination", required = false)
          String destination,
      @Parameter(
              description = QueryParameters.MAX_PRICE_DESCRIPTION,
              schema = @Schema(pattern = QueryParameters.AMOUNT))
          @RequestParam(name = "maxPrice", required = false)
          String maxPrice,
      @Parameter(
              description = QueryParameters.CARRIER_DESCRIPTION,
              schema = @Schema(pattern = QueryParameters.CARRIER))
          @RequestParam(name = "carrier", required = false)
          String carrier,
      @Parameter(
              required = true,
              description =
                  "The first of the seven days, in the origin airport's local time: an ISO date",
              schema = @Schema(type = "string", format = "date", pattern = QueryParameters.DATE))
          @RequestParam(name = "firstDate", required = false)
          String firstDate,
      HttpServletRequest request) {
    CalendarParameters.refuseUnknown(request.getParameterMap().keySet());
    CalendarParameters parameters =
        new CalendarParameters(origin, destination, carrier, maxPrice, firstDate);
    return calendar.week(parameters.toQuery()).stream().map(DayPriceResponse::of).toList();
  }
}
