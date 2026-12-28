package com.travelassistant.planning;

import com.travelassistant.identity.CurrentCaller;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Conversation history endpoints (contract C3, FR2.3). {@code /api/v1/conversations} is the
 * contract path; the {@code /api/v1/travel/conversations/...} alias is also served. Every call
 * requires a valid token and is restricted to the caller's own conversations.
 */
@RestController
@RequestMapping(produces = MediaType.APPLICATION_JSON_VALUE)
public class ConversationController {

  private final ConversationQueryService conversations;

  /**
   * Creates the controller.
   *
   * @param conversations conversation query use cases
   */
  public ConversationController(ConversationQueryService conversations) {
    this.conversations = conversations;
  }

  /** Lists the caller's conversations, newest first. */
  @GetMapping({"/api/v1/conversations", "/api/v1/travel/conversations"})
  public ConversationPage list(
      @RequestParam(required = false) Integer limit,
      @RequestParam(required = false) String cursor) {
    return conversations.list(CurrentCaller.require(), limit, cursor);
  }

  /** Returns one conversation with its messages to its owner only. */
  @GetMapping({"/api/v1/conversations/{id}", "/api/v1/travel/conversations/{id}"})
  public ConversationDetail get(@PathVariable String id) {
    return conversations.get(CurrentCaller.require(), id);
  }
}
