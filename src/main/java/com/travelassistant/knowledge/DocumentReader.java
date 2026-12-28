package com.travelassistant.knowledge;

import com.travelassistant.shared.ApiException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

/**
 * Reads an uploaded document as text (BR4.1, BR4.2). Accepted: a {@code .txt} or {@code .md} file
 * whose bytes are UTF-8 text, at most the configured size, and not blank. Anything else is refused
 * with 400 VALIDATION_FAILED naming the file field.
 */
public final class DocumentReader {

  /** The accepted extensions, named in the refusal so the administrator can see them. */
  static final String ACCEPTED_TYPES = ".txt or .md";

  private DocumentReader() {}

  /**
   * Reads and checks the file.
   *
   * @param file the uploaded file
   * @param maxBytes the largest accepted size in bytes
   * @return the text of the file, with a leading byte-order mark removed
   * @throws ApiException 400 VALIDATION_FAILED with field {@code file} for any refusal
   */
  public static String read(MultipartFile file, long maxBytes) {
    if (file == null || file.isEmpty()) {
      throw refuse("The file is empty. Choose a " + ACCEPTED_TYPES + " file.");
    }
    if (!hasAcceptedExtension(file.getOriginalFilename())) {
      throw refuse("Only " + ACCEPTED_TYPES + " files are accepted.");
    }
    if (file.getSize() > maxBytes) {
      throw refuse("The file is larger than " + maxBytes + " bytes.");
    }
    String text = decodeUtf8(bytesOf(file));
    if (text.startsWith("\uFEFF")) {
      text = text.substring(1);
    }
    if (text.isBlank()) {
      throw refuse("The file has no text in it.");
    }
    return text;
  }

  /**
   * Tells whether a file name ends in an accepted extension.
   *
   * @param name the original file name, possibly null
   * @return true for {@code .txt} and {@code .md}, in any letter case
   */
  static boolean hasAcceptedExtension(String name) {
    if (name == null) {
      return false;
    }
    String lower = name.toLowerCase(Locale.ROOT);
    return lower.endsWith(".txt") || lower.endsWith(".md");
  }

  private static byte[] bytesOf(MultipartFile file) {
    try {
      return file.getBytes();
    } catch (java.io.IOException unreadable) {
      throw refuse("The file could not be read. Try again.");
    }
  }

  private static String decodeUtf8(byte[] bytes) {
    try {
      return StandardCharsets.UTF_8
          .newDecoder()
          .onMalformedInput(CodingErrorAction.REPORT)
          .onUnmappableCharacter(CodingErrorAction.REPORT)
          .decode(ByteBuffer.wrap(bytes))
          .toString();
    } catch (CharacterCodingException notUtf8) {
      throw refuse("The file must be UTF-8 text.");
    }
  }

  private static ApiException refuse(String detail) {
    return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", detail, "file");
  }
}
