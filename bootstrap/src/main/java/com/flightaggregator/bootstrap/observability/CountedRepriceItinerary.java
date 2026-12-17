package com.flightaggregator.bootstrap.observability;

import com.flightaggregator.application.port.in.RepriceItinerary;
import com.flightaggregator.application.port.in.RepriceResult;
import com.flightaggregator.application.port.in.RepriceResult.Unconfirmable.Reason;
import com.flightaggregator.domain.ItineraryId;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Arrays;
import java.util.stream.Stream;

public final class CountedRepriceItinerary implements RepriceItinerary {

  private static final String CONFIRMED = "CONFIRMED";
  private static final String PRICE_CHANGED = "PRICE_CHANGED";
  private static final String ALTERNATIVE = "ALTERNATIVE";
  private static final String NOT_FOUND = "NOT_FOUND";

  private final RepriceItinerary reprice;
  private final MeterRegistry meters;

  public CountedRepriceItinerary(RepriceItinerary reprice, MeterRegistry meters) {
    this.reprice = reprice;
    this.meters = meters;
    Stream.concat(
            Stream.of(CONFIRMED, PRICE_CHANGED, ALTERNATIVE, NOT_FOUND),
            Arrays.stream(Reason.values()).map(Reason::name))
        .forEach(this::counter);
  }

  @Override
  public RepriceResult reprice(ItineraryId id) {
    RepriceResult result = reprice.reprice(id);
    counter(nameOf(result)).increment();
    return result;
  }

  private Counter counter(String result) {
    return meters.counter("reprice.result", "result", result);
  }

  private static String nameOf(RepriceResult result) {
    return switch (result) {
      case RepriceResult.Confirmed _ -> CONFIRMED;
      case RepriceResult.PriceChanged _ -> PRICE_CHANGED;
      case RepriceResult.Alternative _ -> ALTERNATIVE;
      case RepriceResult.Unconfirmable(var reason) -> reason.name();
      case RepriceResult.NotFound _ -> NOT_FOUND;
    };
  }
}
