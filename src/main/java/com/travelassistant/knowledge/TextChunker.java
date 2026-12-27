package com.travelassistant.knowledge;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits a document into overlapping chunks of about {@code size} characters (BR4.7). A chunk ends
 * at the last whitespace in the final {@value #BREAK_WINDOW} characters of its window, so a word is
 * not cut in two. Consecutive chunks share {@code overlap} characters. Blank pieces are dropped.
 */
public final class TextChunker {

  /** How far back from the window end the chunk looks for a word boundary. */
  static final int BREAK_WINDOW = 100;

  private TextChunker() {}

  /**
   * Splits the text.
   *
   * @param text the document text
   * @param size characters per window; must be above {@code overlap}
   * @param overlap characters shared by consecutive windows
   * @return the non-blank chunks in document order; empty only when the text is blank
   */
  public static List<String> chunk(String text, int size, int overlap) {
    List<String> chunks = new ArrayList<>();
    int start = 0;
    while (start < text.length()) {
      int end = Math.min(start + size, text.length());
      if (end < text.length()) {
        end = wordBoundary(text, start, start + size, end);
      }
      String piece = text.substring(start, end).strip();
      if (!piece.isEmpty()) {
        chunks.add(piece);
      }
      if (end >= text.length()) {
        break;
      }
      start = Math.max(end - overlap, start + 1);
    }
    return chunks;
  }

  /** Returns the last whitespace position in the window's tail, or the window end when none. */
  private static int wordBoundary(String text, int start, int windowEnd, int end) {
    for (int i = end - 1; i >= Math.max(start + 1, windowEnd - BREAK_WINDOW); i--) {
      if (Character.isWhitespace(text.charAt(i))) {
        return i;
      }
    }
    return end;
  }
}
