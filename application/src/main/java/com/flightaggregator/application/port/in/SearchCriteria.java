package com.flightaggregator.application.port.in;

import com.flightaggregator.domain.Airport;
import com.flightaggregator.domain.Carrier;
import com.flightaggregator.domain.Money;
import java.time.LocalDate;
import java.util.Optional;

/**
 * What a search asks for: its filters, each optional and combinable (§4), and its sort order. Max
 * Price is inclusive; Carrier matches a trip whose every leg that carrier operates; the departure
 * date is the day the trip leaves in its origin airport's local time (session 11, Q1).
 */
public record SearchCriteria(
    Optional<Airport> origin,
    Optional<Airport> destination,
    Optional<Money> maxPrice,
    Optional<Carrier> carrier,
    Optional<LocalDate> departureDate,
    SortOrder sort) {}
