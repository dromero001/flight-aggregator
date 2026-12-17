package com.flightaggregator.adapter.web;

import com.flightaggregator.domain.Airport;
import com.flightaggregator.domain.Carrier;
import com.flightaggregator.domain.Money;
import java.lang.reflect.RecordComponent;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

final class QueryParameters {

  static final String AIRPORT = "^[A-Za-z]{3}$";
  static final String CARRIER = "^[A-Za-z0-9]{2}$";
  static final String AMOUNT = "^(?!0+(\\.0{1,2})?$)[0-9]{1,9}(\\.[0-9]{1,2})?$";
  static final String DATE = "^[0-9]{4}-[0-9]{2}-[0-9]{2}$";
  static final String ORIGIN_DESCRIPTION =
      "The airport the trip departs from: a three-letter code, in any case";
  static final String DESTINATION_DESCRIPTION =
      "The airport the trip arrives at: a three-letter code, in any case";
  static final String MAX_PRICE_DESCRIPTION =
      "The highest final price in euros, inclusive, above 0";
  static final String CARRIER_DESCRIPTION =
      "The airline that operates every leg: a two-character code, in any case";

  private static final String MAX_PRICE_RULE =
      "maxPrice must be an amount in euros above 0, with at most two decimals, like 150 or 149.99";

  private QueryParameters() {}

  static List<String> names(Class<? extends Record> parameters) {
    return Arrays.stream(parameters.getRecordComponents()).map(RecordComponent::getName).toList();
  }

  static void refuseUnknown(String endpoint, List<String> names, Collection<String> sent) {
    List<String> unknown = sent.stream().filter(name -> !names.contains(name)).toList();
    if (!unknown.isEmpty()) {
      throw new InvalidParameterException(
          (unknown.size() == 1 ? "Unknown parameter: " : "Unknown parameters: ")
              + String.join(", ", unknown)
              + ". The "
              + endpoint
              + " takes "
              + String.join(", ", names.subList(0, names.size() - 1))
              + " and "
              + names.getLast()
              + ".");
    }
  }

  static Optional<Airport> airport(String parameter, String code) {
    return matching(code, AIRPORT, parameter + " must be a three-letter airport code, like MAD")
        .map(value -> new Airport(value.toUpperCase(Locale.ROOT)));
  }

  static Optional<Money> maxPrice(String amount) {
    return matching(amount, AMOUNT, MAX_PRICE_RULE).map(Money::euros);
  }

  static Optional<Carrier> carrier(String code) {
    return matching(code, CARRIER, "carrier must be a two-character airline code, like IB")
        .map(value -> new Carrier(value.toUpperCase(Locale.ROOT)));
  }

  static Optional<LocalDate> date(String parameter, String date) {
    String rule = parameter + " must be a date like 2027-02-14";
    return matching(date, DATE, rule)
        .map(
            value -> {
              try {
                return LocalDate.parse(value);
              } catch (DateTimeParseException notInTheCalendar) {
                throw new InvalidParameterException(rule);
              }
            });
  }

  static Optional<String> matching(String value, String pattern, String rule) {
    if (value != null && !value.matches(pattern)) {
      throw new InvalidParameterException(rule);
    }
    return Optional.ofNullable(value);
  }
}
