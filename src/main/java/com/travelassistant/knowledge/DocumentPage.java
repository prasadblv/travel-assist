package com.travelassistant.knowledge;

import java.util.List;

/**
 * One page of the document list (contract DocumentPage, cursor paging).
 *
 * @param items the documents, newest first
 * @param nextCursor the cursor of the next page, or null on the last page
 */
public record DocumentPage(List<DocumentSummary> items, String nextCursor) {}
