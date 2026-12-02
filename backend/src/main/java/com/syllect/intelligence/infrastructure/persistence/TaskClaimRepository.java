package com.syllect.intelligence.infrastructure.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * PostgreSQL-backed durable queue claiming repository using {@code FOR UPDATE SKIP LOCKED}.
 */
@Repository
public class TaskClaimRepository {

    private static final String SELECT_NEXT_CLAIMABLE = """
            SELECT id
            FROM task_runs
            WHERE status IN ('READY', 'RETRYING')
              AND (next_run_at IS NULL OR next_run_at <= ?)
            ORDER BY created_at ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """;

    private static final String CLAIM_UPDATE = """
            UPDATE task_runs
            SET status = 'RUNNING',
                lease_owner = ?,
                lease_expires_at = ?,
                attempt_count = attempt_count + 1,
                started_at = COALESCE(started_at, ?),
                updated_at = ?
            WHERE id = ?
              AND status IN ('READY', 'RETRYING')
            """;

    private final JdbcTemplate jdbcTemplate;

    public TaskClaimRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Optional<UUID> claimNextTask(String workerId, Instant now, Instant leaseExpiresAt) {
        Timestamp nowTs = Timestamp.from(now);
        List<UUID> ids = jdbcTemplate.query(
                SELECT_NEXT_CLAIMABLE,
                (rs, rowNum) -> rs.getObject("id", UUID.class),
                nowTs
        );
        if (ids.isEmpty()) {
            return Optional.empty();
        }
        UUID taskId = ids.getFirst();
        int updated = jdbcTemplate.update(
                CLAIM_UPDATE,
                workerId,
                Timestamp.from(leaseExpiresAt),
                nowTs,
                nowTs,
                taskId
        );
        return updated == 1 ? Optional.of(taskId) : Optional.empty();
    }
}
