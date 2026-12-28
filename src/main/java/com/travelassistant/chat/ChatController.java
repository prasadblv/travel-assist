package com.travelassistant.chat;

import com.travelassistant.identity.CurrentCaller;
import com.travelassistant.planning.ChatMessageRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HTTP endpoint for chat exchanges (contract C1/C3, POST /api/v1/chat/messages). */
@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

  private final ChatService chat;

  public ChatController(ChatService chat) {
    this.chat = chat;
  }

  @PostMapping(
      path = "/messages",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ChatReply send(@RequestBody ChatMessageRequest request) {
    return chat.exchange(CurrentCaller.require(), request);
  }
}
