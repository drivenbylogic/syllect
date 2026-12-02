package com.syllect.intelligence.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.infrastructure.persistence.SourceEntity;
import com.syllect.intelligence.infrastructure.persistence.SourceRepository;
import com.syllect.intelligence.infrastructure.persistence.UserEntity;
import com.syllect.intelligence.infrastructure.persistence.UserRepository;
import com.syllect.intelligence.platform.evidence.ClaimService;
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
class Phase5EntityEvidenceIntegrationTest {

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
    void duplicateDetectionMergeRevertAndOwnershipIsolation() throws Exception {
        String aliceEmail = "p5-alice-" + UUID.randomUUID() + "@example.com";
        MockHttpSession alice = registerSession(aliceEmail);
        MockHttpSession bob = registerSession("p5-bob-" + UUID.randomUUID() + "@example.com");

        String entity1Id = createEntity(alice, "Northwind Logistics Inc.", "northwind.example", "Seattle, US");
        String entity2Id = createEntity(alice, "Northwind Logistics LLC", "northwind.example", "Seattle, US");

        // Candidate should be surfaced
        MvcResult candRes = mockMvc.perform(get("/api/entities/candidates").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andReturn();
        JsonNode candJson = objectMapper.readTree(candRes.getResponse().getContentAsString()).get(0);
        assertTrue(candJson.get("matchScore").asDouble() >= 0.90);

        // Add a USER_PROVIDED claim on entity2 before merge
        mockMvc.perform(post("/api/entities/" + entity2Id + "/claims")
                        .session(alice)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "predicate", "industry",
                                "value", "Freight & Logistics",
                                "provenanceType", "USER_PROVIDED"
                        ))))
                .andExpect(status().isCreated());

        // Merge entity2 into entity1
        MvcResult mergeRes = mockMvc.perform(post("/api/entities/merge")
                        .session(alice)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceEntityId", entity2Id,
                                "targetEntityId", entity1Id,
                                "reason", "Same domain and normalized name"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reverted").value(false))
                .andReturn();

        String mergeId = objectMapper.readTree(mergeRes.getResponse().getContentAsString()).get("id").asText();

        // Claim moved to entity1 and entity2 alias added
        mockMvc.perform(get("/api/entities/" + entity1Id + "/claims").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/entities/" + entity2Id).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MERGED"));

        // Revert merge -> entity2 becomes ACTIVE again and claim moves back
        mockMvc.perform(post("/api/entities/merges/" + mergeId + "/revert")
                        .session(alice)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reverted").value(true));

        mockMvc.perform(get("/api/entities/" + entity2Id).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(get("/api/entities/" + entity2Id + "/claims").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Ownership isolation
        mockMvc.perform(get("/api/entities/" + entity1Id).session(bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/entities/" + entity1Id + "/claims").session(bob))
                .andExpect(status().isNotFound());
    }

    @Test
    void provenanceVerificationContradictionStalenessAndSourceRefresh() throws Exception {
        String email = "p5-ev-" + UUID.randomUUID() + "@example.com";
        MockHttpSession session = registerSession(email);
        UserEntity owner = userRepository.findByEmailIgnoreCase(email).orElseThrow();

        String entityId = createEntity(session, "GreenBridge Foundation", "greenbridge.org", "Berlin");

        // 1. SOURCE_BACKED claim without evidence is rejected
        mockMvc.perform(post("/api/entities/" + entityId + "/claims")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "predicate", "csr_email",
                                "value", "csr@greenbridge.org",
                                "provenanceType", "SOURCE_BACKED"
                        ))))
                .andExpect(status().isBadRequest());

        // Seed two distinct sources + one duplicate copy (same contentHash)
        SourceEntity src1 = createSource(owner.getId(), "https://greenbridge.org/csr", "hash-A");
        SourceEntity src1Copy = createSource(owner.getId(), "https://mirror.greenbridge.org/csr", "hash-A");
        SourceEntity src2 = createSource(owner.getId(), "https://registry.example/greenbridge", "hash-B");

        String ev1Id = createEvidence(session, src1.getId(), "page:1", "Contact csr@greenbridge.org");
        String ev1CopyId = createEvidence(session, src1Copy.getId(), "page:1", "Contact csr@greenbridge.org");
        String ev2Id = createEvidence(session, src2.getId(), "section:2", "Official CSR: csr@greenbridge.org");

        // Create claim with ev1 -> UNVERIFIED (1 independent source)
        MvcResult claimRes = mockMvc.perform(post("/api/entities/" + entityId + "/claims")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "predicate", "csr_email",
                                "value", "csr@greenbridge.org",
                                "provenanceType", "SOURCE_BACKED",
                                "evidenceIds", List.of(ev1Id)
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"))
                .andReturn();
        String claimId = objectMapper.readTree(claimRes.getResponse().getContentAsString()).get("id").asText();

        // Attaching duplicate copy (same hash-A) MUST NOT promote to VERIFIED
        mockMvc.perform(post("/api/claims/" + claimId + "/evidence")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "evidenceId", ev1CopyId,
                                "stance", "SUPPORTING"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"));

        // Attaching second independent source (hash-B) promotes to VERIFIED
        mockMvc.perform(post("/api/claims/" + claimId + "/evidence")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "evidenceId", ev2Id,
                                "stance", "SUPPORTING"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

        // Stale claim check
        mockMvc.perform(post("/api/entities/" + entityId + "/claims")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "predicate", "headcount",
                                "value", "120",
                                "provenanceType", "SOURCE_BACKED",
                                "freshUntil", Instant.now().minusSeconds(3600).toString(),
                                "evidenceIds", List.of(ev1Id)
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("STALE"));

        // Contradiction check: another claim on csr_email with a different value
        mockMvc.perform(post("/api/entities/" + entityId + "/claims")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "predicate", "csr_email",
                                "value", "grants@greenbridge.org",
                                "provenanceType", "SOURCE_BACKED",
                                "evidenceIds", List.of(ev2Id)
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("CONTRADICTED"));

        // Source refresh updates evidence hash and re-verifies
        claimService.refreshSourceEvidence(owner.getId(), src1.getId(), "hash-A-updated", Instant.now());
        List<?> updatedClaims = claimService.listClaimsForEntity(owner.getId(), UUID.fromString(entityId));
        assertEquals(3, updatedClaims.size());
    }

    private String createEntity(MockHttpSession session, String name, String domain, String location) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/entities")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "canonicalName", name,
                                "primaryDomain", domain,
                                "locationHint", location
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    private String createEvidence(MockHttpSession session, UUID sourceId, String locator, String excerpt)
            throws Exception {
        MvcResult res = mockMvc.perform(post("/api/evidence")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceId", sourceId,
                                "locator", locator,
                                "excerpt", excerpt,
                                "extractionMethod", "DETERMINISTIC"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    private SourceEntity createSource(UUID ownerId, String url, String hash) {
        SourceEntity src = new SourceEntity(
                UUID.randomUUID(),
                ownerId,
                null,
                null,
                url,
                "example.org",
                SourceType.WEB_PAGE,
                AcquisitionMethod.HTTP,
                SourceStatus.ACQUIRED,
                Instant.now()
        );
        src.setContentHash(hash);
        src.setRetrievedAt(Instant.now());
        return sourceRepository.save(src);
    }

    private MockHttpSession registerSession(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "displayName", "Phase5 Operator",
                                "password", "StrongPass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
