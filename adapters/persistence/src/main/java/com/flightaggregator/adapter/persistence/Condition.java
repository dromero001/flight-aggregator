package com.flightaggregator.adapter.persistence;

import static java.util.stream.Collectors.joining;

import java.util.List;

/** One fixed fragment of a {@code WHERE} clause, and the values of its {@code ?} parameters. */
record Condition(String sql, List<Object> values) {

  Condition(String sql, Object... values) {
    this(sql, List.of(values));
  }

  /** Every condition at once: their fragments joined with {@code AND}, their values in order. */
  static Condition all(List<Condition> conditions) {
    return new Condition(
        conditions.stream().map(Condition::sql).collect(joining(" AND ")),
        conditions.stream().flatMap(condition -> condition.values().stream()).toList());
  }
}
