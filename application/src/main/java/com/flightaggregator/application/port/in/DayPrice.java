package com.flightaggregator.application.port.in;

import com.flightaggregator.domain.Money;
import java.time.LocalDate;
import java.util.Optional;

/** One day of a price calendar: its lowest price, or none when no itinerary leaves that day. */
public record DayPrice(LocalDate date, Optional<Money> lowestPrice) {}
