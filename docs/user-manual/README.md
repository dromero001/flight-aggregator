# Flight Aggregator user manual

This manual shows how to use the Flight Aggregator: how a customer searches flights, how an admin watches the providers and starts an ingestion, how the team reads its metrics, traces and logs in Grafana, and how a developer tries the API in Swagger UI. It describes only what the application does.

- **Version:** manual `v1.4.1`, for the application as released in `v1.4.1` (the same code as `v1.4.0`): `v1.3.0` added the departure date and the prices by day, `v1.4.0` the "Re-price results" panel in Grafana.
- **Readers:** the reviewers of this take-home, and anyone who runs the stack on their own machine.
- **Why it works the way it does:** the [architecture documents](../architecture/README.md) and [SOLUTION.md](../../SOLUTION.md). This manual links to them and does not repeat them.
- **PDF:** [`user-manual.pdf`](user-manual.pdf) is generated from this file, which is the source of truth. To rebuild it after a change, run `node docs/user-manual/tools/build-pdf.cjs` from the repository's root; [tools](tools/README.md) lists what it needs.

## Contents

- [Before you start](#before-you-start)
- [1. Customer: searching flights](#1-customer-searching-flights)
- [2. Admin: provider status and ingestion](#2-admin-provider-status-and-ingestion)
- [3. Monitoring with Grafana](#3-monitoring-with-grafana)
- [4. The API in Swagger UI](#4-the-api-in-swagger-ui)
- [5. Troubleshooting](#5-troubleshooting)
- [Glossary](#glossary)

## Before you start

1. Start the stack with `docker compose up --build`, as the [README](../../README.md#run-the-aggregator) explains. It needs Docker with Compose v2, at least 4 GB of memory for Docker and the free ports the README lists ([Requirements](../../README.md#requirements)).
2. Wait for the first ingestion. The aggregator downloads the three providers when it starts and publishes about a million itineraries, which takes about a minute on a recent machine. Until then a search finds no flights.
3. Open the address you need. Every service listens on your own machine only:

| Service | Address | What it is |
|---|---|---|
| Dashboard | `http://localhost:3000` | The search, and the provider status on `/admin` |
| API | `http://localhost:8080` | The search API, `/health` and Swagger UI on `/swagger-ui.html` |
| Keycloak | `http://localhost:8180` | The token issuer of the admin side, realm `flight-aggregator` |
| Grafana | `http://localhost:3001` | Metrics, traces and logs, with no login |
| Prometheus | `http://localhost:9090` | Its alerts page and query screen |
| Mock providers | `http://localhost:8081` | Alpha, Beta and Gamma |

Every screenshot in this manual comes from a stack running `v1.4.0`. The flights, prices and times in them change with every ingestion, so yours will differ.

## 1. Customer: searching flights

The search page is public: anyone who opens `http://localhost:3000` can search, with no account.

![The search page on arrival: five empty filters, the sort set to Price, and the cheapest flights listed](images/search-home.png)

*The search page as it opens: with no filter, it lists the cheapest flights of the whole inventory.*

### Find flights between two airports

1. Type the departure airport in **From** and the arrival airport in **To**: the airport's three-letter code (`MAD`) or its city's full name (`Madrid`), in any case. As you type, the browser suggests the dataset's airports, each as "MAD — Madrid"; pick one or keep typing.
2. Optionally, type an airline in **Airline**: its two-character code (`IB`) or its full name (`Iberia`), in any case. The browser suggests the dataset's airlines, each as "IB — Iberia". The search then keeps only the trips whose every leg that airline flies.
3. Optionally, type the highest price you would pay in euros in **Max price** (`700`, `149.99` or `149,99`). Flights at exactly that price are included.
4. Optionally, choose the day you travel in **Date** ([Choose the day you travel](#choose-the-day-you-travel)).
5. Press **Search**.

Every filter is optional: leave one empty to search all its values. The search lists only flights that have not departed yet. There is no filter by number of stops.

![The filters filled in with MAD, JFK, IB and 700, and the first Iberia flights from Madrid to New York, cheapest first](images/search-filters.png)

*A search from Madrid (MAD) to New York (JFK) on Iberia (IB) for 700 euros or less.*

The airports and airlines the dataset holds are listed in the README: [Airports in the dataset](../../README.md#airports-in-the-dataset) and [Airlines in the dataset](../../README.md#airlines-in-the-dataset). An airline code that no flight uses is not an error: it finds no flights.

The address bar holds the search (for example `/?origin=MAD&destination=JFK&carrier=IB&maxPrice=700`). Copy it to share or bookmark the search, and use the browser's Back button to return to the previous one.

### Choose the day you travel

Pick the day in **Date** and press **Search**: the list keeps the flights that leave on that day, at the time of their departure airport (a flight that leaves New York at 23:30 on the 21st is a flight of the 21st). The calendar offers today and the next three months: the providers sell flights up to 89 days after today.

Above the results, **Prices by day** shows the cheapest flight of each of seven days around the one you chose, with the same filters. The day you are searching is highlighted; "—" means no flight leaves that day. Press another day to search it instead. Near today, or near the last day on sale, the strip moves so that its seven days stay on sale, so the chosen day is not always in the middle.

![A search from Madrid to New York on Thu 31 Dec: the Date field filled in, the strip "Prices by day" from Mon 28 Dec to Sun 3 Jan with each day's cheapest price and Thu 31 Dec highlighted, and the flights of that day](images/search-date.png)

*A search for one day, with the cheapest price of the days around it.*

A day before today, or more than three months ahead, is not searched: the field says why.

![The Date field outlined in red, with the message "We can only show flights from today to 3 months ahead" under it](images/search-date-error.png)

*A day past the last day on sale.*

The address bar holds the day too (`&departureDate=2026-12-31`).

### Read a result card

Each card reads like a boarding pass:

- **The route:** the departure time and airport on the left, the arrival time and airport on the right, and a dot on the line for each stop. "+1 day" after the arrival time means the trip lands the next day, local time ("+2 days" two days later).
- **The details:** the departure date, the total duration, and "Direct" or the stops, each with its airport and how long you wait there ("1 stop: LHR, 1h 10m").
- **The flights:** each leg's airline and flight number ("Iberia IB 1213"), and "Multiple airlines" when more than one airline flies the trip.
- **The price,** on the right, in euros, with how recently it was quoted ("Updated 4 min ago").

Every time is the local time at its own airport, as on a boarding pass, whatever your computer's time zone.

### Find the cheapest, the earliest or the shortest flight

Under **Sort by**, choose:

- **Price** (the default): the cheapest first.
- **Departure:** the earliest departure first.
- **Duration:** the shortest trip first, stops included.

To find the cheapest direct flight, search your route sorted by **Price** and look for the first card whose details line says "Direct"; if none is on the page, press **Load more**.

![The same search sorted by Departure: the earliest Iberia flights from Madrid to New York first](images/search-sorted-by-departure.png)

*The same search sorted by **Departure**. The sort is part of the address too.*

### See more results

The page shows 20 flights at a time, and "Showing N flights" above the list counts the flights shown. When more flights match, **Load more** appears below the last card. Press it to add up to 20 more; the focus moves to the first new card.

![The bottom of the list: the last cards of the first page and the Load more button](images/search-load-more.png)

*"Load more" adds the next page under the flights already shown.*

### When the search cannot run

- **A value the search cannot use** is shown under its field, and no search is sent. For example, a partial city name ("Madri") asks for "Enter a 3-letter airport code, like MAD". Correct the field and press **Search** again.
- **No flight matches:** the page says "No flights match these filters. Remove a filter or raise the maximum price."

![The From field with the text MADRI, outlined in red, and the message "Enter a 3-letter airport code, like MAD" under it](images/search-field-error.png)

*A From value that is neither an airport code nor a full city name.*

![The message "No flights match these filters. Remove a filter or raise the maximum price." under the filters](images/search-no-flights.png)

*No flight from Madrid to New York costs 1 euro or less.*

### Open a flight and check its price

Click a card to open it. The card then shows each leg, and asks the providers for the current price of every leg. This live check is the re-price.

The example below is a trip from Edinburgh (EDI) to Bogota (BOG) with two stops. The summary names each stop and its layover: 22 hours 20 minutes in London (LHR) and 1 hour 35 minutes in Madrid (MAD). The trip lands the next day, local time, so the arrival shows "+1 day". The opened card lists the three legs, each with its flight, its airports and its local times; a leg that lands on a later day than it took off shows "+1 day" too.

![An opened card from Edinburgh to Bogota: two stops in London and Madrid with their layovers, the three legs with their flights and local times, "+1 day" on the arrival, and the re-price's answer "Price changed: was €804.85, now €877.28" with a Select button](images/itinerary-with-stops.png)

*An itinerary with two stops, opened: the summary gives the layovers, the list below gives each leg.*

While the price is checked, the card says "Checking the price…". Then it shows one of these answers:

| The card says | What it means |
|---|---|
| "Price confirmed: €389.78" | The providers confirm the price the card showed. |
| "Price changed: was €368.32, now €374.16" | The price has changed since the search. The card's price on the right shows the new one. |
| "We couldn't confirm this flight. This is the best alternative we found." | The chosen flight could not be confirmed, so the search offers another itinerary on the same route, leaving the same day. Its legs appear under "Alternative legs", with a date before the time of any leg that leaves on another day than the chosen flight (a connection after midnight, for example). If no other flight that day can be confirmed, you get the next answer instead. |
| "We can't confirm the price right now. Please try again in a few minutes." | Neither this flight nor another flight of its route leaving the same day could be confirmed: the providers did not confirm them, or no other flight leaves that day. |
| "This flight is no longer available. Search again for current flights." | The flight is no longer on sale. |

![An opened card with "Price confirmed: €389.78" and a Select button](images/reprice-confirmed.png)

*A confirmed price.*

![An opened card with "Price changed: was €368.32, now €374.16"; the price on the right shows €374.16](images/reprice-price-changed.png)

*A changed price: the card's price shows the new amount.*

![An opened card from Madrid to London, leaving Fri 18 Dec at 07:55 with two stops, whose price could not be confirmed: the notice "We couldn't confirm this flight. This is the best alternative we found.", the alternative's direct leg under "Alternative legs", Iberia IB 1227 leaving Madrid the same day at 16:20, and "Price confirmed: €159.72" with a Select button](images/reprice-alternative.png)

*An alternative: one provider was made to fail on purpose. The alternative leaves the same day as the chosen flight, so its leg shows no date, and the card's own price stays as it was.*

![An opened card with the message "We can't confirm the price right now. Please try again in a few minutes."](images/reprice-unavailable.png)

*No provider answered: here the three providers were stopped on purpose.*

A confirmed, changed or alternative price comes with a **Select** button. Booking is not part of this demo, so **Select** goes no further and says "Booking is not part of this demo."

![An opened card after pressing Select: "Booking is not part of this demo." under the price](images/itinerary-select.png)

*Select ends the demo's flow.*

Each opening checks the price again: close the card and open it later to see the price at that moment.

### When the results change while you browse

The aggregator downloads the providers again every 30 minutes, and an admin can start a download at any time. A search from an airport whose flights are more than 10 minutes old also asks for that airport's flights again, in the background, without waiting for them. When you press **Load more** after new flights have been published, the page adds the next flights of the new inventory, without repeating the ones already shown, and says "Results updated." with a **Reload** button.

![The "Results updated." notice with a Reload button above the list of flights](images/search-results-updated.png)

*New flights were published between the first page and "Load more".*

The flights already on the page stay as they were. Press **Reload** to read the search again from its first page, with the current flights and prices.

### Search on a phone

The page works on a phone's width: the filters stack one above the other, and each card puts its price under the flight.

![The search on a phone: the five filters stacked, the Search button full width, and the first card](images/search-phone.png)

*The search at 390 pixels wide.*

![An opened card on a phone: the Edinburgh to Bogota trip with two stops, the price under the flights, the three legs and "Price confirmed: €796.30" with a Select button](images/itinerary-phone.png)

*An opened card on a phone.*

### How many searches you can make

Each client address, in practice your connection, may make 60 searches and 10 price checks a minute. The prices by day have a count of their own, also 60 a minute: past it, the strip simply does not show, and the search still works. Past the search's limit, the page tells you how long to wait:

- "Too many searches from your connection. Try again in N seconds."
- "Too many price checks from your connection. Try again in N seconds."

![The message "Too many searches from your connection. Try again in 59 seconds." under the filters](images/search-rate-limit.png)

*The search's limit: wait the seconds it gives, then press Search again.*

During the wait the page offers no "Try again" and no "Load more". When the wait is over, press **Search** again, or **Load more** if the limit stopped a next page: the pages already loaded stay. Any other failure says "Flights could not be loaded. Search again in a moment." with a **Try again** button.

## 2. Admin: provider status and ingestion

The admin screen shows how the last ingestion went and lets you start a new one. It needs an account with the admin role.

### Sign in

1. Open `http://localhost:3000/admin`. The page says "Signing in…" and sends you to Keycloak's sign-in page.
2. Enter the demo admin's username, `admin`, and the password the README gives in [Admin access](../../README.md#admin-access).
3. Press **Sign In**. Keycloak sends you back to the provider status.

![Keycloak's "Sign in to your account" page for the flight-aggregator realm, with the username admin typed in](images/admin-sign-in.png)

*Keycloak's sign-in page.*

While your Keycloak session lasts, reloading the page or opening it again does not ask for the password. **Sign out**, at the bottom of the screen, ends the Keycloak session too and shows the sign-in page again.

### Read the provider status

![The Provider status screen: "Run ingestion now", Generation 248, Published 2 min ago, Next ingestion in 29 min, and a table of the three providers, all Up with their circuit breakers Closed](images/admin-provider-status.png)

*Every provider healthy after the last run.*

The line under the button describes the published inventory:

- **Generation N:** the number of the published inventory. Each publication adds one: an ingestion, or a search's background refresh of one airport's flights (see [When the results change while you browse](#when-the-results-change-while-you-browse)).
- **Published 2 min ago:** when the last ingestion published the inventory. A background refresh moves the generation on but not this time.
- **Next ingestion in 29 min:** when the next scheduled run is due ("Next ingestion due" once its time has come). The aggregator runs one every 30 minutes.

Before the first run ends, the screen says "No ingestion has run yet.", or "First ingestion in progress." while it runs.

The **Providers** table has one row per provider, Alpha, Beta and Gamma:

| Column | What it shows |
|---|---|
| Provider | The provider's name. |
| Health | "Up", "Degraded" or "Down" (below). |
| Circuit breaker | "Closed": calls go through. "Open": recent calls failed, so calls are refused for 60 seconds. "Half-open": a few trial calls test the provider again; the breaker turns half-open at the first call to the provider after those 60 seconds, not by itself. |
| Last successful ingestion | How long ago its newest stored price was quoted, or "Never". |
| Legs | How many of its flight legs the inventory uses. "Kept from the last good ingestion" means its last download failed, so the inventory keeps its legs from an earlier run. |
| Discarded records | How many of its records the last run rejected, then each reason with its count ("Unknown airport: 5"). |

A provider's health reads:

- **Up:** its last download succeeded and its circuit breaker is closed.
- **Degraded:** its circuit breaker is half-open, testing the provider again.
- **Down:** its last download failed and its legs are kept from an earlier run, or its circuit breaker is open.

The screen reads the status again every 10 seconds while its tab is visible, so it shows a run start and end without a reload.

![The Providers table with Alpha and Beta Down with their circuit breakers Open, and Gamma Degraded with its breaker Half-open](images/admin-provider-degraded.png)

*The providers just after an outage: Gamma's breaker is half-open, testing it again; Alpha's and Beta's are still open.*

![The Providers table with all three providers Down, their breakers Open, and "Kept from the last good ingestion" under each Legs count](images/admin-providers-kept.png)

*A run while the providers were unreachable: the inventory keeps each provider's legs from the last good run.*

### Start an ingestion now

1. Press **Run ingestion now**. The screen says "Ingestion started." and the status line shows "Ingestion in progress" instead of the next ingestion's time.
2. Wait about a minute (more on a slower machine). When the run ends, the generation goes up by one, "Published" says "just now", and the table shows the new run's figures.

![The status screen just after pressing Run ingestion now: "Ingestion started." beside the button and "Ingestion in progress" in the status line](images/admin-ingestion-in-progress.png)

*A run on demand in progress.*

Only one run goes on at a time. If you press the button while a run is going on, scheduled or on demand, the screen says "An ingestion is already running." Wait for that run to end.

![The status screen with "An ingestion is already running." beside the button](images/admin-ingestion-already-running.png)

*A second press while a run is going on.*

Customers keep searching the previous inventory until the run publishes, and a run that fails leaves it in place. How a run works and what each failure does: [Ingestion](../architecture/ingestion.md).

### Messages on the admin screen

| The screen says | What to do |
|---|---|
| "Provider status could not be loaded. Retrying every 10 seconds." | Nothing: the screen tries again by itself. If it persists, check that the aggregator is running (`docker compose ps`). |
| "This account does not have the admin role." | Sign out and sign in with an account that has it. In the demo, `admin` has it. |
| "The API refused your session. Sign out and try again." | Press **Sign out** and sign in again. |
| "Sign-in failed. Reload the page to try again." | Reload the page. If the dashboard's sign-in settings (`/config.json`) could not be read, the browser's console says so. |
| "The ingestion could not be started. Try again in a moment." | Press **Run ingestion now** again a little later. |

To call the admin endpoints from a script instead, with a token, follow the README's [Admin access](../../README.md#admin-access).

## 3. Monitoring with Grafana

Grafana shows the aggregator's metrics, traces and logs to the whole team. Open `http://localhost:3001`: no sign-in is needed, and everyone is a viewer who can look and explore but not save changes. Grafana still shows a **Sign in** link at the top right; ignore it. Its parts are described in [Observability](../architecture/observability.md).

### Read the dashboard

Open **Dashboards → Flight aggregator**, or go straight to `http://localhost:3001/d/flight-aggregator`. Its eleven panels show:

| Panel | Shows |
|---|---|
| Provider calls | Calls per second to each provider, by outcome |
| Circuit breakers | Each provider's circuit breaker state, coloured |
| Data freshness | The age of each provider's newest data, red from 90 minutes |
| Ingestion | Runs in the last hour by outcome, run duration, failed runs in a row |
| Cache hit ratio | The share of searches answered from the cache in the last hour |
| Discarded records | Records rejected in the last hour, by provider and reason |
| Partitions | How many days ahead the inventory's storage is ready, and rows outside them |
| HTTP requests | Searches and re-prices per second by outcome, with their latency |
| Re-price results | Price checks per second by answer. `NO_TRIP_THAT_DAY` (orange): the chosen flight could not be confirmed and no other flight of its route leaves that day; when it is the only flight that day, a provider failure shows here too. `NONE_CONFIRMED` (red): other flights that day were tried and none could be confirmed, as when providers are down |
| Alerts | Every alert rule and its state |
| Logs | The aggregator's log lines, newest first |

![The Flight aggregator dashboard in Grafana: Provider calls, Circuit breakers, Data freshness and Ingestion panels](images/grafana-dashboard.png)

*The top of the dashboard. Scroll down for the other seven panels.*

To look at one panel on its own, hover over its title, open the panel's menu and choose **View**, or press `v` while the pointer is over the panel. **Back to dashboard** returns to all eleven.

![The Ingestion panel on its own: runs by outcome, run duration and failed runs in a row over the last three hours](images/grafana-panel-ingestion.png)

*The Ingestion panel, viewed alone, with its display options beside it.*

![The Re-price results panel on its own over the last hour: price checks per second stacked by answer, mostly NONE_CONFIRMED in red while one provider was failing on purpose, with PRICE_CHANGED in blue and CONFIRMED in green; the legend lists the six answers](images/grafana-panel-reprice-results.png)

*The Re-price results panel during the manual's screenshots, when one provider was made to fail: the red `NONE_CONFIRMED` is what a provider outage looks like there.*

The time picker at the top right sets the period every panel shows. The alert rules are explained in [Observability, alert rules](../architecture/observability.md#alert-rules); Prometheus's own alerts page is `http://localhost:9090/alerts`.

### Follow an ingestion run from its log line to its trace

1. Start a run: the one at startup, "Run ingestion now" on the dashboard's admin screen, or `POST /api/admin/ingestions` with a token. A run takes about a minute, more on a loaded host.
2. Open Grafana's Explore (`http://localhost:3001/explore`), choose the **Loki** data source, and run `{service_name="flight-aggregator"} |= "Ingestion run ended"`.
3. Click the run's line to open its details, then **View trace**, under **Links** beside **TraceID**: the trace opens beside the logs, with the run (`ingestion.run`) and one request per provider page to Alpha, Beta and Gamma.

The way back works too: **Related logs** on a trace, or on any of its spans, opens that trace's log lines.

![Grafana Explore on Loki: an "Ingestion run ended" line with each provider's figures, opened to show its Links section with TraceID and View trace](images/grafana-log-line.png)

*A run's last log line, opened: it gives each provider's figures, and **View trace** links the run's trace.*

![Grafana Explore split in two: the log lines on the left and the run's trace on the right, with the ingestion.run span and the provider requests under it](images/grafana-log-to-trace.png)

*The run's trace beside its logs.*

More LogQL examples are in [Observability, logs](../architecture/observability.md#logs).

## 4. The API in Swagger UI

Swagger UI lists every endpoint of the API and lets you call them from the browser. Open `http://localhost:8080/swagger-ui.html`. The contract it reads is committed as [`openapi.json`](../architecture/openapi.json), and [Search API](../architecture/search-api.md) explains each endpoint.

![Swagger UI: Flight aggregator API 1.0.0, the Authorize button, and the endpoints grouped under admin-controller, search-controller, price-calendar-controller and reprice-controller](images/swagger-overview.png)

*The five endpoints: three public (search, the price calendar and re-price) and two for admins, marked with a lock.*

### Try a search

1. Open **GET /api/itineraries** and press **Try it out**.
2. Fill in the parameters you need, such as `origin` `MAD`, `destination` `JFK` and `limit` `2`. All are optional.
3. Press **Execute**. Swagger UI shows the equivalent `curl` command, the request URL and the response: the itineraries, each with its legs and price, and `nextCursor`.

![The search tried in Swagger UI: origin MAD, destination JFK and limit 2 filled in, then the curl command, the request URL and a 200 response with the itineraries](images/swagger-search-tried.png)

*A search tried from Swagger UI.*

To read the next page, copy `nextCursor` from the response into `cursor` and press **Execute** again. Re-price works the same way: copy an itinerary's `id` into **POST /api/itineraries/{id}/reprice**. The same limits apply as on the dashboard: 60 searches, 10 re-prices and 60 price calendars a minute per address.

### Call an admin endpoint

The admin endpoints answer `401` without a token.

1. Get a token as in step 2 of the README's [Admin access](../../README.md#admin-access). It lasts 5 minutes.
2. Press **Authorize**, paste the token alone (without `Bearer`) into the `bearer` scheme's **Value** field, press **Authorize** in the dialog and close it: Swagger UI then sends it with the admin operations until the page is reloaded.
3. Try **GET /api/admin/status** or **POST /api/admin/ingestions**.

![Swagger UI's Available authorizations dialog with an empty Value field for the bearer scheme](images/swagger-authorize.png)

*The Authorize dialog, where the token goes.*

## 5. Troubleshooting

### The search shows no flights right after the start

The first ingestion has not published yet. It runs when the aggregator starts and takes about a minute, more on a slower machine. Wait, then search again. If the admin screen still says "No ingestion has run yet." a few minutes after the start, the first run may have failed: follow step 3 of [On an older or slower machine](../../README.md#on-an-older-or-slower-machine). If it shows every provider Down instead, the first run reached no provider and published nothing: check that `mock-gds` is running (`docker compose ps`), then press **Run ingestion now**.

### "Results updated." appears

New flights were published while you were browsing, by an ingestion or a background refresh (see [When the results change while you browse](#when-the-results-change-while-you-browse)). Press **Reload** to read the search again with the current flights and prices.

### "Too many searches" or "Too many price checks" (429)

Your connection has made more than 60 searches or 10 price checks in the current minute. Wait the seconds the message gives, then search again. Every client on one address shares the count. The limits are the aggregator's `rate-limit.actions.*` settings ([Run the aggregator](../../README.md#run-the-aggregator)).

### "We can't confirm the price right now" (503 with Retry-After)

Neither the flight nor another flight of its route leaving the same day could be confirmed. The API answers `503` with a `Retry-After` header that says, in seconds, when to ask again (60). Open the card again after that, or choose another day if the route has few flights.

If it keeps happening, Grafana's **Re-price results** panel ([Read the dashboard](#read-the-dashboard)) tells the two causes apart. `NONE_CONFIRMED` means other flights that day were tried and none was confirmed; `NO_TRIP_THAT_DAY` that the route has no other flight that day (a lone flight failed by a provider outage counts here too). In either case an admin checks the provider status: the providers may be down. The card says the same when the dashboard cannot reach the API.

A search answers `503` with `Retry-After` too when the database cannot read the flights in time. The dashboard then says "Flights could not be loaded. Search again in a moment." with a **Try again** button; a client of the API waits the `Retry-After` seconds before asking again.

### A provider shows Degraded or Down

- **Degraded** (circuit breaker "Half-open"): the provider failed recently and is being tested again. It returns to "Up" when the trial calls succeed.
- **Down** with the breaker "Open": recent calls failed. The breaker refuses calls for 60 seconds; the screen shows "Open" until the next call to the provider (a run or a price check) after that, which tests it again.

  ![The Providers table with all three providers Down and their circuit breakers Open, their legs not marked as kept](images/admin-breakers-open.png)

  *Every breaker open after failed price checks, before any run has kept the legs.*
- **Down** with "Kept from the last good ingestion": the last run could not download that provider, so the inventory keeps its legs from an earlier run. Customers still find its flights, at the older prices.

To check that a provider is back, wait a minute and press **Run ingestion now**: a successful run turns it "Up" and its breaker "Closed". The aggregator's own health, `http://localhost:8080/health`, reads `DEGRADED`, still with status `200`, while any provider is not up; the search keeps working.

### The stack is slow or does not start on an older machine

The README covers this: [Minimum hardware](../../README.md#minimum-hardware) and [On an older or slower machine](../../README.md#on-an-older-or-slower-machine). In short: give Docker at least 4 GB of memory, expect a slow first start, and start an ingestion by hand if the first one failed.

## Glossary

- **Itinerary:** a trip from one airport to another, made of one or more legs. Each result card is one itinerary.
- **Leg:** one flight, from take-off to landing, with its airline and flight number.
- **Layover:** the wait at an airport between two legs; a stop.
- **Re-price:** the live price check made when you open a card. It asks the providers to confirm the price of every leg.
- **Ingestion:** a run that downloads every provider's flights, checks and combines them into itineraries, and publishes them as a new generation. It runs at startup, every 30 minutes, and on demand.
- **Generation:** the number of the published inventory; each publication, an ingestion or a background refresh of one airport's flights, adds one.
- **Provider (GDS):** a source of flights. A GDS (global distribution system) sells airline seats to travel sites. The demo has three mock providers, Alpha (JSON), Beta (XML) and Gamma (CSV).
- **Circuit breaker:** a guard in front of each provider. After repeated failures it opens and refuses calls for 60 seconds, so a failing provider does not slow everything down; then it half-opens to test the provider, and closes again when the provider answers.
