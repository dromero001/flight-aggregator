package com.flightaggregator.bootstrap.observability;

import com.flightaggregator.application.port.in.RepriceItinerary;
import com.flightaggregator.application.port.in.RepriceResult;
import com.flightaggregator.domain.ItineraryId;
import io.micrometer.core.instrument.MeterRegistry;

public final class CountedRepriceItinerary implements RepriceItinerary {

  private final RepriceItinerary reprice;
  private final MeterRegistry meters;

  public CountedRepriceItinerary(RepriceItinerary reprice, MeterRegistry meters) {
    this.reprice = reprice;
    this.meters = meters;
  }

  @Override
  public RepriceResult reprice(ItineraryId id) {
    RepriceResult result = reprice.reprice(id);
    meters.counter("reprice.result", "result", nameOf(result)).increment();
    return result;
  }

  private static String nameOf(RepriceResult result) {
    return switch (result) {
      case RepriceResult.Confirmed _ -> "CONFIRMED";
      case RepriceResult.PriceChanged _ -> "PRICE_CHANGED";
      case RepriceResult.Alternative _ -> "ALTERNATIVE";
      case RepriceResult.Unconfirmable(var reason) -> reason.name();
      case RepriceResult.NotFound _ -> "NOT_FOUND";
    };
  }
}
