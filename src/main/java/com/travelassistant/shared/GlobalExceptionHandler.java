package com.travelassistant.shared;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.TransactionException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps every refusal to Problem Details with a stable code (S1.4). A database that cannot be
 * reached gives 503 DATABASE_UNAVAILABLE and nothing is written (BR1.13).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

  /**
   * Maps a refusal raised by the application.
   *
   * @param refusal the refusal
   * @return the Problem Details response
   */
  @ExceptionHandler(ApiException.class)
  public ResponseEntity<ProblemDetail> handleRefusal(ApiException refusal) {
    return ResponseEntity.status(refusal.getStatus()).body(Problems.of(refusal));
  }

  /**
   * Maps a request body that fails bean validation to 400 VALIDATION_FAILED.
   *
   * @param failure the validation failure
   * @return the Problem Details response
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ProblemDetail> handleInvalidBody(MethodArgumentNotValidException failure) {
    FieldError firstError = failure.getBindingResult().getFieldError();
    String field = firstError == null ? null : firstError.getField();
    ProblemDetail problem =
        Problems.of(
            HttpStatus.BAD_REQUEST,
            "VALIDATION_FAILED",
            "One or more fields failed validation.",
            field);
    return ResponseEntity.badRequest().body(problem);
  }

  /**
   * Maps a body that is not readable JSON to 400 VALIDATION_FAILED.
   *
   * @param failure the parse failure
   * @return the Problem Details response
   */
  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ProblemDetail> handleUnreadableBody(
      HttpMessageNotReadableException failure) {
    return ResponseEntity.badRequest()
        .body(
            Problems.of(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED",
                "The request body is not valid JSON.",
                null));
  }

  /**
   * Maps a database failure to 503 DATABASE_UNAVAILABLE. Nothing is written when this happens.
   *
   * @param failure the data access failure
   * @return the Problem Details response
   */
  @ExceptionHandler(DataAccessException.class)
  public ResponseEntity<ProblemDetail> handleDatabase(DataAccessException failure) {
    return databaseUnavailable();
  }

  /**
   * Maps a failed transaction (for example at commit) to 503 DATABASE_UNAVAILABLE.
   *
   * @param failure the transaction failure
   * @return the Problem Details response
   */
  @ExceptionHandler(TransactionException.class)
  public ResponseEntity<ProblemDetail> handleTransaction(TransactionException failure) {
    return databaseUnavailable();
  }

  /**
   * Builds the 503 response used whenever the database cannot be reached.
   *
   * @return the Problem Details response
   */
  public static ResponseEntity<ProblemDetail> databaseUnavailable() {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .body(
            Problems.of(
                HttpStatus.SERVICE_UNAVAILABLE,
                "DATABASE_UNAVAILABLE",
                "The database is unavailable. Nothing was saved; try again shortly.",
                null));
  }
}
