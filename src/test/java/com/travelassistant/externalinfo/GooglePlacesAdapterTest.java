package com.travelassistant.externalinfo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.travelassistant.TestSecrets;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The Google Places adapter: locate, nearby search, mapping, and the stable failure codes. */
class GooglePlacesAdapterTest {

  private static final String KEY = TestSecrets.get("test.credentials.google-places-api-key");
  private static final JsonMapper MAPPER = JsonMapper.builder().build();
  private static final Duration TIMEOUT = Duration.ofSeconds(3);
  private static final String TEXT_SEARCH = "/v1/places:searchText";
  private static final String NEARBY = "/v1/places:searchNearby";
  private static final String LOCATED =
      "{\"places\":[{\"location\":{\"latitude\":48.8566,\"longitude\":2.3522}}]}";
  private static final String ATTRACTIONS =
      """
      {"places":[
        {"displayName":{"text":"Louvre Museum","languageCode":"en"},"formattedAddress":"Rue de Rivoli, Paris"},
        {"displayName":{"text":"Eiffel Tower","languageCode":"en"},"formattedAddress":"Champ de Mars, Paris"},
        {"formattedAddress":"No name, so skipped"}
      ]}
      """;

  private final Logger transportLog = (Logger) LoggerFactory.getLogger(ExternalHttpTransport.class);
  private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
  private ExternalStub stub;
  private GooglePlacesAdapter adapter;

  @BeforeEach
  void startStub() throws IOException {
    stub = new ExternalStub();
    adapter =
        new GooglePlacesAdapter(
            stub.baseUrl("/v1"), KEY, TIMEOUT, 25_000, 10, MAPPER, new ExternalHttpTransport());
    appender.start();
    transportLog.addAppender(appender);
  }

  @AfterEach
  void stopStub() {
    transportLog.detachAppender(appender);
    stub.close();
  }

  @Test
  void theDestinationIsLocatedWithTextSearchUsingTheKeyHeaderAndTheLocationMask() throws Exception {
    stub.answer(TEXT_SEARCH, 200, LOCATED);
    stub.answer(NEARBY, 200, ATTRACTIONS);

    adapter.nearby("Paris");

    ExternalStub.Recorded locate = stub.lastFor(TEXT_SEARCH);
    assertThat(locate.method()).isEqualTo("POST");
    assertThat(locate.header("X-Goog-Api-Key")).isEqualTo(KEY);
    assertThat(locate.header("X-Goog-FieldMask")).isEqualTo("places.location");
    JsonNode body = MAPPER.readTree(locate.body());
    assertThat(body.path("textQuery").asString()).isEqualTo("Paris");
    assertThat(body.path("pageSize").asInt()).isEqualTo(1);
  }

  @Test
  void theNearbySearchAsksForTouristAttractionsInTheRadiusWithTheNameMask() throws Exception {
    stub.answer(TEXT_SEARCH, 200, LOCATED);
    stub.answer(NEARBY, 200, ATTRACTIONS);

    adapter.nearby("Paris");

    ExternalStub.Recorded nearby = stub.lastFor(NEARBY);
    assertThat(nearby.header("X-Goog-Api-Key")).isEqualTo(KEY);
    assertThat(nearby.header("X-Goog-FieldMask"))
        .isEqualTo("places.displayName,places.formattedAddress");
    JsonNode body = MAPPER.readTree(nearby.body());
    assertThat(body.path("includedTypes").path(0).asString()).isEqualTo("tourist_attraction");
    assertThat(body.path("maxResultCount").asInt()).isEqualTo(10);
    JsonNode circle = body.path("locationRestriction").path("circle");
    assertThat(circle.path("center").path("latitude").asDouble()).isEqualTo(48.8566);
    assertThat(circle.path("center").path("longitude").asDouble()).isEqualTo(2.3522);
    assertThat(circle.path("radius").asDouble()).isEqualTo(25_000.0);
  }

  @Test
  void namedPlacesAreMappedAndUnnamedOnesSkipped() {
    stub.answer(TEXT_SEARCH, 200, LOCATED);
    stub.answer(NEARBY, 200, ATTRACTIONS);

    List<Attraction> found = adapter.nearby("Paris");

    assertThat(found)
        .containsExactly(
            new Attraction("Louvre Museum", "Rue de Rivoli, Paris"),
            new Attraction("Eiffel Tower", "Champ de Mars, Paris"));
  }

  @Test
  void aReplyWithNoPlacesIsAnEmptyListNotAFailure() {
    stub.answer(TEXT_SEARCH, 200, LOCATED);
    stub.answer(NEARBY, 200, "{}");

    assertThat(adapter.nearby("Paris")).isEmpty();
  }

  @Test
  void aDestinationWithNoLocationIsNotLocated() {
    stub.answer(TEXT_SEARCH, 200, "{}");

    assertThatThrownBy(() -> adapter.nearby("Nowhere"))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure -> assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.NOT_LOCATED));
  }

  @Test
  void aServerErrorOnTheSearchIsUnavailableAndTheKeyStaysOutOfTheLog() {
    stub.answer(TEXT_SEARCH, 200, LOCATED);
    stub.answer(NEARBY, 500, "{}");

    assertThatThrownBy(() -> adapter.nearby("Paris"))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure ->
                assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE));
    List<String> lines = appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    assertThat(lines).isNotEmpty().allSatisfy(line -> assertThat(line).doesNotContain(KEY));
  }

  @Test
  void aSlowLocateIsATimeout() {
    stub.answerAfter(TEXT_SEARCH, Duration.ofSeconds(2), LOCATED);
    GooglePlacesAdapter quick =
        new GooglePlacesAdapter(
            stub.baseUrl("/v1"),
            KEY,
            Duration.ofMillis(300),
            25_000,
            10,
            MAPPER,
            new ExternalHttpTransport());

    assertThatThrownBy(() -> quick.nearby("Paris"))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure ->
                assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.EXTERNAL_TIMEOUT));
  }

  @Test
  void aNearbyReplyThatIsNotJsonIsUnavailable() {
    stub.answer(TEXT_SEARCH, 200, LOCATED);
    stub.answer(NEARBY, 200, "<html>not json</html>");

    assertThatThrownBy(() -> adapter.nearby("Paris"))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure ->
                assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE));
  }
}
