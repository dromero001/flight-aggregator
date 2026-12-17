package com.flightaggregator.bootstrap.config;

import com.flightaggregator.application.port.in.PriceCalendar;
import com.flightaggregator.application.port.out.Clock;
import com.flightaggregator.application.port.out.DailyLowestPrices;
import com.flightaggregator.application.service.PriceCalendarService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class PriceCalendarConfig {

  @Bean
  PriceCalendar priceCalendar(DailyLowestPrices prices, Clock clock) {
    return new PriceCalendarService(prices, clock);
  }
}
