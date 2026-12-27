package com.travelassistant.knowledge;

import com.travelassistant.identity.CurrentCaller;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Administrator endpoints of the knowledge base (contract C4; FR3.1 to FR3.4). Every operation
 * requires a token (SecurityConfig) and the Administrator role, which the service checks before any
 * file is read (BR4.1). The parameters are optional in the signature so that a missing field is
 * reported after the role check, never before it.
 */
@RestController
@RequestMapping("/api/v1/kb")
public class KnowledgeAdminController {

  private final DocumentService documents;
  private final KnowledgeRetrievalService retrieval;

  /**
   * Creates the controller.
   *
   * @param documents the document operations
   * @param retrieval the test retrieval
   */
  public KnowledgeAdminController(DocumentService documents, KnowledgeRetrievalService retrieval) {
    this.documents = documents;
    this.retrieval = retrieval;
  }

  /**
   * Loads a document (AC4.1.1, AC4.1.3).
   *
   * @param file the document file
   * @param title the title
   * @param author the author, optional
   * @param sourceType the source type, optional
   * @return 201 with the stored document's summary
   */
  @PostMapping(path = "/load", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public DocumentSummary load(
      @RequestParam(value = "file", required = false) MultipartFile file,
      @RequestParam(value = "title", required = false) String title,
      @RequestParam(value = "author", required = false) String author,
      @RequestParam(value = "sourceType", required = false) String sourceType) {
    return documents.load(CurrentCaller.require(), file, title, author, sourceType);
  }

  /**
   * Lists documents, newest first (FR3.4).
   *
   * @param limit the page size, 1 to 100, default 20
   * @param cursor the cursor of the page, or absent for the first page
   * @return the page
   */
  @GetMapping("/documents")
  public DocumentPage list(
      @RequestParam(value = "limit", required = false) Integer limit,
      @RequestParam(value = "cursor", required = false) String cursor) {
    return documents.list(CurrentCaller.require(), limit, cursor);
  }

  /**
   * Replaces a document (AC4.3.1).
   *
   * @param documentId the document id
   * @param file the new file
   * @param title the title
   * @param author the author, optional
   * @param sourceType the source type, optional
   * @return the document's summary after the replace
   */
  @PutMapping(path = "/documents/{documentId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public DocumentSummary replace(
      @PathVariable("documentId") String documentId,
      @RequestParam(value = "file", required = false) MultipartFile file,
      @RequestParam(value = "title", required = false) String title,
      @RequestParam(value = "author", required = false) String author,
      @RequestParam(value = "sourceType", required = false) String sourceType) {
    return documents.replace(CurrentCaller.require(), documentId, file, title, author, sourceType);
  }

  /**
   * Deletes a document (AC4.3.2).
   *
   * @param documentId the document id
   */
  @DeleteMapping("/documents/{documentId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable("documentId") String documentId) {
    documents.delete(CurrentCaller.require(), documentId);
  }

  /**
   * Administrator test retrieval (AC4.2.1, AC4.2.2).
   *
   * @param request the query and the optional top k
   * @return the matches, highest score first
   */
  @PostMapping("/retrieve")
  public KnowledgeSearchResponse search(
      @RequestBody(required = false) KnowledgeSearchRequest request) {
    KnowledgeSearchRequest checked =
        request == null ? new KnowledgeSearchRequest(null, null) : request;
    return retrieval.search(CurrentCaller.require(), checked);
  }
}
