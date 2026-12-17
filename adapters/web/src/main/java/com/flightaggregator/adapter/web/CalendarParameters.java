package com.flightaggregator.adapter.web;

import com.flightaggregator.application.port.in.CalendarQuery;
import com.flightaggregator.application.port.in.SearchFilters;
import java.util.Collection;
import java.util.List;

record CalendarParameters(
    String origin, String destination, String carrier, String maxPrice, String firstDate) {

  static final List<String> NAMES = QueryParameters.names(CalendarParameters.class);

  static void refuseUnknown(Collection<String> sent) {
    QueryParameters.refuseUnknown("calendar", NAMES, sent);
  }

  CalendarQuery toQuery() {
    return new CalendarQuery(
        new SearchFilters(
            QueryParameters.airport("origin", origin),
            QueryParameters.airport("destination", destination),
            QueryParameters.maxPrice(maxPrice),
            QueryParameters.carrier(carrier)),
        QueryParameters.date("firstDate", firstDate)
            .orElseThrow(
                () ->
                    new InvalidParameterException(
                        "firstDate is required: a date like 2027-02-14")));
  }
}
