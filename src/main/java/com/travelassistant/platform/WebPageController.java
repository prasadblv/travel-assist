package com.travelassistant.platform;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the single page for the sign-in view and the minimal chat view. The page decides which
 * view to show from the token in page memory, so a reload of /chat lands on the sign-in view
 * (BR6.1).
 */
@Controller
public class WebPageController {

  /**
   * Serves the page for both routes.
   *
   * @return the forward to the static page
   */
  @GetMapping({"/", "/chat"})
  public String page() {
    return "forward:/index.html";
  }
}
