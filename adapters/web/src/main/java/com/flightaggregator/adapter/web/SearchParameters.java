package com.flightaggregator.adapter.web;

import com.flightaggregator.application.port.in.SearchCriteria;
import com.flightaggregator.application.port.in.SearchFilters;
import com.flightaggregator.application.port.in.SearchQuery;
import com.flightaggregator.application.port.in.SortOrder;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The search's query parameters as the client sent them, each absent or its text, and the query
 * they make (§4, §5.4, Q9). The filters follow {@link FilterParameters}' rules; a bad cursor is an
 * {@code InvalidCursorException}. A parameter the search does not take is refused too. The names,
 * the default and the largest page size are the ones {@link SearchController} reads and documents
 * in the contract.
 */
record SearchParameters(
    String origin,
    String destination,
    String carrier,
    String maxPrice,
    String departureDate,
    String sort,
    String limit,
    String cursor) {

  /**
   * Every parameter the search takes: this record's components, which {@link SearchController}
   * binds one to one, so the list cannot drift from them. They are in the order the docs and the
   * dashboard's filters list them.
   */
  static final List<String> NAMES = FilterParameters.names(SearchParameters.class);

  static final String PRICE = "price";
  static final String DEPARTURE = "departure";
  static final String DURATION = "duration";
  static final String DEFAULT_SORT = PRICE;
  static final int DEFAULT_LIMIT = 20;
  static final int MAXIMUM_LIMIT = 100;

  private static final String LIMIT = "^[0-9]{1,3}$";
  private static final String LIMIT_RULE =
      "limit must be a whole number from 1 to " + MAXIMUM_LIMIT;

  private static final Map<String, SortOrder> SORT_ORDERS =
      Map.of(PRICE, SortOrder.PRICE, DEPARTURE, SortOrder.DEPARTURE, DURATION, SortOrder.DURATION);

  /** Refuses the request when it names a parameter the search does not take. */
  static void refuseUnknown(Collection<String> sent) {
    FilterParameters.refuseUnknown("search", NAMES, sent);
  }

  SearchQuery toQuery() {
    return new SearchQuery(
        new SearchCriteria(
            new SearchFilters(
                FilterParameters.airport("origin", origin),
                FilterParameters.airport("destination", destination),
                FilterParameters.maxPrice(maxPrice),
                FilterParameters.carrier(carrier),
                FilterParameters.date("departureDate", departureDate)),
            sortOrder(sort)),
        limit(limit),
        Optional.ofNullable(cursor).map(CursorCodec::decode));
  }

  private static SortOrder sortOrder(String sort) {
    SortOrder order = SORT_ORDERS.get(sort == null ? DEFAULT_SORT : sort);
    if (order == null) {
      throw new InvalidParameterException("sort must be price, departure or duration");
    }
    return order;
  }

  private static int limit(String limit) {
    int value =
        FilterParameters.matching(limit, LIMIT, LIMIT_RULE)
            .map(Integer::parseInt)
            .orElse(DEFAULT_LIMIT);
    if (value < 1 || value > MAXIMUM_LIMIT) {
      throw new InvalidParameterException(LIMIT_RULE);
    }
    return value;
  }
}
