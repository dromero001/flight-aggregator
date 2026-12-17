package com.flightaggregator.bootstrap.config;

import com.flightaggregator.application.port.in.RepriceItinerary;
import com.flightaggregator.application.port.in.RepriceSettings;
import com.flightaggregator.application.port.out.Clock;
import com.flightaggregator.application.port.out.FlightProvider;
import com.flightaggregator.application.port.out.ItineraryReader;
import com.flightaggregator.application.port.out.ItineraryRepository;
import com.flightaggregator.application.port.out.OfferStore;
import com.flightaggregator.application.service.RepriceItineraryService;
import com.flightaggregator.bootstrap.observability.CountedItineraryRepository;
import com.flightaggregator.bootstrap.observability.CountedRepriceItinerary;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The re-price use case (§6.3, §6.5), over the three providers and the stores; each of its answers,
 * and what becomes of each of its updates in place, is counted (§6.10).
 */
@Configuration(proxyBeanMethods = false)
class RepriceConfig {

  /**
   * Q9: at most 3 alternatives, and no quote started after 10 s, since one quote with its retries
   * can take about 8 s.
   */
  private static final RepriceSettings SETTINGS = new RepriceSettings(3, Duration.ofSeconds(10));

  @Bean
  RepriceItinerary repriceItinerary(
      ItineraryReader reader,
      OfferStore offers,
      List<FlightProvider> providers,
      ItineraryRepository itineraries,
      Clock clock,
      MeterRegistry meters,
      ThreadFactory contextThreads) {
    return new CountedRepriceItinerary(
        new RepriceItineraryService(
            reader,
            offers,
            providers,
            new CountedItineraryRepository(itineraries, meters),
            clock,
            SETTINGS,
            contextThreads),
        meters);
  }
}
