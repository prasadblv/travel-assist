package com.travelassistant.knowledge;

import com.travelassistant.shared.ApiException;
import com.travelassistant.shared.Problems;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * Maps the request-level failures of the knowledge endpoints to the contract's 400
 * VALIDATION_FAILED (BR4.2, BR4.13). A file larger than the servlet limit, and a parameter of the
 * wrong type, are refusals with the field named, not server errors.
 */
@RestControllerAdvice
public class KnowledgeExceptionHandler {

  /**
   * Maps an upload larger than the servlet limit to a refusal naming the file field.
   *
   * @param failure the size failure
   * @return 400 Problem Details
   */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<ProblemDetail> handleTooLarge(MaxUploadSizeExceededException failure) {
    return refusal(KnowledgeErrors.validation("file", "The file is larger than the upload limit."));
  }

  /**
   * Maps a parameter that is not of its type (for example a non-number limit) to a refusal naming
   * that parameter.
   *
   * @param failure the type failure
   * @return 400 Problem Details
   */
  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ProblemDetail> handleWrongType(
      MethodArgumentTypeMismatchException failure) {
    return refusal(
        KnowledgeErrors.validation(
            failure.getName(), "The value of " + failure.getName() + " is not valid."));
  }

  private static ResponseEntity<ProblemDetail> refusal(ApiException refusal) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Problems.of(refusal));
  }
}
