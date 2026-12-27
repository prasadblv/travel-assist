package com.travelassistant.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

/**
 * Static checks of the Account view inside the chat page (Screen 6; BR1.31, BR1.32). No browser is
 * started: the checks read the page and its script, as WebPagesTest does for the sign-in page.
 */
class AccountPageTest {

  @Test
  void accountViewHasEveryControlItsTestsNeed() throws Exception {
    String page = read("static/index.html");

    for (String testId :
        new String[] {
          "account-button",
          "account-page",
          "account-back-button",
          "account-sign-out-button",
          "account-profile",
          "password-form",
          "password-current-input",
          "password-new-input",
          "password-confirm-input",
          "password-save-button",
          "password-message",
          "create-account-section",
          "create-account-form",
          "create-account-username-input",
          "create-account-email-input",
          "create-account-password-input",
          "create-account-role-select",
          "create-account-submit-button",
          "create-account-message"
        }) {
      assertThat(page).as(testId).contains("data-testid=\"" + testId + "\"");
    }
  }

  @Test
  void createAccountSectionStartsHiddenAndTheScriptShowsItForAdministratorsOnly() throws Exception {
    String page = read("static/index.html");
    String script = read("static/app.js");

    assertThat(page).contains("id=\"create-account-section\"").contains("hidden>");
    assertThat(script).contains("createAccountSection.hidden = profile.role !== 'ADMINISTRATOR'");
  }

  @Test
  void passwordFieldsCarryTheAutocompleteValuesTheRulesAsk() throws Exception {
    String page = read("static/index.html");

    assertThat(page).contains("autocomplete=\"current-password\"");
    assertThat(page).contains("autocomplete=\"new-password\"");
  }

  @Test
  void theRoleSelectOffersTheTwoAccountRoles() throws Exception {
    String page = read("static/index.html");

    assertThat(page).contains("value=\"TRAVELLER\"").contains("value=\"ADMINISTRATOR\"");
  }

  @Test
  void theScriptRendersAccountDataAsTextOnly() throws Exception {
    String script = read("static/app.js");

    assertThat(script).contains("textContent").doesNotContain("innerHTML");
    assertThat(script).doesNotContain("insertAdjacentHTML").doesNotContain("document.write");
  }

  @Test
  void theAccountViewHasNoInlineScriptOrStyle() throws Exception {
    String page = read("static/index.html");

    assertThat(page).doesNotContain("<script>").doesNotContain("style=\"");
  }

  private static String read(String path) throws Exception {
    return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
  }
}
