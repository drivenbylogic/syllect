package com.syllect.intelligence.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
class Phase1ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void unauthenticatedRequestsAreBlocked() throws Exception {
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/runs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/outcome-profiles")).andExpect(status().isUnauthorized());
    }

    @Test
    void registerLoginMeAndLogoutLifecycle() throws Exception {
        String email = "alice-" + UUID.randomUUID() + "@example.com";

        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "displayName", "Alice Operator",
                                "password", "StrongPass123!"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.displayName").value("Alice Operator"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) registerResult.getRequest().getSession(false);

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email.toLowerCase()));

        // Duplicate registration (case-insensitive) is rejected with 409
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email.toUpperCase(),
                                "displayName", "Alice Two",
                                "password", "StrongPass123!"
                        ))))
                .andExpect(status().isConflict());

        // Logout invalidates session
        mockMvc.perform(post("/api/auth/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());

        // Wrong password returns 401
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "WrongPassword!"
                        ))))
                .andExpect(status().isUnauthorized());

        // Valid login restores session
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "StrongPass123!"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Alice Operator"))
                .andReturn();

        MockHttpSession newSession = (MockHttpSession) loginResult.getRequest().getSession(false);
        mockMvc.perform(get("/api/auth/me").session(newSession))
                .andExpect(status().isOk());
    }

    @Test
    void projectCrudRunsAndOwnershipIsolation() throws Exception {
        MockHttpSession aliceSession = registerAndGetSession("alice-crud-" + UUID.randomUUID() + "@example.com", "Alice");
        MockHttpSession bobSession = registerAndGetSession("bob-crud-" + UUID.randomUUID() + "@example.com", "Bob");

        // CSRF is enforced for authenticated mutating requests
        mockMvc.perform(post("/api/projects")
                        .session(aliceSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "No CSRF Project",
                                "objective", "Should fail without CSRF token"
                        ))))
                .andExpect(status().isForbidden());

        // Validation error returns 400 with fieldErrors
        mockMvc.perform(post("/api/projects")
                        .session(aliceSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "",
                                "objective", "x"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.objective").isNotEmpty());

        // Create project as Alice
        MvcResult createProjectResult = mockMvc.perform(post("/api/projects")
                        .session(aliceSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Local SaaS Prospecting",
                                "description", "Target mid-size logistics firms",
                                "objective", "Identify logistics companies needing modern web portals"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        JsonNode projectJson = objectMapper.readTree(createProjectResult.getResponse().getContentAsString());
        String projectId = projectJson.get("id").asText();

        // List projects for Alice
        mockMvc.perform(get("/api/projects").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(projectId));

        // Update project as Alice (archive it)
        mockMvc.perform(put("/api/projects/" + projectId)
                        .session(aliceSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Local SaaS Prospecting v2",
                                "description", "Updated description",
                                "objective", "Identify logistics companies needing modern web portals",
                                "status", "ARCHIVED"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Local SaaS Prospecting v2"))
                .andExpect(jsonPath("$.status").value("ARCHIVED"));

        // Status filtering
        mockMvc.perform(get("/api/projects?status=ACTIVE").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));
        mockMvc.perform(get("/api/projects?status=ARCHIVED").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)));

        // Outcome profiles endpoint
        mockMvc.perform(get("/api/outcome-profiles").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // Create research run (blank objective falls back to project objective)
        MvcResult createRunResult = mockMvc.perform(post("/api/projects/" + projectId + "/runs")
                        .session(aliceSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "objective", "",
                                "outcomeProfile", "commercial-prospecting"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PLANNED"))
                .andExpect(jsonPath("$.outcomeProfile").value("commercial-prospecting"))
                .andExpect(jsonPath("$.objective").value("Identify logistics companies needing modern web portals"))
                .andReturn();

        String runId = objectMapper.readTree(createRunResult.getResponse().getContentAsString()).get("id").asText();

        // Invalid outcome profile returns 400
        mockMvc.perform(post("/api/projects/" + projectId + "/runs")
                        .session(aliceSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "objective", "Custom objective",
                                "outcomeProfile", "unknown-profile"
                        ))))
                .andExpect(status().isBadRequest());

        // List runs by project and across all projects
        mockMvc.perform(get("/api/projects/" + projectId + "/runs").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)));
        mockMvc.perform(get("/api/runs").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)));
        mockMvc.perform(get("/api/runs/" + runId).session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(runId));

        // Ownership isolation: Bob cannot read/modify/delete Alice's project or runs
        mockMvc.perform(get("/api/projects").session(bobSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));
        mockMvc.perform(get("/api/projects/" + projectId).session(bobSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/projects/" + projectId)
                        .session(bobSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Hijacked",
                                "objective", "Hijacked objective"
                        ))))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/projects/" + projectId)
                        .session(bobSession)
                        .with(csrf()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects/" + projectId + "/runs").session(bobSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/projects/" + projectId + "/runs")
                        .session(bobSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "objective", "Hijacked run",
                                "outcomeProfile", "general-research"
                        ))))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/runs/" + runId).session(bobSession))
                .andExpect(status().isNotFound());

        // Alice deletes her project -> 204, subsequent GET -> 404
        mockMvc.perform(delete("/api/projects/" + projectId)
                        .session(aliceSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/projects/" + projectId).session(aliceSession))
                .andExpect(status().isNotFound());
    }

    private MockHttpSession registerAndGetSession(String email, String displayName) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "displayName", displayName,
                                "password", "StrongPass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
