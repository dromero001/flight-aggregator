package com.flightaggregator.bootstrap.observability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.flightaggregator.application.port.in.RepriceItinerary;
import com.flightaggregator.application.port.in.RepriceResult;
import com.flightaggregator.application.port.in.RepriceResult.Unconfirmable.Reason;
import com.flightaggregator.domain.Airport;
import com.flightaggregator.domain.Carrier;
import com.flightaggregator.domain.Itinerary;
import com.flightaggregator.domain.ItineraryId;
import com.flightaggregator.domain.Leg;
import com.flightaggregator.domain.Money;
import com.flightaggregator.domain.Provider;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class CountedRepriceItineraryTest {

  private static final ItineraryId CHOICE =
      new ItineraryId(UUID.fromString("0f8e3a52-1c3b-4b6e-9d2a-5b7c8e9f0a1b"));

  private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

  @Test
  void countsEachUnconfirmableRepriceUnderItsReason() {
    RepriceResult noTrip = new RepriceResult.Unconfirmable(Reason.NO_TRIP_THAT_DAY);
    RepriceItinerary counted = new CountedRepriceItinerary(id -> noTrip, meters);

    assertThat(counted.reprice(CHOICE)).isEqualTo(noTrip);
    assertThat(meters.counter("reprice.result", "result", "NO_TRIP_THAT_DAY").count()).isEqualTo(1);
  }

  @ParameterizedTest
  @MethodSource("answers")
  void countsEveryOtherAnswerUnderItsName(RepriceResult answer, String result) {
    RepriceItinerary counted = new CountedRepriceItinerary(id -> answer, meters);

    counted.reprice(CHOICE);

    assertThat(meters.counter("reprice.result", "result", result).count()).isEqualTo(1);
  }

  static Stream<Arguments> answers() {
    Itinerary trip =
        new Itinerary(
            List.of(
                new Leg(
                    new Carrier("IB"),
                    3170,
                    new Airport("MAD"),
                    new Airport("LHR"),
                    OffsetDateTime.parse("2026-11-25T07:15:00Z"),
                    OffsetDateTime.parse("2026-11-25T09:15:00Z"),
                    Money.euros("100.00"),
                    Provider.ALPHA,
                    Instant.parse("2026-11-20T10:40:00Z"))));
    return Stream.of(
        arguments(new RepriceResult.Confirmed(trip), "CONFIRMED"),
        arguments(new RepriceResult.PriceChanged(trip, Money.euros("90.00")), "PRICE_CHANGED"),
        arguments(new RepriceResult.Alternative(trip), "ALTERNATIVE"),
        arguments(new RepriceResult.Unconfirmable(Reason.NONE_CONFIRMED), "NONE_CONFIRMED"),
        arguments(new RepriceResult.NotFound(), "NOT_FOUND"));
  }
}
