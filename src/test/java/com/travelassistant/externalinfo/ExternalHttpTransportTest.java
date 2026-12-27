package com.travelassistant.externalinfo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.travelassistant.TestSecrets;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/** The shared HTTP transport: stable codes for each failure, and a log line with no key or URL. */
class ExternalHttpTransportTest {

  private static final String SOURCE = "Test source";
  private static final Duration TIMEOUT = Duration.ofSeconds(3);
  private static final String KEY = TestSecrets.get("test.credentials.openweather-api-key");

  private final ExternalHttpTransport transport = new ExternalHttpTransport();
  private final Logger transportLog = (Logger) LoggerFactory.getLogger(ExternalHttpTransport.class);
  private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
  private ExternalStub stub;

  @BeforeEach
  void startStub() throws IOException {
    stub = new ExternalStub();
    appender.start();
    transportLog.addAppender(appender);
  }

  @AfterEach
  void stopStub() {
    transportLog.detachAppender(appender);
    stub.close();
  }

  @Test
  void aSuccessfulAnswerReturnsItsBody() {
    stub.answer("/ok", 200, "{\"ok\":true}");

    String body = transport.get(SOURCE, "check", uri("/ok"), Map.of(), TIMEOUT);

    assertThat(body).isEqualTo("{\"ok\":true}");
  }

  @Test
  void aRateLimitAndAServerErrorAreUnavailable() {
    stub.answer("/limited", 429, "{}");
    stub.answer("/broken", 503, "{}");

    assertThatThrownBy(() -> transport.get(SOURCE, "check", uri("/limited"), Map.of(), TIMEOUT))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure ->
                assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE));
    assertThatThrownBy(() -> transport.get(SOURCE, "check", uri("/broken"), Map.of(), TIMEOUT))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure ->
                assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE));
    assertThat(ExternalHttpTransport.codeForStatus(500))
        .isEqualTo(ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE);
  }

  @Test
  void otherClientErrorsAreRejectedWithTheStatusAndNoPayload() {
    stub.answer("/refused", 401, "{\"secret\":\"echoed\"}");

    assertThatThrownBy(() -> transport.get(SOURCE, "check", uri("/refused"), Map.of(), TIMEOUT))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure -> {
              assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.EXTERNAL_REJECTED);
              assertThat(failure.getMessage()).contains("HTTP 401").doesNotContain("echoed");
            });
  }

  @Test
  void aSlowAnswerIsATimeout() {
    stub.answerAfter("/slow", Duration.ofSeconds(2), "{}");

    assertThatThrownBy(
            () -> transport.get(SOURCE, "check", uri("/slow"), Map.of(), Duration.ofMillis(300)))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure ->
                assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.EXTERNAL_TIMEOUT));
  }

  @Test
  void anUnreachableSourceIsUnavailable() throws IOException {
    URI closed = uri("/nothing-listens-here");
    stub.close();

    assertThatThrownBy(() -> transport.get(SOURCE, "check", closed, Map.of(), TIMEOUT))
        .isInstanceOfSatisfying(
            ExternalInfoException.class,
            failure ->
                assertThat(failure.code()).isEqualTo(ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE));
  }

  @Test
  void theLogNeverCarriesTheRequestUrlOrItsKey() {
    stub.answer("/logged", 401, "{}");
    URI withKey = URI.create(stub.baseUrl("") + "/logged?appid=" + KEY);

    assertThatThrownBy(() -> transport.get(SOURCE, "check", withKey, Map.of(), TIMEOUT))
        .isInstanceOf(ExternalInfoException.class);

    List<String> lines = appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    assertThat(lines).isNotEmpty().allSatisfy(line -> assertThat(line).doesNotContain(KEY));
    assertThat(lines).allSatisfy(line -> assertThat(line).doesNotContain("/logged"));
  }

  private URI uri(String path) {
    return URI.create(stub.baseUrl("") + path);
  }
}
