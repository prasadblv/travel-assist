package com.travelassistant.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Web smoke test for the sign-in and chat page (BR6.1, BR6.2). It checks the routes, the
 * data-testid selectors, and the Content Security Policy rules (no inline script or style, no HTML
 * sinks), without needing a browser.
 */
class WebPagesTest {

  private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new WebPageController()).build();

  @Test
  void signInAndChatRoutesServeTheSinglePage() throws Exception {
    mockMvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
    mockMvc.perform(get("/chat")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
  }

  @Test
  void pageCarriesTheTestIdsOfEveryInteractiveElement() throws Exception {
    String page = read("static/index.html");

    for (String testId :
        new String[] {
          "sign-in-form",
          "sign-in-username-input",
          "sign-in-password-input",
          "sign-in-submit-button",
          "chat-page",
          "chat-message-input",
          "chat-send-button",
          "sign-out-button"
        }) {
      assertThat(page).as(testId).contains("data-testid=\"" + testId + "\"");
    }
  }

  @Test
  void pageHasNoInlineScriptOrStyle() throws Exception {
    String page = read("static/index.html");

    assertThat(page).doesNotContain("<script>").doesNotContain("style=\"");
    assertThat(page).contains("<script src=\"/app.js\">");
  }

  @Test
  void scriptRendersMessagesAsTextOnly() throws Exception {
    String script = read("static/app.js");

    assertThat(script).contains("textContent").doesNotContain("innerHTML");
    assertThat(script).doesNotContain("insertAdjacentHTML").doesNotContain("document.write");
  }

  private static String read(String path) throws Exception {
    return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
  }
}
