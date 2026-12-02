package com.syllect.intelligence.acquisition.http;

import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;

/**
 * Enforces per-domain concurrency limits, minimum inter-request delay, and per-run domain request budgets.
 */
@Service
public class DomainThrottleService {

    private final AcquisitionProperties properties;
    private final ConcurrentHashMap<String, Semaphore> domainSemaphores = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicLong> lastRequestAtByDomain = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicInteger> runDomainCounts = new ConcurrentHashMap<>();

    public DomainThrottleService(AcquisitionProperties properties) {
        this.properties = properties;
    }

    public Permit acquire(UUID workflowRunId, String domain) {
        String budgetKey = (workflowRunId != null ? workflowRunId.toString() : "global") + ":" + domain;
        AtomicInteger counter = runDomainCounts.computeIfAbsent(budgetKey, k -> new AtomicInteger(0));
        int count = counter.incrementAndGet();
        if (count > properties.getMaxRequestsPerDomainPerRun()) {
            counter.decrementAndGet();
            throw new CapabilityExecutionException(
                    "Per-run domain request budget exceeded for domain: " + domain, false);
        }

        Semaphore semaphore = domainSemaphores.computeIfAbsent(
                domain, d -> new Semaphore(Math.max(1, properties.getMaxConcurrentPerDomain())));
        try {
            semaphore.acquire();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            counter.decrementAndGet();
            throw new CapabilityExecutionException("Interrupted while waiting for domain slot: " + domain, false, e);
        }

        try {
            enforceDelay(domain);
        } catch (RuntimeException ex) {
            semaphore.release();
            throw ex;
        }
        return () -> semaphore.release();
    }

    private void enforceDelay(String domain) {
        long minDelay = properties.getMinDomainDelayMs();
        if (minDelay <= 0) {
            return;
        }
        AtomicLong lastTime = lastRequestAtByDomain.computeIfAbsent(domain, d -> new AtomicLong(0));
        synchronized (lastTime) {
            long now = System.currentTimeMillis();
            long elapsed = now - lastTime.get();
            if (elapsed < minDelay) {
                try {
                    Thread.sleep(minDelay - elapsed);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new CapabilityExecutionException("Interrupted during domain rate limit delay", false, e);
                }
            }
            lastTime.set(System.currentTimeMillis());
        }
    }

    public interface Permit extends AutoCloseable {
        @Override
        void close();
    }
}
