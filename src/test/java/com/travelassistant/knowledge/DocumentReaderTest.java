package com.travelassistant.knowledge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.shared.ApiException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/** Document formats and size (BR4.1 to BR4.3): what is accepted and how a refusal is named. */
class DocumentReaderTest {

  private static final long LIMIT = 1_048_576L;

  @Test
  void acceptsTxtAndMdInAnyLetterCase() {
    assertThat(DocumentReader.read(file("Paris.TXT", "Museums."), LIMIT)).isEqualTo("Museums.");
    assertThat(DocumentReader.read(file("guide.md", "# Paris"), LIMIT)).isEqualTo("# Paris");
  }

  @Test
  void refusesAnyOtherExtensionAndNamesTheFileField() {
    assertRefused(() -> DocumentReader.read(file("guide.pdf", "text"), LIMIT), "file");
  }

  @Test
  void refusesAFileWithNoName() {
    assertRefused(
        () ->
            DocumentReader.read(
                new MockMultipartFile("file", null, "text/plain", bytes("text")), LIMIT),
        "file");
  }

  @Test
  void refusesBytesThatAreNotUtf8Text() {
    byte[] notUtf8 = {(byte) 0xC3, (byte) 0x28, (byte) 0xFF};
    assertRefused(
        () ->
            DocumentReader.read(
                new MockMultipartFile("file", "a.txt", "text/plain", notUtf8), LIMIT),
        "file");
  }

  @Test
  void refusesAnEmptyFile() {
    assertRefused(() -> DocumentReader.read(file("empty.txt", ""), LIMIT), "file");
  }

  @Test
  void refusesAFileWithOnlyWhitespace() {
    assertRefused(() -> DocumentReader.read(file("blank.txt", "  \n\t "), LIMIT), "file");
  }

  @Test
  void refusesAFileLargerThanTheLimit() {
    assertRefused(() -> DocumentReader.read(file("big.txt", "abcdef"), 5), "file");
  }

  @Test
  void removesAByteOrderMarkFromTheStart() {
    assertThat(DocumentReader.read(file("bom.txt", "\uFEFFParis"), LIMIT)).isEqualTo("Paris");
  }

  @Test
  void refusesABomOnlyFileWith400ValidationFailed() {
    assertRefused(() -> DocumentReader.read(file("bom.txt", "\uFEFF"), LIMIT), "file");
    byte[] bomBytes = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    assertRefused(
        () ->
            DocumentReader.read(
                new MockMultipartFile("file", "bom.txt", "text/plain", bomBytes), LIMIT),
        "file");
  }

  @Test
  void refusesABomPlusWhitespaceFileWith400ValidationFailed() {
    assertRefused(() -> DocumentReader.read(file("bomspace.txt", "\uFEFF  \n\t"), LIMIT), "file");
  }

  private static void assertRefused(Runnable read, String field) {
    assertThatThrownBy(read::run)
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              assertThat(refusal.getCode()).isEqualTo("VALIDATION_FAILED");
              assertThat(refusal.getField()).isEqualTo(field);
              assertThat(refusal.getStatus().value()).isEqualTo(400);
            });
  }

  private static MockMultipartFile file(String name, String content) {
    return new MockMultipartFile("file", name, "text/plain", bytes(content));
  }

  private static byte[] bytes(String content) {
    return content.getBytes(StandardCharsets.UTF_8);
  }
}
