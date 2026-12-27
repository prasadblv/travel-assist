package com.travelassistant.knowledge;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.travelassistant.identity.Caller;
import com.travelassistant.identity.CallerAuthentication;
import com.travelassistant.shared.GlobalExceptionHandler;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * The knowledge endpoints over MockMvc (C4; BR4.1, BR4.2, BR4.13, BR4.14). The caller is put in the
 * security context the way the token filter does it, so the role check runs as in production.
 */
class KnowledgeAdminControllerTest {

  private static final String PARIS = "Paris has three museums worth a full day each.";

  private KnowledgeRig rig;
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    rig = new KnowledgeRig();
    KnowledgeAdminController controller =
        new KnowledgeAdminController(rig.documents, rig.retrieval);
    mockMvc =
        MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new GlobalExceptionHandler(), new KnowledgeExceptionHandler())
            .build();
    signedInAs(KnowledgeRig.administrator());
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void aTravellerIsRefusedWith403AndNothingIsStored() throws Exception {
    signedInAs(KnowledgeRig.traveller());

    mockMvc
        .perform(load("guide.txt", PARIS, "Paris guide"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ROLE_REQUIRED"));
    org.assertj.core.api.Assertions.assertThat(rig.store.rows).isEmpty();
  }

  @Test
  void anAdministratorLoadsADocumentAndGets201WithItsSummary() throws Exception {
    mockMvc
        .perform(load("guide.txt", PARIS, "Paris guide"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.documentId").isNotEmpty())
        .andExpect(jsonPath("$.title").value("Paris guide"))
        .andExpect(jsonPath("$.loadedAt").isNotEmpty());
  }

  @Test
  void aLoadWithNoFileIsRefusedNamingTheFile() throws Exception {
    mockMvc
        .perform(multipart("/api/v1/kb/load").param("title", "Guide"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.field").value("file"));
  }

  @Test
  void aTopKOutsideTheRangeIsRefusedWithCode() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/kb/retrieve")
                .contentType("application/json")
                .content("{\"query\":\"paris\",\"topK\":25}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("TOP_K_OUT_OF_RANGE"));
  }

  @Test
  void aTestQueryWithNoTopKReturnsMatchesWithScores() throws Exception {
    mockMvc.perform(load("guide.txt", PARIS, "Paris guide"));

    mockMvc
        .perform(
            post("/api/v1/kb/retrieve")
                .contentType("application/json")
                .content("{\"query\":\"paris museums\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.matches[0].title").value("Paris guide"))
        .andExpect(jsonPath("$.matches[0].score").isNumber());
  }

  @Test
  void theListIsReturnedAsAPage() throws Exception {
    mockMvc.perform(load("guide.txt", PARIS, "Paris guide"));

    mockMvc
        .perform(get("/api/v1/kb/documents"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].title").value("Paris guide"));
  }

  @Test
  void aNonNumericLimitIsRefusedNamingTheLimit() throws Exception {
    mockMvc
        .perform(get("/api/v1/kb/documents").param("limit", "many"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.field").value("limit"));
  }

  @Test
  void deletingAnUnknownDocumentIsNotFound() throws Exception {
    mockMvc
        .perform(delete("/api/v1/kb/documents/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"));
  }

  private org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder load(
      String name, String content, String title) {
    return multipart("/api/v1/kb/load")
        .file(
            new MockMultipartFile(
                "file",
                name,
                "text/plain",
                content.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
        .param("title", title);
  }

  private static void signedInAs(Caller caller) {
    SecurityContextHolder.getContext().setAuthentication(new CallerAuthentication(caller));
  }
}
