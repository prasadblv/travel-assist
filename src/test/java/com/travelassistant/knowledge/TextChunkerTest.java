package com.travelassistant.knowledge;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Chunking of a document (BR4.7): window size, overlap, word boundaries, blank input. */
class TextChunkerTest {

  @Test
  void aShortTextBecomesOneChunk() {
    assertThat(TextChunker.chunk("Paris has museums.", 40, 10))
        .containsExactly("Paris has museums.");
  }

  @Test
  void everyChunkIsNoLongerThanTheWindowAndTheTextIsCoveredInOrder() {
    String text =
        "alpha beta gamma delta epsilon zeta eta theta iota kappa lambda mu nu xi omicron";

    List<String> chunks = TextChunker.chunk(text, 30, 5);

    assertThat(chunks).allSatisfy(chunk -> assertThat(chunk.length()).isLessThanOrEqualTo(30));
    assertThat(chunks.get(0)).startsWith("alpha");
    assertThat(chunks.get(chunks.size() - 1)).endsWith("omicron");
  }

  @Test
  void consecutiveChunksShareText() {
    String text = "one two three four five six seven eight nine ten eleven twelve";

    List<String> chunks = TextChunker.chunk(text, 25, 12);

    assertThat(chunks).hasSizeGreaterThan(1);
    String openingOfSecond = chunks.get(1).substring(0, 3);
    assertThat(chunks.get(0)).contains(openingOfSecond);
  }

  @Test
  void aChunkEndsAtAWordBoundaryWhenOneIsNearby() {
    String text = "Paris museums are open daily and the Louvre opens early every morning";

    List<String> chunks = TextChunker.chunk(text, 40, 5);

    for (String chunk : chunks) {
      assertThat(text).contains(chunk);
      assertThat(chunk).doesNotStartWith(" ").doesNotEndWith(" ");
    }
    assertThat(chunks.get(0)).doesNotEndWith("Lou");
  }

  @Test
  void blankTextGivesNoChunks() {
    assertThat(TextChunker.chunk("   \n\t  ", 40, 10)).isEmpty();
  }

  @Test
  void textWithoutSpacesStillMakesProgress() {
    String text = "x".repeat(200);

    List<String> chunks = TextChunker.chunk(text, 40, 10);

    assertThat(chunks)
        .isNotEmpty()
        .allSatisfy(chunk -> assertThat(chunk).hasSizeLessThanOrEqualTo(40));
  }
}
