package com.flightaggregator.adapter.web;

import com.flightaggregator.application.port.in.CalendarQuery;
import com.flightaggregator.application.port.in.SearchFilters;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

record CalendarParameters(
    String origin, String destination, String carrier, String maxPrice, String firstDate) {

  static final List<String> NAMES = FilterParameters.names(CalendarParameters.class);

  static void refuseUnknown(Collection<String> sent) {
    FilterParameters.refuseUnknown("calendar", NAMES, sent);
  }

  CalendarQuery toQuery() {
    return new CalendarQuery(
        new SearchFilters(
            FilterParameters.airport("origin", origin),
            FilterParameters.airport("destination", destination),
            FilterParameters.maxPrice(maxPrice),
            FilterParameters.carrier(carrier),
            Optional.empty()),
        FilterParameters.date("firstDate", firstDate)
            .orElseThrow(
                () ->
                    new InvalidParameterException(
                        "firstDate is required: a date like 2027-02-14")));
  }
}
