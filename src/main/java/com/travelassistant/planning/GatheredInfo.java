package com.travelassistant.planning;

import com.travelassistant.externalinfo.Section;
import com.travelassistant.knowledge.KnowledgeMatch;
import java.util.List;

/**
 * The results of the parallel calls for one plan, before the narrative is written.
 *
 * @param weather the weather section
 * @param hotels the hotel section
 * @param attractions the attraction section
 * @param knowledge the knowledge matches; empty when none or when the knowledge base did not answer
 * @param knowledgeUnavailable true when the knowledge base did not answer in time
 */
public record GatheredInfo(
    Section weather,
    Section hotels,
    Section attractions,
    List<KnowledgeMatch> knowledge,
    boolean knowledgeUnavailable) {}
