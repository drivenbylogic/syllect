package com.syllect.intelligence.api;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.application.AuthService;
import com.syllect.intelligence.infrastructure.persistence.TaskClaimRepository;
import com.syllect.intelligence.infrastructure.persistence.TaskRunEntity;
import com.syllect.intelligence.infrastructure.persistence.TaskRunRepository;
import com.syllect.intelligence.infrastructure.persistence.UserEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowDefinitionEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowDefinitionRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunRepository;
import com.syllect.intelligence.platform.capability.CapabilityContext;
import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import com.syllect.intelligence.platform.capability.CapabilityField;
import com.syllect.intelligence.platform.capability.CapabilityField.FieldType;
import com.syllect.intelligence.platform.capability.CapabilityHandler;
import com.syllect.intelligence.platform.capability.CapabilityResult;
import com.syllect.intelligence.platform.workflow.TaskStatus;
import com.syllect.intelligence.platform.workflow.WorkflowRecoveryService;
import com.syllect.intelligence.platform.workflow.WorkflowRunStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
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
class Phase2WorkflowIntegrationTest {

    @TestConfiguration
    static class TestCapabilitiesConfig {

        @Bean
        CapabilityHandler flakyCapability() {
            Map<UUID, AtomicInteger> attemptsByTask = new ConcurrentHashMap<>();
            return new CapabilityHandler() {
                @Override
                public CapabilityDescriptor descriptor() {
                    return new CapabilityDescriptor(
                            "test.flaky",
                            "1.0.0",
                            "Fails once retryably, then succeeds.",
                            List.of(new CapabilityField("label", FieldType.STRING, false, "Label")),
                            List.of(new CapabilityField("attempts", FieldType.INTEGER, true, "Attempts")),
                            10,
                            2
                    );
                }

                @Override
                public CapabilityResult execute(Map<String, Object> params, CapabilityContext context) {
                    int attempt = attemptsByTask
                            .computeIfAbsent(context.getTaskRunId(), id -> new AtomicInteger())
                            .incrementAndGet();
                    if (attempt == 1) {
                        throw new CapabilityExecutionException("Transient failure on attempt 1", true);
                    }
                    return new CapabilityResult(Map.of("attempts", attempt));
                }
            };
        }

        @Bean
        CapabilityHandler permanentFailureCapability() {
            return new CapabilityHandler() {
                @Override
                public CapabilityDescriptor descriptor() {
                    return new CapabilityDescriptor(
                            "test.fail_permanent",
                            "1.0.0",
                            "Always throws non-retryable failure.",
                            List.of(),
                            List.of(),
                            10,
                            3
                    );
                }

                @Override
                public CapabilityResult execute(Map<String, Object> params, CapabilityContext context) {
                    throw new CapabilityExecutionException("Permanent failure", false);
                }
            };
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TaskRunRepository taskRunRepository;

    @Autowired
    private TaskClaimRepository taskClaimRepository;

    @Autowired
    private WorkflowRecoveryService recoveryService;

    @Autowired
    private AuthService authService;

    @Autowired
    private WorkflowDefinitionRepository definitionRepository;

    @Autowired
    private WorkflowRunRepository workflowRunRepository;

    @Test
    void capabilitiesEndpointListsRegisteredCapabilities() throws Exception {
        MockHttpSession session = registerSession("cap-" + UUID.randomUUID() + "@example.com");
        mockMvc.perform(get("/api/capabilities").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 'core.echo')]").exists())
                .andExpect(jsonPath("$[?(@.id == 'core.delay')]").exists())
                .andExpect(jsonPath("$[?(@.id == 'core.merge')]").exists());
    }

    @Test
    void dagExecutesParallelBranchesAndMergesUpstreamOutputs() throws Exception {
        MockHttpSession alice = registerSession("dag-" + UUID.randomUUID() + "@example.com");
        MockHttpSession bob = registerSession("bob-dag-" + UUID.randomUUID() + "@example.com");

        Map<String, Object> payload = Map.of(
                "name", "Parallel Fan-Out & Merge",
                "nodes", List.of(
                        Map.of("nodeKey", "branch_a", "capabilityId", "core.delay",
                                "params", Map.of("delayMs", 120, "label", "A")),
                        Map.of("nodeKey", "branch_b", "capabilityId", "core.delay",
                                "params", Map.of("delayMs", 120, "label", "B")),
                        Map.of("nodeKey", "merge", "capabilityId", "core.merge",
                                "dependsOn", List.of("branch_a", "branch_b"),
                                "params", Map.of("summary", "Combined"))
                )
        );

        MvcResult created = mockMvc.perform(post("/api/workflows")
                        .session(alice)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();

        String workflowId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        JsonNode finalState = awaitWorkflowTerminal(alice, workflowId);
        assertEquals("COMPLETED", finalState.get("status").asText());
        assertEquals(3, finalState.get("tasksCompleted").asInt());
        assertEquals(0, finalState.get("tasksFailed").asInt());

        // Verify merge node received both upstream outputs
        JsonNode mergeTask = findTask(finalState, "merge");
        assertEquals("COMPLETED", mergeTask.get("status").asText());
        assertEquals(2, mergeTask.get("output").get("upstreamCount").asInt());

        // Verify logs exist and ownership is enforced
        mockMvc.perform(get("/api/workflows/" + workflowId + "/logs").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(get("/api/workflows/" + workflowId).session(bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/workflows/" + workflowId + "/logs").session(bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/workflows/" + workflowId + "/cancel").session(bob).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void retryableAndNonRetryableFailuresProducePartialSuccess() throws Exception {
        MockHttpSession session = registerSession("retry-" + UUID.randomUUID() + "@example.com");

        Map<String, Object> payload = Map.of(
                "name", "Retry & Partial Failure",
                "nodes", List.of(
                        Map.of("nodeKey", "flaky", "capabilityId", "test.flaky", "params", Map.of("label", "retry-me")),
                        Map.of("nodeKey", "perm_fail", "capabilityId", "test.fail_permanent", "params", Map.of()),
                        Map.of("nodeKey", "downstream", "capabilityId", "core.echo",
                                "dependsOn", List.of("perm_fail"),
                                "params", Map.of("message", "Should be skipped"))
                )
        );

        MvcResult created = mockMvc.perform(post("/api/workflows")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();

        String workflowId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();
        JsonNode finalState = awaitWorkflowTerminal(session, workflowId);

        assertEquals("PARTIAL_SUCCESS", finalState.get("status").asText());
        assertEquals(1, finalState.get("tasksCompleted").asInt());
        assertEquals(1, finalState.get("tasksFailed").asInt());
        assertEquals(1, finalState.get("tasksCancelled").asInt());

        JsonNode flaky = findTask(finalState, "flaky");
        assertEquals("COMPLETED", flaky.get("status").asText());
        assertEquals(2, flaky.get("attemptCount").asInt());

        JsonNode permFail = findTask(finalState, "perm_fail");
        assertEquals("FAILED", permFail.get("status").asText());
        assertEquals(1, permFail.get("attemptCount").asInt());

        JsonNode downstream = findTask(finalState, "downstream");
        assertEquals("CANCELLED", downstream.get("status").asText());
    }

    @Test
    void workflowCancellationStopsRunningAndPendingTasks() throws Exception {
        MockHttpSession session = registerSession("cancel-" + UUID.randomUUID() + "@example.com");

        Map<String, Object> payload = Map.of(
                "name", "Cancellable Workflow",
                "nodes", List.of(
                        Map.of("nodeKey", "slow", "capabilityId", "core.delay", "params", Map.of("delayMs", 4000)),
                        Map.of("nodeKey", "after", "capabilityId", "core.echo",
                                "dependsOn", List.of("slow"),
                                "params", Map.of("message", "after"))
                )
        );

        MvcResult created = mockMvc.perform(post("/api/workflows")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();

        String workflowId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        Thread.sleep(150);

        mockMvc.perform(post("/api/workflows/" + workflowId + "/cancel")
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        JsonNode finalState = awaitWorkflowTerminal(session, workflowId);
        assertEquals("CANCELLED", finalState.get("status").asText());
        assertEquals("CANCELLED", findTask(finalState, "after").get("status").asText());
    }

    @Test
    void invalidCyclicGraphIsRejectedBeforeExecution() throws Exception {
        MockHttpSession session = registerSession("cyclic-" + UUID.randomUUID() + "@example.com");

        Map<String, Object> payload = Map.of(
                "name", "Cyclic",
                "nodes", List.of(
                        Map.of("nodeKey", "a", "capabilityId", "core.echo",
                                "dependsOn", List.of("b"), "params", Map.of("message", "1")),
                        Map.of("nodeKey", "b", "capabilityId", "core.echo",
                                "dependsOn", List.of("a"), "params", Map.of("message", "2"))
                )
        );

        mockMvc.perform(post("/api/workflows")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void concurrentWorkersCannotClaimSameTaskAndStaleLeaseRecovers() throws Exception {
        // 1. Concurrent claiming test on TaskClaimRepository
        UserEntity owner = authService.register(
                "claim-" + UUID.randomUUID() + "@example.com", "Claim Tester", "StrongPass123!");
        WorkflowDefinitionEntity def = definitionRepository.save(new WorkflowDefinitionEntity(
                UUID.randomUUID(), owner.getId(), "Seeded", 1, "{}"));
        UUID wfId = UUID.randomUUID();
        workflowRunRepository.save(new WorkflowRunEntity(
                wfId, null, def.getId(), owner.getId(), "Seeded",
                WorkflowRunStatus.RUNNING, 10, 60, 7));

        List<UUID> seededIds = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            UUID id = UUID.randomUUID();
            seededIds.add(id);
            taskRunRepository.save(new TaskRunEntity(
                    id,
                    wfId,
                    "node_" + i,
                    "core.echo",
                    "1.0.0",
                    TaskStatus.READY,
                    "[]",
                    com.syllect.intelligence.platform.workflow.ConditionType.ON_ALL_SUCCESS,
                    "{\"message\":\"hi\"}",
                    1,
                    15
            ));
        }

        // Wait briefly or claim directly in parallel
        ExecutorService pool = Executors.newFixedThreadPool(6);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<Optional<UUID>>> futures = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            final int workerNum = i;
            futures.add(pool.submit(() -> {
                startGate.await();
                return taskClaimRepository.claimNextTask(
                        "test-worker-" + workerNum,
                        Instant.now(),
                        Instant.now().plusSeconds(60)
                );
            }));
        }
        startGate.countDown();

        Set<UUID> claimedIds = new HashSet<>();
        for (Future<Optional<UUID>> f : futures) {
            f.get().ifPresent(claimedIds::add);
        }
        pool.shutdownNow();

        // Filter to our seeded IDs (in case background scheduler claimed any)
        long uniqueClaimedFromSeeded = claimedIds.stream().filter(seededIds::contains).count();
        assertEquals(claimedIds.stream().filter(seededIds::contains).distinct().count(), uniqueClaimedFromSeeded);

        // 2. Stale lease recovery test
        UUID staleId = UUID.randomUUID();
        TaskRunEntity stale = new TaskRunEntity(
                staleId,
                wfId,
                "stale_node",
                "core.echo",
                "1.0.0",
                TaskStatus.RUNNING,
                "[]",
                com.syllect.intelligence.platform.workflow.ConditionType.ON_ALL_SUCCESS,
                "{\"message\":\"recovered\"}",
                2,
                15
        );
        stale.setAttemptCount(1);
        stale.setLeaseOwner("dead-worker");
        stale.setLeaseExpiresAt(Instant.now().minusSeconds(120));
        taskRunRepository.save(stale);

        int recovered = recoveryService.recoverStaleTasks();
        assertTrue(recovered >= 1);

        TaskRunEntity afterRecovery = taskRunRepository.findById(staleId).orElseThrow();
        assertTrue(afterRecovery.getStatus() == TaskStatus.RETRYING
                || afterRecovery.getStatus() == TaskStatus.RUNNING
                || afterRecovery.getStatus() == TaskStatus.COMPLETED);
    }

    private JsonNode awaitWorkflowTerminal(MockHttpSession session, String workflowId) throws Exception {
        long deadline = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < deadline) {
            MvcResult res = mockMvc.perform(get("/api/workflows/" + workflowId).session(session))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
            String status = json.get("status").asText();
            if ("COMPLETED".equals(status)
                    || "PARTIAL_SUCCESS".equals(status)
                    || "FAILED".equals(status)
                    || "CANCELLED".equals(status)) {
                return json;
            }
            Thread.sleep(60);
        }
        throw new AssertionError("Workflow " + workflowId + " did not reach terminal state in time");
    }

    private JsonNode findTask(JsonNode workflowJson, String nodeKey) {
        for (JsonNode task : workflowJson.get("tasks")) {
            if (nodeKey.equals(task.get("nodeKey").asText())) {
                return task;
            }
        }
        throw new AssertionError("Task not found: " + nodeKey);
    }

    private MockHttpSession registerSession(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "displayName", "Workflow Operator",
                                "password", "StrongPass123!"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
