package com.flightaggregator.adapter.persistence;

import java.util.List;

/** One fixed fragment of a {@code WHERE} clause, and the values of its {@code ?} parameters. */
record Condition(String sql, List<Object> values) {

  Condition(String sql, Object... values) {
    this(sql, List.of(values));
  }
}
