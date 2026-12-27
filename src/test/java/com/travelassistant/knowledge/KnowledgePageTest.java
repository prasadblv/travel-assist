package com.travelassistant.knowledge;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

/**
 * Static checks of the Knowledge base view inside the chat page (Screen 4; BR4.1, BR4.14). No
 * browser is started: the checks read the page and its script, as AccountPageTest does.
 */
class KnowledgePageTest {

  @Test
  void theKnowledgeViewHasEveryControlItsTestsNeed() throws Exception {
    String page = read("static/index.html");

    for (String testId :
        new String[] {
          "knowledge-button",
          "knowledge-page",
          "knowledge-back-button",
          "knowledge-sign-out-button",
          "load-form",
          "load-file-input",
          "load-title-input",
          "load-author-input",
          "load-source-type-select",
          "load-submit-button",
          "load-message",
          "document-list",
          "documents-more-button",
          "replace-section",
          "replace-form",
          "replace-file-input",
          "replace-title-input",
          "replace-submit-button",
          "replace-cancel-button",
          "test-form",
          "test-query-input",
          "test-top-k-select",
          "test-submit-button",
          "test-results",
          "test-message",
          "delete-dialog",
          "delete-confirm-button",
          "delete-cancel-button"
        }) {
      assertThat(page).as(testId).contains("data-testid=\"" + testId + "\"");
    }
  }

  @Test
  void theFileInputAcceptsOnlyTheSupportedTypes() throws Exception {
    String page = read("static/index.html");

    assertThat(page).contains("accept=\".txt,.md\"");
  }

  @Test
  void theTopKSelectOffersOneToTwentyWithFiveSelected() throws Exception {
    String page = read("static/index.html");

    assertThat(page).contains("value=\"1\"").contains("value=\"20\"");
    assertThat(page).contains("value=\"5\" selected");
    assertThat(page).doesNotContain("value=\"21\"").doesNotContain("value=\"0\"");
  }

  @Test
  void theKnowledgeButtonStartsHiddenAndTheScriptShowsItForAdministratorsOnly() throws Exception {
    String page = read("static/index.html");
    String script = read("static/app.js");

    assertThat(page).contains("id=\"knowledge-button\"").contains("hidden>");
    assertThat(script)
        .contains("knowledgeButton.hidden = !(profile && profile.role === 'ADMINISTRATOR')");
  }

  @Test
  void theScriptRendersDocumentsAndResultsAsTextOnly() throws Exception {
    String script = read("static/app.js");

    assertThat(script).contains("textContent").doesNotContain("innerHTML");
    assertThat(script).doesNotContain("insertAdjacentHTML").doesNotContain("document.write");
  }

  @Test
  void theDeleteUsesAConfirmationDialogAndTheListIsPaged() throws Exception {
    String script = read("static/app.js");

    assertThat(script).contains("deleteDialog.showModal()").contains("nextCursor");
    assertThat(script).contains("limit=20");
  }

  @Test
  void theKnowledgeViewHasNoInlineScriptOrStyle() throws Exception {
    String page = read("static/index.html");

    assertThat(page).doesNotContain("<script>").doesNotContain("style=\"");
  }

  private static String read(String path) throws Exception {
    return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
  }
}
