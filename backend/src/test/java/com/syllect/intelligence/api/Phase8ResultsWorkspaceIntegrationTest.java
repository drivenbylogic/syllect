package com.syllect.intelligence.api;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase8ResultsWorkspaceIntegrationTest {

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

    @Test
    void qualifyFilterReviewAuditRunSummaryExportsAndOwnership() throws Exception {
        String aliceEmail = "p8-alice-" + UUID.randomUUID() + "@example.com";
        MockHttpSession alice = registerSession(aliceEmail);
        MockHttpSession bob = registerSession("p8-bob-" + UUID.randomUUID() + "@example.com");
        UserEntity aliceUser = userRepository.findByEmailIgnoreCase(aliceEmail).orElseThrow();

        SourceEntity src = sourceRepository.save(new SourceEntity(
                UUID.randomUUID(), aliceUser.getId(), null, null,
                "https://northwind.example", "northwind.example",
                SourceType.WEB_PAGE, AcquisitionMethod.HTTP, SourceStatus.ACQUIRED, Instant.now()));
        var ev = claimService.createEvidence(aliceUser.getId(), src.getId(), null, null,
                "section:0", "Northwind Freight offers logistics & sales@northwind.example",
                ExtractionMethod.DETERMINISTIC, Instant.now());

        String entityId = createEntity(alice, "Northwind Freight", "northwind.example");
        claimService.createClaim(aliceUser.getId(), UUID.fromString(entityId), "industry", "Logistics",
                ProvenanceType.SOURCE_BACKED, Instant.now(), null, List.of(ev.getId()), null);
        claimService.createClaim(aliceUser.getId(), UUID.fromString(entityId), "digital_signal", "Custom portal",
                ProvenanceType.SOURCE_BACKED, Instant.now(), null, List.of(ev.getId()), null);
        claimService.createClaim(aliceUser.getId(), UUID.fromString(entityId), "contact_route", "sales@northwind.example",
                ProvenanceType.SOURCE_BACKED, Instant.now(), null, List.of(ev.getId()), null);

        // 1. Qualify entity
        MvcResult qualifyRes = mockMvc.perform(post("/api/results/qualify")
                        .session(alice)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "entityId", entityId,
                                "outcomeModuleId", "commercial-prospecting"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.qualificationStatus").value("QUALIFIED"))
                .andExpect(jsonPath("$.scoreBreakdown.length()").value(3))
                .andExpect(jsonPath("$.evidenceIds.length()").value(1))
                .andReturn();

        String resultId = objectMapper.readTree(qualifyRes.getResponse().getContentAsString()).get("id").asText();

        // 2. Review action persists and records audit trail
        mockMvc.perform(post("/api/results/" + resultId + "/review")
                        .session(alice)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reviewStatus", "ACCEPTED",
                                "notes", "Strong fit for web modernization"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("ACCEPTED"))
                .andExpect(jsonPath("$.auditTrail.length()").value(1))
                .andExpect(jsonPath("$.auditTrail[0].previousReviewStatus").value("PENDING"))
                .andExpect(jsonPath("$.auditTrail[0].newReviewStatus").value("ACCEPTED"));

        // 3. Filtering & search
        mockMvc.perform(get("/api/results?qualificationStatus=QUALIFIED&reviewStatus=ACCEPTED&search=Northwind")
                        .session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));

        // 4. Exports (CSV and JSON)
        mockMvc.perform(get("/api/results/export.csv").session(alice))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("syllect-results.csv")))
                .andExpect(content().string(containsString("Northwind Freight")));

        MvcResult jsonExport = mockMvc.perform(get("/api/results/export.json").session(alice))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("syllect-results.json")))
                .andReturn();
        JsonNode exportedArray = objectMapper.readTree(jsonExport.getResponse().getContentAsString());
        assertEquals(1, exportedArray.size());
        assertTrue(exportedArray.get(0).get("scoreBreakdown").size() == 3);

        // 5. Ownership isolation
        mockMvc.perform(get("/api/results").session(bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
        mockMvc.perform(get("/api/results/" + resultId).session(bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/results/" + resultId + "/review")
                        .session(bob)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reviewStatus", "REJECTED"))))
                .andExpect(status().isNotFound());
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

    private MockHttpSession registerSession(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "displayName", "Phase8 Operator",
                                "password", "StrongPass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
