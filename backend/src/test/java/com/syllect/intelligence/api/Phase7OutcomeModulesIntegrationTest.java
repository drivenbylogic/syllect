package com.syllect.intelligence.api;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.syllect.intelligence.infrastructure.persistence.SourceEntity;
import com.syllect.intelligence.infrastructure.persistence.SourceRepository;
import com.syllect.intelligence.infrastructure.persistence.UserEntity;
import com.syllect.intelligence.infrastructure.persistence.UserRepository;
import com.syllect.intelligence.platform.evidence.ClaimService;
import com.syllect.intelligence.platform.evidence.ExtractionMethod;
import com.syllect.intelligence.platform.evidence.ProvenanceType;
import com.syllect.intelligence.platform.source.AcquisitionMethod;
import com.syllect.intelligence.platform.source.SourceStatus;
import com.syllect.intelligence.platform.source.SourceType;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class Phase7OutcomeModulesIntegrationTest {

    private static final WireMockServer WIREMOCK = new WireMockServer(WireMockConfiguration.options().dynamicPort());

    static {
        WIREMOCK.start();
    }

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("syllect.workflow.scheduler-enabled", () -> "true");
        registry.add("syllect.workflow.poll-interval-ms", () -> "50");
        registry.add("syllect.acquisition.allow-private-networks", () -> "true");
        registry.add("syllect.acquisition.min-domain-delay-ms", () -> "0");
    }

    @AfterAll
    static void stopWireMock() {
        WIREMOCK.stop();
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private ClaimService claimService;

    @BeforeEach
    void resetWireMock() {
        WIREMOCK.resetAll();
    }

    @Test
    void allThreeOutcomeModulesRunWorkflowsAndProduceEvidenceLinkedEvaluations() throws Exception {
        WIREMOCK.stubFor(WireMock.get(urlEqualTo("/target-site"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "text/html")
                        .withBody("<html><head><title>Target Org</title></head>"
                                + "<body><p>Contact partnerships@target.example for programs.</p></body></html>")));

        String email = "p7-" + UUID.randomUUID() + "@example.com";
        MockHttpSession session = registerSession(email);
        UserEntity owner = userRepository.findByEmailIgnoreCase(email).orElseThrow();

        // 1. Registry exposes all 3 modules
        mockMvc.perform(get("/api/outcome-modules").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        // 2. Commercial prospecting workflow via core capabilities
        String commWfId = startOutcomeWorkflow(session, "commercial-prospecting",
                "Evaluate Target Org", Map.of("industry", "Logistics", "targetUrl", WIREMOCK.baseUrl() + "/target-site"));
        awaitWorkflowTerminal(session, commWfId);

        // Create entity + evidence-backed claims and evaluate each module
        SourceEntity src = sourceRepository.save(new SourceEntity(
                UUID.randomUUID(), owner.getId(), null, null,
                WIREMOCK.baseUrl() + "/target-site", "target.example",
                SourceType.WEB_PAGE, AcquisitionMethod.HTTP, SourceStatus.ACQUIRED, Instant.now()));
        var ev = claimService.createEvidence(owner.getId(), src.getId(), null, null,
                "section:0", "Contact partnerships@target.example for CSR & software programs",
                ExtractionMethod.DETERMINISTIC, Instant.now());

        String entityId = createEntity(session, "Target Org", "target.example");
        claimService.createClaim(owner.getId(), UUID.fromString(entityId), "industry", "Logistics",
                ProvenanceType.SOURCE_BACKED, Instant.now(), null, List.of(ev.getId()), null);
        claimService.createClaim(owner.getId(), UUID.fromString(entityId), "digital_signal", "Legacy portal",
                ProvenanceType.SOURCE_BACKED, Instant.now(), null, List.of(ev.getId()), null);
        claimService.createClaim(owner.getId(), UUID.fromString(entityId), "contact_route", "partnerships@target.example",
                ProvenanceType.SOURCE_BACKED, Instant.now(), null, List.of(ev.getId()), null);
        claimService.createClaim(owner.getId(), UUID.fromString(entityId), "csr_program", "STEM Education Grant",
                ProvenanceType.SOURCE_BACKED, Instant.now(), null, List.of(ev.getId()), null);

        // Evaluate Commercial Prospecting
        mockMvc.perform(post("/api/outcome-modules/commercial-prospecting/evaluate/" + entityId)
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("inputs", Map.of("industry", "Logistics")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.qualificationLabel").value("HIGH"))
                .andExpect(jsonPath("$.observations.length()").value(4))
                .andExpect(jsonPath("$.evidenceIds.length()").value(1));

        // Evaluate CSR Intelligence
        mockMvc.perform(post("/api/outcome-modules/csr-intelligence/evaluate/" + entityId)
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("inputs", Map.of("focusTheme", "STEM")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcomeModuleId").value("csr-intelligence"))
                .andExpect(jsonPath("$.structuredOutput.programsAndThemes[0]").value("STEM Education Grant"));

        // Evaluate General Research
        mockMvc.perform(post("/api/outcome-modules/general-research/evaluate/" + entityId)
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("inputs", Map.of("topic", "Target Org overview")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcomeModuleId").value("general-research"))
                .andExpect(jsonPath("$.structuredOutput.observationCount").value(4));

        mockMvc.perform(get("/api/outcome-results").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3));
    }

    private String startOutcomeWorkflow(
            MockHttpSession session, String moduleId, String objective, Map<String, Object> inputs) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/outcome-modules/" + moduleId + "/run")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("objective", objective, "inputs", inputs))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    private String createEntity(MockHttpSession session, String name, String domain) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/entities")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("canonicalName", name, "primaryDomain", domain))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    private void awaitWorkflowTerminal(MockHttpSession session, String workflowId) throws Exception {
        long deadline = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < deadline) {
            MvcResult res = mockMvc.perform(get("/api/workflows/" + workflowId).session(session))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
            String status = json.get("status").asText();
            if ("COMPLETED".equals(status) || "PARTIAL_SUCCESS".equals(status) || "FAILED".equals(status)) {
                assertEquals("COMPLETED", status);
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Workflow did not complete in time");
    }

    private MockHttpSession registerSession(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "displayName", "Phase7 Operator",
                                "password", "StrongPass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
