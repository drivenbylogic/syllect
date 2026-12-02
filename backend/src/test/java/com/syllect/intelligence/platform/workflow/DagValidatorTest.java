package com.syllect.intelligence.platform.workflow;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.syllect.intelligence.application.BadRequestException;
import com.syllect.intelligence.platform.capability.CapabilityRegistry;
import com.syllect.intelligence.platform.capability.builtin.CoreEchoCapability;
import com.syllect.intelligence.platform.capability.builtin.CoreMergeCapability;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec.WorkflowNodeSpec;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DagValidatorTest {

    private DagValidator validator;

    @BeforeEach
    void setUp() {
        CapabilityRegistry registry = new CapabilityRegistry(List.of(
                new CoreEchoCapability(),
                new CoreMergeCapability()
        ));
        validator = new DagValidator(registry);
    }

    @Test
    void validDagPasses() {
        WorkflowDefinitionSpec spec = new WorkflowDefinitionSpec(
                "Valid DAG",
                1,
                List.of(
                        new WorkflowNodeSpec("a", "core.echo", Map.of("message", "hi"), List.of(), null, null, null, null),
                        new WorkflowNodeSpec("b", "core.merge", Map.of(), List.of("a"), ConditionType.ON_ALL_SUCCESS, 10, 1, false)
                ),
                2,
                60
        );
        assertDoesNotThrow(() -> validator.validate(spec));
    }

    @Test
    void unknownCapabilityIsRejected() {
        WorkflowDefinitionSpec spec = new WorkflowDefinitionSpec(
                "Bad Cap",
                1,
                List.of(new WorkflowNodeSpec("a", "unknown.cap", Map.of(), List.of(), null, null, null, null)),
                null,
                null
        );
        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validate(spec));
        assertTrue(ex.getMessage().contains("unknown capability"));
    }

    @Test
    void invalidParamsAreRejected() {
        WorkflowDefinitionSpec spec = new WorkflowDefinitionSpec(
                "Bad Params",
                1,
                List.of(new WorkflowNodeSpec("a", "core.echo", Map.of("extra", 123), List.of(), null, null, null, null)),
                null,
                null
        );
        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validate(spec));
        assertTrue(ex.getMessage().contains("Unsupported parameter"));
        assertTrue(ex.getMessage().contains("Missing required parameter 'message'"));
    }

    @Test
    void cycleIsRejected() {
        WorkflowDefinitionSpec spec = new WorkflowDefinitionSpec(
                "Cyclic",
                1,
                List.of(
                        new WorkflowNodeSpec("a", "core.echo", Map.of("message", "1"), List.of("b"), null, null, null, null),
                        new WorkflowNodeSpec("b", "core.echo", Map.of("message", "2"), List.of("a"), null, null, null, null)
                ),
                null,
                null
        );
        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validate(spec));
        assertTrue(ex.getMessage().contains("cycle"));
    }

    @Test
    void selfDependencyAndMissingDependencyAreRejected() {
        WorkflowDefinitionSpec spec = new WorkflowDefinitionSpec(
                "Bad Deps",
                1,
                List.of(
                        new WorkflowNodeSpec("a", "core.echo", Map.of("message", "1"), List.of("a", "missing"), null, null, null, null)
                ),
                null,
                null
        );
        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validate(spec));
        assertTrue(ex.getMessage().contains("cannot depend on itself"));
        assertTrue(ex.getMessage().contains("unknown node 'missing'"));
    }
}
