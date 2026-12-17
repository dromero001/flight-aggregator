package com.flightaggregator.adapter.web;

import com.flightaggregator.application.port.in.CalendarQuery;
import com.flightaggregator.application.port.in.SearchFilters;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * The price calendar's query parameters as the client sent them, and the query they make (session
 * 11, Q6): the search's filters, by {@link FilterParameters}' rules, and the first of the seven
 * days, which is required. A parameter the calendar does not take is refused.
 */
record CalendarParameters(
    String origin, String destination, String carrier, String maxPrice, String firstDate) {

  /** Every parameter the calendar takes: this record's components, bound one to one. */
  static final List<String> NAMES = FilterParameters.names(CalendarParameters.class);

  /** Refuses the request when it names a parameter the calendar does not take. */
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
