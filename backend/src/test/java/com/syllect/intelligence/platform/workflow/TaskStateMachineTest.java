package com.syllect.intelligence.platform.workflow;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TaskStateMachineTest {

    @Test
    void legalTransitionsAreAllowed() {
        assertTrue(TaskStateMachine.canTransition(TaskStatus.PENDING, TaskStatus.READY));
        assertTrue(TaskStateMachine.canTransition(TaskStatus.PENDING, TaskStatus.CANCELLED));
        assertTrue(TaskStateMachine.canTransition(TaskStatus.READY, TaskStatus.RUNNING));
        assertTrue(TaskStateMachine.canTransition(TaskStatus.RUNNING, TaskStatus.COMPLETED));
        assertTrue(TaskStateMachine.canTransition(TaskStatus.RUNNING, TaskStatus.RETRYING));
        assertTrue(TaskStateMachine.canTransition(TaskStatus.RUNNING, TaskStatus.FAILED));
        assertTrue(TaskStateMachine.canTransition(TaskStatus.RETRYING, TaskStatus.RUNNING));
        assertTrue(TaskStateMachine.canTransition(TaskStatus.WAITING_FOR_APPROVAL, TaskStatus.READY));
    }

    @Test
    void terminalStatesCannotTransition() {
        assertTrue(TaskStateMachine.isTerminal(TaskStatus.COMPLETED));
        assertTrue(TaskStateMachine.isTerminal(TaskStatus.FAILED));
        assertTrue(TaskStateMachine.isTerminal(TaskStatus.CANCELLED));
        assertFalse(TaskStateMachine.isTerminal(TaskStatus.RUNNING));

        for (TaskStatus terminal : new TaskStatus[] {TaskStatus.COMPLETED, TaskStatus.FAILED, TaskStatus.CANCELLED}) {
            for (TaskStatus target : TaskStatus.values()) {
                assertFalse(TaskStateMachine.canTransition(terminal, target));
                assertThrows(IllegalStateException.class, () -> TaskStateMachine.assertTransition(terminal, target));
            }
        }
    }

    @Test
    void illegalSkippingTransitionsAreRejected() {
        assertFalse(TaskStateMachine.canTransition(TaskStatus.PENDING, TaskStatus.COMPLETED));
        assertFalse(TaskStateMachine.canTransition(TaskStatus.READY, TaskStatus.COMPLETED));
        assertThrows(IllegalStateException.class,
                () -> TaskStateMachine.assertTransition(TaskStatus.PENDING, TaskStatus.RUNNING));
    }
}
