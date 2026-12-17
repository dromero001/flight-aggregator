package com.flightaggregator.adapter.web;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.flightaggregator.application.port.in.DayPrice;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/**
 * One day of the price calendar and its lowest price, written as the search writes a price. A day
 * without flights has none, left out as {@link RepriceResponse} leaves out a previous price.
 */
record DayPriceResponse(
    @Schema(requiredMode = REQUIRED) LocalDate date,
    @Schema(description = "The day's lowest price; absent when no itinerary leaves that day")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        ItineraryResponse.Price lowestPrice) {

  static DayPriceResponse of(DayPrice day) {
    return new DayPriceResponse(
        day.date(), day.lowestPrice().map(ItineraryResponse.Price::of).orElse(null));
  }
}
