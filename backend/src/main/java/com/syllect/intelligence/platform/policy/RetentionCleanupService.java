package com.syllect.intelligence.platform.policy;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Periodically prunes expired workflow execution logs according to configured retention policy.
 */
@Service
public class RetentionCleanupService {

    private static final Logger log = LoggerFactory.getLogger(RetentionCleanupService.class);

    private final GovernanceProperties properties;
    private final JdbcTemplate jdbcTemplate;

    public RetentionCleanupService(GovernanceProperties properties, JdbcTemplate jdbcTemplate) {
        this.properties = properties;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public int purgeExpiredLogs() {
        int days = Math.max(1, properties.getExecutionLogRetentionDays());
        Instant cutoff = Instant.now().minus(days, ChronoUnit.DAYS);
        int deleted = jdbcTemplate.update(
                "DELETE FROM workflow_execution_logs WHERE created_at < ?",
                Timestamp.from(cutoff)
        );
        if (deleted > 0) {
            log.info("Purged {} expired workflow execution log(s) older than {} days", deleted, days);
        }
        return deleted;
    }
}
