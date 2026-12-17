package com.flightaggregator.adapter.persistence;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

record Condition(String sql, List<Object> values) {

  Condition(String sql, Object... values) {
    this(sql, List.of(values));
  }

  Condition and(Condition other) {
    return new Condition(
        sql + " AND " + other.sql, Stream.concat(values.stream(), other.values.stream()).toList());
  }

  Condition and(Optional<Condition> other) {
    return other.map(this::and).orElse(this);
  }
}
