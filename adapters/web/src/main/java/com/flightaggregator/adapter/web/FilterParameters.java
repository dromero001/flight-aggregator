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

/**
 * The rules of the search's filter parameters, which the price calendar reads too: their patterns,
 * documented in the contract, and how each value is read (§4, Q9). Each value must match its
 * pattern in full, ASCII only, so a code that upper-cases into another one (the dotless {@code ı})
 * is refused; a bad value is an {@link InvalidParameterException} whose message starts with the
 * parameter's name.
 */
final class FilterParameters {

  static final String AIRPORT = "^[A-Za-z]{3}$";
  static final String CARRIER = "^[A-Za-z0-9]{2}$";
  static final String AMOUNT = "^(?!0+(\\.0{1,2})?$)[0-9]{1,9}(\\.[0-9]{1,2})?$";
  static final String DATE = "^[0-9]{4}-[0-9]{2}-[0-9]{2}$";

  private static final String MAX_PRICE_RULE =
      "maxPrice must be an amount in euros above 0, with at most two decimals, like 150 or 149.99";

  private FilterParameters() {}

  /** The components of a record of parameters, in order: the names its endpoint binds. */
  static List<String> names(Class<? extends Record> parameters) {
    return Arrays.stream(parameters.getRecordComponents()).map(RecordComponent::getName).toList();
  }

  /**
   * Refuses the request when it names a parameter the endpoint does not take, so a misspelt one
   * never widens the search; {@code endpoint} names it in the message ("The search takes …").
   */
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

  /** A well-formed day that is not in the calendar, such as 2027-02-30, is refused too. */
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

  /** The value, when the client sent one, refused with the rule unless it matches in full. */
  static Optional<String> matching(String value, String pattern, String rule) {
    if (value != null && !value.matches(pattern)) {
      throw new InvalidParameterException(rule);
    }
    return Optional.ofNullable(value);
  }
}
