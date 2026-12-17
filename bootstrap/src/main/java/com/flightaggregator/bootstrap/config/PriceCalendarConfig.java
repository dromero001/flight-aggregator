package com.flightaggregator.bootstrap.config;

import com.flightaggregator.application.port.in.PriceCalendar;
import com.flightaggregator.application.port.out.Clock;
import com.flightaggregator.application.port.out.DailyLowestPrices;
import com.flightaggregator.application.service.PriceCalendarService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The price calendar beside a dated search (session 11, Q6): the lowest price of each day, read
 * from the slot the search reads ({@code PersistenceConfig}'s reader).
 */
@Configuration(proxyBeanMethods = false)
class PriceCalendarConfig {

  @Bean
  PriceCalendar priceCalendar(DailyLowestPrices prices, Clock clock) {
    return new PriceCalendarService(prices, clock);
  }
}
