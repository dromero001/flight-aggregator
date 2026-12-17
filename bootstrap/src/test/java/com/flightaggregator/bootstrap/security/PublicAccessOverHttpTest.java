package com.flightaggregator.bootstrap.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.flightaggregator.bootstrap.AggregatorTest;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;

/**
 * The public paths on a real server, where an error goes through the servlet container's error
 * page, and where a client follows redirects as a browser does (Swagger UI's page is a redirect
 * from springdoc): MockMvc makes neither round trip, so {@code SecurityTest} cannot see them. The
 * key endpoint names a port where nothing listens, so the application runs as with Keycloak down.
 */
@AggregatorTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
    properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:1/certs")
@AutoConfigureTestRestTemplate
class PublicAccessOverHttpTest {

  @Autowired private TestRestTemplate http;

  /** The search is public (§6.6): answered without a token, from the inventory as it stands. */
  @Test
  void anAnonymousSearchIsAnswered() {
    assertThat(http.getForEntity("/api/itineraries", String.class).getStatusCode())
        .isEqualTo(HttpStatus.OK);
  }

  /**
   * The price calendar is public like the search it sits beside (session 11, Q6): seven days
   * answered without a token, with no price on a day the inventory has nothing for.
   */
  @Test
  void anAnonymousCalendarIsAnswered() {
    ResponseEntity<String> week =
        http.getForEntity("/api/itineraries/calendar?firstDate=2020-01-01", String.class);

    assertThat(week.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(JsonPath.<List<String>>read(week.getBody(), "$[*].date")).hasSize(7);
    assertThat(JsonPath.<List<Object>>read(week.getBody(), "$[*].lowestPrice")).isEmpty();
  }

  /** Swagger UI (plan 5's extra E2) opens without a token, to browse and try the API. */
  @Test
  void swaggerUiAnswersAnAnonymousClient() {
    ResponseEntity<String> page = http.getForEntity("/swagger-ui.html", String.class);

    assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(page.getBody()).contains("<title>Swagger UI</title>");
  }

  /** The page reads its configuration, which names the contract, before the contract itself. */
  @Test
  void swaggerUiConfigurationAnswersAnAnonymousClient() {
    ResponseEntity<String> config = http.getForEntity("/v3/api-docs/swagger-config", String.class);

    assertThat(config.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(config.getBody()).contains("\"url\":\"/v3/api-docs\"");
  }

  /**
   * Opening Swagger UI opens nothing else: the admin side and the contract's other forms still ask
   * for a token, so the UI's admin operations answer 401 without one.
   */
  @ParameterizedTest
  @ValueSource(strings = {"/api/admin/status", "/v3/api-docs.yaml"})
  void swaggerUiOpensNothingElse(String path) {
    assertThat(http.getForEntity(path, String.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  /** Swagger UI is opened to GET alone: any other method on its paths still asks for a token. */
  @Test
  void swaggerUiIsOpenToGetAlone() {
    assertThat(
            http.postForEntity("/v3/api-docs/swagger-config", null, String.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  /** Permitting the error page must not open the admin side. */
  @Test
  void anAnonymousAdminCallIsStillAskedForAToken() {
    assertThat(http.getForEntity("/api/admin/ingestions", String.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
  }
}
