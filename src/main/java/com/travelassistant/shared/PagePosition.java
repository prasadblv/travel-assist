package com.travelassistant.shared;

import java.time.Instant;
import java.util.UUID;

/**
 * The position after the last row of a page: its creation time and its id (keyset paging, contract
 * cursor rules). The next page starts after this position, so rows are never repeated or skipped.
 *
 * @param createdAt creation time of the last row shown
 * @param id identifier of the last row shown
 */
public record PagePosition(Instant createdAt, UUID id) {}
