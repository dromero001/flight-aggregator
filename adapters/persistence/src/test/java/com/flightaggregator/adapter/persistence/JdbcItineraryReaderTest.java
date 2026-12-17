package com.flightaggregator.adapter.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import com.flightaggregator.adapter.persistence.support.ItinerarySlots;
import com.flightaggregator.adapter.persistence.support.LockWaits;
import com.flightaggregator.adapter.persistence.support.OneSession;
import com.flightaggregator.adapter.persistence.support.PostgresTestDatabase;
import com.flightaggregator.application.port.in.InventoryUnavailableException;
import com.flightaggregator.application.port.in.SearchCriteria;
import com.flightaggregator.application.port.in.SearchFilters;
import com.flightaggregator.application.port.in.SeekPosition;
import com.flightaggregator.application.port.in.SortOrder;
import com.flightaggregator.application.port.out.InventoryState;
import com.flightaggregator.application.port.out.StoredPage;
import com.flightaggregator.domain.Airport;
import com.flightaggregator.domain.Carrier;
import com.flightaggregator.domain.Itinerary;
import com.flightaggregator.domain.ItineraryId;
import com.flightaggregator.domain.Leg;
import com.flightaggregator.domain.Money;
import com.flightaggregator.domain.Provider;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.json.JsonFactory;

class JdbcItineraryReaderTest {

  private static final Instant NOW = Instant.parse("2026-11-20T10:00:00Z");

  private static final SearchCriteria EVERYTHING_BY_PRICE = everything(SortOrder.PRICE);

  private final DataSource dataSource = PostgresTestDatabase.dataSource();
  private final JdbcClient jdbc = JdbcClient.create(dataSource);
  private final JdbcItineraryReader reader =
      new JdbcItineraryReader(new DataSourceTransactionManager(dataSource), new JsonFactory());

  private final JdbcItineraryRepository repository =
      new JdbcItineraryRepository(
          new DataSourceTransactionManager(dataSource), new JsonFactory(), 37);

  @BeforeEach
  void startFromAFreshDatabase() {
    ItinerarySlots.empty(jdbc);
  }

  /** A leg priced {@code price} before the markup, quoted before {@link #NOW}. */
  private static Leg leg(
      String carrier,
      int number,
      String from,
      String to,
      String departure,
      int minutes,
      String price) {
    OffsetDateTime departsAt = OffsetDateTime.parse(departure);
    return new Leg(
        new Carrier(carrier),
        number,
        new Airport(from),
        new Airport(to),
        departsAt,
        departsAt.plusMinutes(minutes),
        Money.euros(price),
        Provider.ALPHA,
        Instant.parse("2026-11-20T09:00:00Z"));
  }

  private static Itinerary trip(Leg... legs) {
    return new Itinerary(List.of(legs));
  }

  private void publish(Itinerary... itineraries) {
    repository.replaceInventory(NOW, sink -> List.of(itineraries).forEach(sink));
  }

  @Test
  void returnsNothingBeforeTheFirstPublication() {
    assertThat(reader.state()).isEqualTo(new InventoryState(0, Optional.empty()));
    assertThat(reader.page(EVERYTHING_BY_PRICE, Optional.empty(), 10, NOW))
        .isEqualTo(new StoredPage(0, List.of()));
  }

  @Test
  void readsAPageInPriceOrder() {
    // Final prices 315.00, 105.00 and 210.00; the cheapest departs last.
    Itinerary dearest = trip(leg("IB", 1, "MAD", "LHR", "2026-11-21T07:00:00+01:00", 120, "300"));
    Itinerary cheapest = trip(leg("IB", 2, "MAD", "LHR", "2026-11-23T07:00:00+01:00", 120, "100"));
    Itinerary middle = trip(leg("IB", 3, "MAD", "LHR", "2026-11-22T07:00:00+01:00", 120, "200"));
    publish(dearest, cheapest, middle);

    assertThat(reader.page(EVERYTHING_BY_PRICE, Optional.empty(), 2, NOW))
        .isEqualTo(new StoredPage(1, List.of(cheapest, middle)));
  }

  /**
   * The ids of every itinerary that matches, read page by page, each page after the last row of the
   * one before, until a page is short. A seek that never advances fails instead of looping.
   */
  private List<UUID> idsPageByPage(SearchCriteria criteria, int pageSize) {
    List<UUID> ids = new ArrayList<>();
    Optional<SeekPosition> after = Optional.empty();
    for (int pages = 0; pages < 20; pages++) {
      List<Itinerary> page = reader.page(criteria, after, pageSize, NOW).itineraries();
      page.forEach(itinerary -> ids.add(itinerary.id().value()));
      if (page.size() < pageSize) {
        return ids;
      }
      after = Optional.of(SeekPosition.of(page.getLast()));
    }
    throw new AssertionError("still paging after 20 pages: " + ids.size() + " ids");
  }

  /** The oracle (R11): the ids of the first publication's slot in PostgreSQL's own order. */
  private List<UUID> idsInSqlOrder(String key) {
    return jdbc.sql("SELECT id FROM itinerary_b ORDER BY " + key + ", id").query(UUID.class).list();
  }

  @Test
  void pagesThroughTiesWithoutRepeatsOrGaps() {
    OffsetDateTime first = OffsetDateTime.parse("2026-11-21T07:00:00+01:00");
    publish(
        IntStream.rangeClosed(1, 25)
            .mapToObj(
                number ->
                    trip(
                        leg(
                            "IB",
                            number,
                            "MAD",
                            "LHR",
                            first.plusMinutes(number).toString(),
                            120,
                            "100")))
            .toArray(Itinerary[]::new));

    List<UUID> ids = idsPageByPage(EVERYTHING_BY_PRICE, 10);

    assertThat(ids).hasSize(25).doesNotHaveDuplicates().isEqualTo(idsInSqlOrder("price"));
  }

  private static SearchCriteria everything(SortOrder sort) {
    return new SearchCriteria(SearchFilters.NONE, sort);
  }

  private static List<UUID> ids(Itinerary... itineraries) {
    return Stream.of(itineraries).map(itinerary -> itinerary.id().value()).toList();
  }

  /** In pages of 2, so the seek of each key runs too. */
  @Test
  void ordersByDepartureAndByDuration() {
    // In price order; by departure B, D, C, A; by duration C, B, A, D.
    Itinerary a = trip(leg("IB", 1, "MAD", "LHR", "2026-11-24T08:00:00+01:00", 300, "100"));
    Itinerary b = trip(leg("IB", 2, "MAD", "LHR", "2026-11-21T08:00:00+01:00", 200, "200"));
    Itinerary c = trip(leg("IB", 3, "MAD", "LHR", "2026-11-23T08:00:00+01:00", 100, "300"));
    Itinerary d = trip(leg("IB", 4, "MAD", "LHR", "2026-11-22T08:00:00+01:00", 400, "400"));
    publish(a, b, c, d);

    assertThat(idsPageByPage(everything(SortOrder.DEPARTURE), 2)).isEqualTo(ids(b, d, c, a));
    assertThat(idsPageByPage(everything(SortOrder.DURATION), 2)).isEqualTo(ids(c, b, a, d));
  }

  /** By price, each filter given or {@code null} for absent. */
  private static SearchCriteria filters(
      String origin, String destination, String maxPrice, String carrier) {
    return new SearchCriteria(
        new SearchFilters(
            Optional.ofNullable(origin).map(Airport::new),
            Optional.ofNullable(destination).map(Airport::new),
            Optional.ofNullable(maxPrice).map(Money::euros),
            Optional.ofNullable(carrier).map(Carrier::new),
            Optional.empty()),
        SortOrder.PRICE);
  }

  /** The ids of one page large enough for every match, in any order: prices tie. */
  private List<UUID> idsMatching(SearchCriteria criteria) {
    return reader.page(criteria, Optional.empty(), 100, NOW).itineraries().stream()
        .map(itinerary -> itinerary.id().value())
        .toList();
  }

  /** Each trip but the first fails exactly one of the four filters. */
  @Test
  void appliesEachFilterAndTheirCombination() {
    // 105.00, equal to the Max Price below.
    Itinerary matchesAll =
        trip(leg("IB", 1, "MAD", "LHR", "2026-11-21T07:00:00+01:00", 120, "100"));
    Itinerary tooDear = trip(leg("IB", 2, "MAD", "LHR", "2026-11-21T08:00:00+01:00", 120, "200"));
    Itinerary fromBarcelona =
        trip(leg("IB", 3, "BCN", "LHR", "2026-11-21T07:00:00+01:00", 120, "100"));
    Itinerary toParis = trip(leg("IB", 4, "MAD", "CDG", "2026-11-21T07:00:00+01:00", 120, "100"));
    // MAD to LHR at 94.50, interlining an IB leg with an AF one.
    Itinerary interline =
        trip(
            leg("IB", 5, "MAD", "CDG", "2026-11-21T07:00:00+01:00", 120, "40"),
            leg("AF", 6, "CDG", "LHR", "2026-11-21T10:00:00+01:00", 90, "50"));
    publish(matchesAll, tooDear, fromBarcelona, toParis, interline);

    assertThat(idsMatching(filters("MAD", null, null, null)))
        .containsExactlyInAnyOrderElementsOf(ids(matchesAll, tooDear, toParis, interline));
    assertThat(idsMatching(filters(null, "LHR", null, null)))
        .containsExactlyInAnyOrderElementsOf(ids(matchesAll, tooDear, fromBarcelona, interline));
    assertThat(idsMatching(filters(null, null, "105.00", null)))
        .containsExactlyInAnyOrderElementsOf(ids(matchesAll, fromBarcelona, toParis, interline));
    assertThat(idsMatching(filters(null, null, null, "IB")))
        .containsExactlyInAnyOrderElementsOf(ids(matchesAll, tooDear, fromBarcelona, toParis));
    assertThat(idsMatching(filters("MAD", "LHR", "105.00", "IB")))
        .containsExactlyElementsOf(ids(matchesAll));
  }

  /**
   * Session 11, Q1: the departure day is the origin airport's local day, read from the offset
   * stored beside each departure, not the day in UTC.
   */
  @Test
  void filtersByTheDepartureDayInTheOriginsLocalTime() {
    // 04:30 on the 22nd in UTC, still the 21st in New York.
    Itinerary lateFromNewYork =
        trip(leg("AA", 1, "JFK", "MAD", "2026-11-21T23:30:00-05:00", 420, "300"));
    Itinerary morningFromMadrid =
        trip(leg("IB", 2, "MAD", "LHR", "2026-11-21T07:00:00+01:00", 120, "100"));
    // 23:30 on the 21st in UTC, already the 22nd in Madrid.
    Itinerary afterMidnightFromMadrid =
        trip(leg("IB", 3, "MAD", "LHR", "2026-11-22T00:30:00+01:00", 120, "100"));
    Itinerary theDayBefore =
        trip(leg("IB", 4, "MAD", "LHR", "2026-11-20T23:00:00+01:00", 120, "100"));
    publish(lateFromNewYork, morningFromMadrid, afterMidnightFromMadrid, theDayBefore);

    assertThat(idsMatching(onDay(LocalDate.of(2026, 11, 21))))
        .containsExactlyInAnyOrderElementsOf(ids(lateFromNewYork, morningFromMadrid));
  }

  /**
   * A day's search reads only the day partitions that can hold it: the UTC days its local day spans
   * at every offset {@code ZoneOffset} allows (±18 hours), not the whole horizon nor the DEFAULT
   * partition (§4.3).
   */
  @Test
  void readsADaysSearchFromTheDayPartitionsAroundIt() throws SQLException {
    publish(trip(leg("IB", 1, "MAD", "LHR", "2026-11-25T07:00:00+01:00", 120, "100")));
    KeysetQuery query =
        KeysetQuery.of(Slot.B, onDay(LocalDate.of(2026, 11, 25)), Optional.empty(), 21, NOW);

    assertThat(partitionsScannedBy(query))
        .containsExactlyInAnyOrder(
            "itinerary_b_20261124", "itinerary_b_20261125", "itinerary_b_20261126");
  }

  /**
   * Session 11, Q6: the lowest price of each local departure day in the range, for the trips not
   * yet departed; a day with none is absent.
   */
  @Test
  void readsTheLowestPriceOfEachLocalDepartureDay() {
    Itinerary departed = trip(leg("IB", 1, "MAD", "LHR", "2026-11-20T08:00:00+01:00", 120, "10"));
    Itinerary dearer = trip(leg("IB", 2, "MAD", "LHR", "2026-11-21T07:00:00+01:00", 120, "100"));
    Itinerary cheapest = trip(leg("IB", 3, "MAD", "LHR", "2026-11-21T09:00:00+01:00", 120, "80"));
    // 04:30 on the 23rd in UTC, still the 22nd in New York.
    Itinerary lateFromNewYork =
        trip(leg("AA", 4, "JFK", "MAD", "2026-11-22T23:30:00-05:00", 420, "300"));
    Itinerary afterTheRange =
        trip(leg("IB", 5, "MAD", "LHR", "2026-11-24T07:00:00+01:00", 120, "50"));
    publish(departed, dearer, cheapest, lateFromNewYork, afterTheRange);

    assertThat(
            reader.lowestPrices(
                SearchFilters.NONE, LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 23), NOW))
        .isEqualTo(
            Map.of(
                LocalDate.of(2026, 11, 21), Money.euros("84.00"),
                LocalDate.of(2026, 11, 22), Money.euros("315.00")));
  }

  /** The calendar reads the rows the search's filters select. */
  @Test
  void appliesTheSearchsFiltersToEachDay() {
    Itinerary fromMadrid =
        trip(leg("IB", 1, "MAD", "LHR", "2026-11-21T07:00:00+01:00", 120, "100"));
    Itinerary fromBarcelona =
        trip(leg("VY", 2, "BCN", "LHR", "2026-11-21T07:00:00+01:00", 120, "50"));
    publish(fromMadrid, fromBarcelona);
    SearchFilters fromMad =
        new SearchFilters(
            Optional.of(new Airport("MAD")),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty());

    assertThat(
            reader.lowestPrices(
                fromMad, LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 21), NOW))
        .isEqualTo(Map.of(LocalDate.of(2026, 11, 21), Money.euros("105.00")));
  }

  /** By price, departing on {@code day} with no other filter. */
  private static SearchCriteria onDay(LocalDate day) {
    return new SearchCriteria(
        new SearchFilters(
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.of(day)),
        SortOrder.PRICE);
  }

  /**
   * Plan 5's end-of-plan review (I1): an origin without a destination, sorted by price, is read
   * through an index that starts with the origin, so a long-haul origin, whose trips are the
   * dearest, is not found by walking every cheaper trip first. At this volume a sequential scan
   * would be cheaper, so the session turns it off to ask which index the planner picks for this
   * statement.
   */
  @Test
  void readsAnOriginByPriceThroughAnIndexStartingWithTheOrigin() throws SQLException {
    List<Itinerary> trips = new ArrayList<>();
    IntStream.rangeClosed(1, 40)
        .forEach(
            n -> {
              String departure = "2026-11-21T%02d:%02d:00+01:00".formatted(6 + n / 4, n % 4 * 15);
              trips.add(trip(leg("IB", n, "MAD", "LHR", departure, 120, String.valueOf(50 + n))));
              trips.add(trip(leg("JL", n, "NRT", "LHR", departure, 720, String.valueOf(900 + n))));
            });
    publish(trips.toArray(Itinerary[]::new));
    KeysetQuery query =
        KeysetQuery.of(Slot.B, filters("NRT", null, null, null), Optional.empty(), 21, NOW);

    assertThat(indexKeysScannedBy(query)).containsExactly("origin, price, id");
  }

  /**
   * The re-review of closing round 1 (N1): a destination without an origin, sorted by price, is
   * read through an index that starts with the destination, so trips to a long-haul airport, the
   * dearest, are not found by walking every cheaper trip first (V9, the user's decision).
   */
  @Test
  void readsADestinationByPriceThroughAnIndexStartingWithTheDestination() throws SQLException {
    List<Itinerary> trips = new ArrayList<>();
    IntStream.rangeClosed(1, 40)
        .forEach(
            n -> {
              String departure = "2026-11-21T%02d:%02d:00+01:00".formatted(6 + n / 4, n % 4 * 15);
              trips.add(trip(leg("IB", n, "MAD", "LHR", departure, 120, String.valueOf(50 + n))));
              trips.add(trip(leg("JL", n, "LHR", "NRT", departure, 720, String.valueOf(900 + n))));
            });
    publish(trips.toArray(Itinerary[]::new));
    KeysetQuery query =
        KeysetQuery.of(Slot.B, filters(null, "NRT", null, null), Optional.empty(), 21, NOW);

    assertThat(indexKeysScannedBy(query)).containsExactly("destination, price, id");
  }

  /**
   * The day partitions the planner reads for a query, by name, e.g. {@code itinerary_b_20261125}.
   */
  private List<String> partitionsScannedBy(KeysetQuery query) throws SQLException {
    return plan(query).stream()
        .flatMap(line -> Pattern.compile(" on (itinerary_[ab]_\\w+)").matcher(line).results())
        .map(match -> match.group(1))
        .distinct()
        .toList();
  }

  /**
   * The key columns of the indexes the planner scans for a query, e.g. {@code price, id}, with
   * sequential scans turned off in its session.
   */
  private List<String> indexKeysScannedBy(KeysetQuery query) throws SQLException {
    return plan(query).stream()
        .flatMap(line -> Stream.of(line.split("Index Scan using ")).skip(1))
        .map(scan -> scan.substring(0, scan.indexOf(' ')))
        .map(
            index ->
                jdbc.sql(
                        "SELECT substring(indexdef FROM 'USING btree \\((.*)\\)')"
                            + " FROM pg_indexes WHERE indexname = ?")
                    .param(index)
                    .query(String.class)
                    .single())
        .distinct()
        .toList();
  }

  /**
   * The lines of the planner's plan for a query, with sequential scans turned off in its session.
   */
  private List<String> plan(KeysetQuery query) throws SQLException {
    List<String> plan = new ArrayList<>();
    try (Connection session = dataSource.getConnection();
        Statement settings = session.createStatement()) {
      settings.execute("SET enable_seqscan = off");
      try (var explain = session.prepareStatement("EXPLAIN " + query.sql())) {
        for (int i = 0; i < query.parameters().size(); i++) {
          explain.setObject(i + 1, query.parameters().get(i));
        }
        try (ResultSet lines = explain.executeQuery()) {
          while (lines.next()) {
            plan.add(lines.getString(1));
          }
        }
      }
    }
    return plan;
  }

  /** Search shows only departures after now (§4.1); at +01:00, NOW is 11:00 local. */
  @Test
  void hidesDepartedItineraries() {
    Itinerary departed = trip(leg("IB", 1, "MAD", "LHR", "2026-11-20T10:00:00+01:00", 120, "100"));
    Itinerary departingNow =
        trip(leg("IB", 2, "MAD", "LHR", "2026-11-20T11:00:00+01:00", 120, "200"));
    Itinerary later = trip(leg("IB", 3, "MAD", "LHR", "2026-11-20T12:00:00+01:00", 120, "300"));
    publish(departed, departingNow, later);

    assertThat(reader.page(EVERYTHING_BY_PRICE, Optional.empty(), 10, NOW).itineraries())
        .containsExactly(later);
  }

  /** The second run publishes slot a; slot b still holds the first generation, whole. */
  @Test
  void readsTheActiveSlotWithItsGeneration() {
    Instant secondRun = NOW.plusSeconds(1_800);
    publish(trip(leg("IB", 1, "MAD", "LHR", "2026-11-21T07:00:00+01:00", 120, "100")));
    Itinerary current = trip(leg("IB", 2, "MAD", "LHR", "2026-11-21T08:00:00+01:00", 120, "200"));
    repository.replaceInventory(secondRun, sink -> sink.accept(current));

    assertThat(reader.page(EVERYTHING_BY_PRICE, Optional.empty(), 10, NOW))
        .isEqualTo(new StoredPage(2, List.of(current)));
    assertThat(reader.state()).isEqualTo(new InventoryState(2, Optional.of(secondRun)));
  }

  /**
   * A refresh (Q2-B) deletes rows of the active slot and bumps the generation in one transaction. A
   * page that read the generation before the refresh committed still reads that generation's rows,
   * so the page and its generation agree. The page's wait for the lock counts toward its 2 s bound,
   * a constant, so the refresh must commit within it; it does in milliseconds, but a stall of 2 s
   * on a loaded machine would cut the page and fail the test.
   */
  @Test
  void readsTheGenerationAndItsRowsInOneSnapshot() throws Exception {
    Itinerary first = trip(leg("IB", 1, "MAD", "LHR", "2026-11-21T07:00:00+01:00", 120, "100"));
    publish(first);
    try (Connection refresh = dataSource.getConnection()) {
      refresh.setAutoCommit(false);
      try (Statement statement = refresh.createStatement()) {
        statement.execute("LOCK TABLE itinerary_b IN ACCESS EXCLUSIVE MODE");
      }
      CompletableFuture<StoredPage> page =
          CompletableFuture.supplyAsync(
              () -> reader.page(EVERYTHING_BY_PRICE, Optional.empty(), 10, NOW));
      // The generation's read takes no lock the refresh holds, so the page's first statement to
      // wait for the refresh is its read of slot b, after it has read the generation.
      LockWaits.awaitAStatementBlockedBy(jdbc, LockWaits.backendPid(refresh));

      try (Statement statement = refresh.createStatement()) {
        statement.execute("DELETE FROM itinerary_b");
        statement.execute("UPDATE inventory_publication SET generation = generation + 1");
      }
      refresh.commit();

      assertThat(page.get(15, TimeUnit.SECONDS)).isEqualTo(new StoredPage(1, List.of(first)));
    }
  }

  /**
   * How many client backends, this one and {@code holder} apart, run a statement or hold a
   * transaction open, aborted or not. An aborted transaction has no {@code xact_start}, so the
   * state is what tells.
   */
  private long busyBackendsBesides(Connection holder) throws SQLException {
    return jdbc.sql(
            "SELECT count(*) FROM pg_stat_activity WHERE backend_type = 'client backend'"
                + " AND state <> 'idle' AND pid NOT IN (pg_backend_pid(), ?)")
        .param(LockWaits.backendPid(holder))
        .query(Long.class)
        .single();
  }

  /**
   * A read that takes longer than its bound, here waiting for a lock on its slot, fails with
   * PostgreSQL's statement timeout and rolls back: it holds neither its connection nor its {@code
   * ACCESS SHARE} lock on the slot any longer, which a run's {@code TRUNCATE} of the slot would
   * wait for. The failure is the port's {@link InventoryUnavailableException}, which the API
   * answers with 503 and Retry-After (plan 5's end-of-plan review, I1).
   */
  @Test
  void cutsAReadThatTakesLongerThanItsBound() throws SQLException {
    publish(trip(leg("IB", 1, "MAD", "LHR", "2026-11-21T07:00:00+01:00", 120, "100")));
    try (Connection holder = dataSource.getConnection()) {
      holder.setAutoCommit(false);
      try (Statement statement = holder.createStatement()) {
        statement.execute("LOCK TABLE itinerary_b IN ACCESS EXCLUSIVE MODE");
      }

      Throwable failure =
          assertTimeoutPreemptively(
              Duration.ofSeconds(10),
              () ->
                  catchThrowable(
                      () -> reader.page(EVERYTHING_BY_PRICE, Optional.empty(), 10, NOW)));

      // Spring translates PostgreSQL's query_canceled, 57014, into a QueryTimeoutException.
      assertThat(failure)
          .isInstanceOf(InventoryUnavailableException.class)
          .cause()
          .isInstanceOf(QueryTimeoutException.class);
      assertThat(((QueryTimeoutException) failure.getCause()).getMostSpecificCause())
          .isInstanceOfSatisfying(
              SQLException.class, cause -> assertThat(cause.getSQLState()).isEqualTo("57014"))
          .hasMessageContaining("statement timeout");
      assertThat(busyBackendsBesides(holder)).isZero();
      holder.rollback();
    }
  }

  /**
   * A read that gets no pooled connection within the pool's wait is the inventory busy too, not a
   * bug: the same port failure, which the API answers with 503 and Retry-After, never a 500 (G1,
   * the user's decision of 2026-11-16). The pool here fails as Hikari does when no connection frees
   * within its {@code connection-timeout}.
   */
  @Test
  void answersUnavailableWhenNoPooledConnectionFreesInTime() {
    SQLTransientConnectionException noConnection =
        new SQLTransientConnectionException(
            "HikariPool-1 - Connection is not available, request timed out after 2000ms");
    JdbcItineraryReader exhaustedReader = readerWhosePoolFailsWith(noConnection);

    assertThat(
            catchThrowable(
                () -> exhaustedReader.page(EVERYTHING_BY_PRICE, Optional.empty(), 10, NOW)))
        .isInstanceOf(InventoryUnavailableException.class)
        .hasRootCause(noConnection);
  }

  /**
   * Only the pool's wait is the inventory busy: any other failure to open a connection, such as a
   * refused login, stays what it is, a 500 to look into, not a 503 to retry (G1's review, Minor 7).
   */
  @Test
  void leavesAnyOtherFailureToConnectAsItIs() {
    SQLException refused = new SQLException("password authentication failed", "28P01");
    JdbcItineraryReader refusedReader = readerWhosePoolFailsWith(refused);

    assertThat(
            catchThrowable(
                () -> refusedReader.page(EVERYTHING_BY_PRICE, Optional.empty(), 10, NOW)))
        .isInstanceOf(CannotCreateTransactionException.class)
        .hasCause(refused);
  }

  /** A reader over a pool whose every connection request fails with {@code failure}. */
  private JdbcItineraryReader readerWhosePoolFailsWith(SQLException failure) {
    DataSource failing =
        new DelegatingDataSource(dataSource) {
          @Override
          public Connection getConnection() throws SQLException {
            throw failure;
          }
        };
    return new JdbcItineraryReader(new DataSourceTransactionManager(failing), new JsonFactory());
  }

  static Stream<Named<Consumer<JdbcItineraryReader>>> everyRead() {
    return Stream.of(
        Named.of("state", reader -> reader.state()),
        Named.of("page", reader -> reader.page(EVERYTHING_BY_PRICE, Optional.empty(), 10, NOW)),
        Named.of(
            "byId",
            reader ->
                reader.byId(
                    new ItineraryId(UUID.fromString("0f8e3a52-1c3b-4b6e-9d2a-5b7c8e9f0a1b")))));
  }

  /**
   * Each read bounds its statements at 2 s, in its own transaction alone. The read runs in an
   * enclosing transaction, which it joins, so the setting is read once the read has run; then,
   * after the commit, in the same session, where it must be gone, or it would bound whatever next
   * borrows a pooled connection.
   */
  @ParameterizedTest
  @MethodSource("everyRead")
  void boundsEachReadToTwoSeconds(Consumer<JdbcItineraryReader> read) {
    try (OneSession session = new OneSession()) {
      DataSourceTransactionManager transactions =
          new DataSourceTransactionManager(session.dataSource());
      JdbcItineraryReader sessionReader = new JdbcItineraryReader(transactions, new JsonFactory());

      String duringTheRead =
          new TransactionTemplate(transactions)
              .execute(
                  status -> {
                    read.accept(sessionReader);
                    return session.show("statement_timeout");
                  });

      assertThat(duringTheRead).isEqualTo("2s");
      assertThat(session.show("statement_timeout")).isEqualTo("0");
    }
  }

  /** Re-price must still find a choice that has left, to offer its alternative (Q4). */
  @Test
  void findsAnItineraryByIdEvenOnceDeparted() {
    Itinerary departed = trip(leg("IB", 1, "MAD", "LHR", "2026-11-20T10:00:00+01:00", 120, "100"));
    publish(departed, trip(leg("IB", 2, "MAD", "LHR", "2026-11-21T07:00:00+01:00", 120, "200")));

    assertThat(reader.byId(departed.id())).contains(departed);
  }

  /** Unknown to the active generation, even when the previous one, still whole, has it (Q4). */
  @Test
  void findsNothingForAnUnknownId() {
    Itinerary replaced = trip(leg("IB", 1, "MAD", "LHR", "2026-11-21T07:00:00+01:00", 120, "100"));
    publish(replaced);
    publish(trip(leg("IB", 2, "MAD", "LHR", "2026-11-21T08:00:00+01:00", 120, "200")));

    assertThat(
            reader.byId(new ItineraryId(UUID.fromString("0f8e3a52-1c3b-4b6e-9d2a-5b7c8e9f0a1b"))))
        .isEmpty();
    assertThat(reader.byId(replaced.id())).isEmpty();
  }
}
