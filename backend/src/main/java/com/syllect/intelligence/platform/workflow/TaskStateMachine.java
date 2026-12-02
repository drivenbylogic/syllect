package com.syllect.intelligence.platform.workflow;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Central state machine for {@link TaskStatus} transitions.
 */
public final class TaskStateMachine {

    private static final Map<TaskStatus, Set<TaskStatus>> LEGAL_TRANSITIONS = new EnumMap<>(TaskStatus.class);
    private static final Set<TaskStatus> TERMINAL_STATES = EnumSet.of(
            TaskStatus.COMPLETED,
            TaskStatus.FAILED,
            TaskStatus.CANCELLED
    );

    static {
        LEGAL_TRANSITIONS.put(TaskStatus.PENDING, EnumSet.of(
                TaskStatus.READY, TaskStatus.WAITING_FOR_APPROVAL, TaskStatus.CANCELLED, TaskStatus.FAILED));
        LEGAL_TRANSITIONS.put(TaskStatus.READY, EnumSet.of(
                TaskStatus.RUNNING, TaskStatus.WAITING_FOR_APPROVAL, TaskStatus.CANCELLED));
        LEGAL_TRANSITIONS.put(TaskStatus.WAITING_FOR_APPROVAL, EnumSet.of(
                TaskStatus.READY, TaskStatus.CANCELLED));
        LEGAL_TRANSITIONS.put(TaskStatus.RUNNING, EnumSet.of(
                TaskStatus.COMPLETED, TaskStatus.RETRYING, TaskStatus.FAILED, TaskStatus.CANCELLED));
        LEGAL_TRANSITIONS.put(TaskStatus.RETRYING, EnumSet.of(
                TaskStatus.RUNNING, TaskStatus.READY, TaskStatus.FAILED, TaskStatus.CANCELLED));
        LEGAL_TRANSITIONS.put(TaskStatus.COMPLETED, EnumSet.noneOf(TaskStatus.class));
        LEGAL_TRANSITIONS.put(TaskStatus.FAILED, EnumSet.noneOf(TaskStatus.class));
        LEGAL_TRANSITIONS.put(TaskStatus.CANCELLED, EnumSet.noneOf(TaskStatus.class));
    }

    private TaskStateMachine() {
    }

    public static boolean canTransition(TaskStatus from, TaskStatus to) {
        if (from == null || to == null) {
            return false;
        }
        return LEGAL_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public static void assertTransition(TaskStatus from, TaskStatus to) {
        if (!canTransition(from, to)) {
            throw new IllegalStateException("Illegal task state transition from " + from + " to " + to);
        }
    }

    public static boolean isTerminal(TaskStatus status) {
        return status != null && TERMINAL_STATES.contains(status);
    }
}
