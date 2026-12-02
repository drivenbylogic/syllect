package com.syllect.intelligence.api;

import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.acquisition.http.HttpAcquisitionClient;
import com.syllect.intelligence.acquisition.search.DiscoveryService;
import com.syllect.intelligence.application.AuthService;
import com.syllect.intelligence.infrastructure.persistence.UserEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunRepository;
import com.syllect.intelligence.platform.ai.ModelProfile;
import com.syllect.intelligence.platform.ai.PromptTemplate;
import com.syllect.intelligence.platform.ai.StructuredAiClient;
import com.syllect.intelligence.platform.capability.CapabilityContext;
import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityField;
import com.syllect.intelligence.platform.capability.CapabilityHandler;
import com.syllect.intelligence.platform.capability.CapabilityResult;
import com.syllect.intelligence.platform.policy.GovernanceException;
import com.syllect.intelligence.platform.policy.GovernanceProperties;
import com.syllect.intelligence.platform.workflow.WorkflowRunStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestPropertySource(properties = {
        "syllect.workflow.scheduler-enabled=true",
        "syllect.workflow.poll-interval-ms=50",
        "syllect.workflow.base-retry-delay-ms=40",
        "syllect.workflow.recovery-interval-ms=60000"
})
class Phase9HardeningAndLoadTest {

    @TestConfiguration
    static class LoadTestCapabilityConfig {
        @Bean
        CapabilityHandler phase9NoopCapability() {
            return new CapabilityHandler() {
                @Override
                public CapabilityDescriptor descriptor() {
                    return new CapabilityDescriptor(
                            "test.phase9.noop",
                            "1.0.0",
                            "Fast deterministic capability for load and quota tests",
                            List.of(new CapabilityField("delayMs", CapabilityField.FieldType.INTEGER, false, "Delay ms")),
                            List.of(new CapabilityField("ok", CapabilityField.FieldType.BOOLEAN, true, "OK")),
                            10,
                            1);
                }

                @Override
                public CapabilityResult execute(Map<String, Object> params, CapabilityContext context) {
                    Object delayObj = params.get("delayMs");
                    if (delayObj instanceof Number num && num.longValue() > 0) {
                        try {
                            Thread.sleep(num.longValue());
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                        }
                    }
                    return new CapabilityResult(Map.of("ok", true));
                }
            };
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthService authService;

    @Autowired
    private GovernanceProperties governanceProperties;

    @Autowired
    private HttpAcquisitionClient httpAcquisitionClient;

    @Autowired
    private DiscoveryService discoveryService;

    @Autowired
    private StructuredAiClient structuredAiClient;

    @Autowired
    private WorkflowRunRepository workflowRunRepository;

    @Test
    void securityHeadersCorrelationIdAndActuatorHealthWork() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(header().string("X-Correlation-ID", notNullValue()))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));

        mockMvc.perform(get("/api/health").header("X-Correlation-ID", "corr-test-123"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-ID", "corr-test-123"));
    }

    @Test
    void killSwitchesRejectAiAndAcquisitionCalls() {
        boolean origAi = governanceProperties.isAiEnabled();
        boolean origAcq = governanceProperties.isAcquisitionEnabled();
        try {
            governanceProperties.setAcquisitionEnabled(false);
            GovernanceException acqEx = assertThrows(GovernanceException.class,
                    () -> httpAcquisitionClient.fetch(UUID.randomUUID(), "https://example.com"));
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, acqEx.getStatus());

            GovernanceException discEx = assertThrows(GovernanceException.class,
                    () -> discoveryService.discover(UUID.randomUUID(), UUID.randomUUID(), null, "acme", 5));
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, discEx.getStatus());

            governanceProperties.setAiEnabled(false);
            GovernanceException aiEx = assertThrows(GovernanceException.class,
                    () -> structuredAiClient.execute(
                            UUID.randomUUID(),
                            UUID.randomUUID(),
                            null,
                            "task-1",
                            new PromptTemplate("test-prompt", "v1", ModelProfile.FAST_QUERY, "sys"),
                            ModelProfile.FAST_QUERY,
                            "hello",
                            Map.class,
                            () -> Map.of("fallback", true)));
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, aiEx.getStatus());
        } finally {
            governanceProperties.setAiEnabled(origAi);
            governanceProperties.setAcquisitionEnabled(origAcq);
        }
    }

    @Test
    void activeWorkflowQuotaAndApiRateLimitReturn429() throws Exception {
        MockHttpSession session = registerAndLogin("quota-" + UUID.randomUUID() + "@example.com");
        int origQuota = governanceProperties.getMaxActiveWorkflowsPerUser();
        int origRate = governanceProperties.getApiRateLimitPerMinute();

        try {
            governanceProperties.setMaxActiveWorkflowsPerUser(1);
            String payload = """
                    {
                      "name": "Quota Workflow",
                      "nodes": [
                        {
                          "nodeKey": "wait",
                          "capabilityId": "core.delay",
                          "params": { "delayMs": 300 }
                        }
                      ]
                    }
                    """;

            mockMvc.perform(post("/api/workflows")
                            .session(session)
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isCreated());

            mockMvc.perform(post("/api/workflows")
                            .session(session)
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isTooManyRequests());

            MockHttpSession rateSession = registerAndLogin("rate-" + UUID.randomUUID() + "@example.com");
            governanceProperties.setApiRateLimitPerMinute(2);
            mockMvc.perform(get("/api/workflows").session(rateSession))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/workflows").session(rateSession))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/workflows").session(rateSession))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().string("Retry-After", "60"));
        } finally {
            governanceProperties.setMaxActiveWorkflowsPerUser(origQuota);
            governanceProperties.setApiRateLimitPerMinute(origRate);
        }
    }

    @Test
    void concurrentSmallScaleWorkflowLoadCompletesCleanly() throws Exception {
        MockHttpSession session = registerAndLogin("load-" + UUID.randomUUID() + "@example.com");
        int count = 5;
        ExecutorService pool = Executors.newFixedThreadPool(count);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<UUID>> futures = new ArrayList<>();

        String payload = """
                {
                  "name": "Concurrent Load Workflow",
                  "nodes": [
                    {
                      "nodeKey": "step1",
                      "capabilityId": "core.delay",
                      "params": { "delayMs": 10 }
                    }
                  ]
                }
                """;

        try {
            for (int i = 0; i < count; i++) {
                futures.add(pool.submit(() -> {
                    startGate.await();
                    MvcResult result = mockMvc.perform(post("/api/workflows")
                                    .session(session)
                                    .with(csrf())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(payload))
                            .andExpect(status().isCreated())
                            .andReturn();
                    JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
                    return UUID.fromString(json.get("id").asText());
                }));
            }

            startGate.countDown();
            List<UUID> workflowIds = new ArrayList<>();
            for (Future<UUID> f : futures) {
                workflowIds.add(f.get());
            }

            long deadline = System.currentTimeMillis() + 10_000;
            boolean allCompleted = false;
            while (System.currentTimeMillis() < deadline) {
                allCompleted = workflowIds.stream()
                        .map(id -> workflowRunRepository.findById(id).map(WorkflowRunEntity::getStatus).orElse(null))
                        .allMatch(status -> status == WorkflowRunStatus.COMPLETED);
                if (allCompleted) {
                    break;
                }
                Thread.sleep(50);
            }
            assertTrue(allCompleted, "All 5 concurrent workflows should complete within 10 seconds");
        } finally {
            pool.shutdownNow();
        }
    }

    private MockHttpSession registerAndLogin(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "displayName", "Phase9 User",
                                "password", "StrongPass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
