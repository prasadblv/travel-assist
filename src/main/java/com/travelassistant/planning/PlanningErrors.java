package com.travelassistant.planning;

import com.travelassistant.llm.LlmErrorCode;
import com.travelassistant.shared.ApiException;
import org.springframework.http.HttpStatus;

/**
 * The refusals of U3 with their stable codes (contract error table, U3 additions). {@code
 * NO_DESTINATION} and the three {@code LLM_*} codes are in the contract. Every message names what
 * failed in plain words and never echoes the request, the reply, a key or a provider payload.
 */
public final class PlanningErrors {

  /** The question shown when a travel request gives no destination (BR2.2). */
  public static final String DESTINATION_PROMPT = "Which city would you like to plan for?";

  private PlanningErrors() {}

  /**
   * A field is missing or outside its rule.
   *
   * @param field the field name
   * @param detail what is wrong, in plain words
   * @return the refusal
   */
  public static ApiException validation(String field, String detail) {
    return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", detail, field);
  }

  /**
   * A travel request has no destination (AC2.1.2). The detail is the question the traveller sees;
   * no plan is created.
   *
   * @return the refusal
   */
  public static ApiException noDestination() {
    return new ApiException(
        HttpStatus.BAD_REQUEST, "NO_DESTINATION", DESTINATION_PROMPT, "destination");
  }

  /**
   * The plan or conversation id is unknown, malformed, or past retention (contract NOT_FOUND).
   *
   * @param detail what was not found, in plain words
   * @return the refusal
   */
  public static ApiException notFound(String detail) {
    return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", detail);
  }

  /**
   * The plan or conversation belongs to another user (AC3.1.2, A-7). The detail does not say more.
   *
   * @return the refusal
   */
  public static ApiException notOwner() {
    return new ApiException(
        HttpStatus.FORBIDDEN, "NOT_OWNER", "This belongs to another user, so you cannot open it.");
  }

  /**
   * Maps a failed chat-model call to its stable code (CR1.3). Nothing is saved when this happens.
   *
   * @param code the provider failure code
   * @return the refusal, with the HTTP status the code maps to
   */
  public static ApiException fromModel(LlmErrorCode code) {
    return switch (code) {
      case LLM_TIMEOUT ->
          new ApiException(
              HttpStatus.GATEWAY_TIMEOUT,
              "LLM_TIMEOUT",
              "The planning model did not answer in time. Nothing was saved; try again.");
      case LLM_UNAVAILABLE ->
          new ApiException(
              HttpStatus.SERVICE_UNAVAILABLE,
              "LLM_UNAVAILABLE",
              "The planning model is unavailable right now. Nothing was saved; try again shortly.");
      case LLM_REJECTED ->
          new ApiException(
              HttpStatus.BAD_GATEWAY,
              "LLM_REJECTED",
              "The planning model refused the request. Nothing was saved.");
    };
  }
}
