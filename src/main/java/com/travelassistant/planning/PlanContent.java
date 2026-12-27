package com.travelassistant.planning;

import com.travelassistant.externalinfo.Section;
import com.travelassistant.knowledge.KnowledgeMatch;
import java.util.List;

/**
 * What a plan holds beyond its dates: the narrative, the three online sections (FR5.1 to FR5.3),
 * and the knowledge matches (US2.2). Stored as JSON in {@code plan.content}. A section that failed
 * is stored as unavailable, so a later read shows the same state (US5.4).
 *
 * @param narrative the plan text shown as the reply
 * @param weather the weather section
 * @param hotels the hotel section, with the none-at-rating message when it applies
 * @param attractions the attraction section
 * @param knowledge the knowledge matches used, highest score first; empty when none
 * @param knowledgeUnavailable true when the knowledge base did not answer
 */
public record PlanContent(
    String narrative,
    Section weather,
    Section hotels,
    Section attractions,
    List<KnowledgeMatch> knowledge,
    boolean knowledgeUnavailable) {}
