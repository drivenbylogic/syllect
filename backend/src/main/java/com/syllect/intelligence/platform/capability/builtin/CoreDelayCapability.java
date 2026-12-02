package com.syllect.intelligence.platform.capability.builtin;

import com.syllect.intelligence.platform.capability.CapabilityContext;
import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import com.syllect.intelligence.platform.capability.CapabilityField;
import com.syllect.intelligence.platform.capability.CapabilityField.FieldType;
import com.syllect.intelligence.platform.capability.CapabilityHandler;
import com.syllect.intelligence.platform.capability.CapabilityResult;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class CoreDelayCapability implements CapabilityHandler {

    private static final int MAX_DELAY_MS = 10_000;

    private static final CapabilityDescriptor DESCRIPTOR = new CapabilityDescriptor(
            "core.delay",
            "1.0.0",
            "Waits for a bounded duration (1-10000 ms) while honoring cancellation.",
            List.of(
                    new CapabilityField("delayMs", FieldType.INTEGER, true, "Delay in milliseconds (1-10000)"),
                    new CapabilityField("label", FieldType.STRING, false, "Optional label")
            ),
            List.of(
                    new CapabilityField("waitedMs", FieldType.INTEGER, true, "Elapsed wait duration")
            ),
            30,
            1
    );

    @Override
    public CapabilityDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public CapabilityResult execute(Map<String, Object> params, CapabilityContext context) {
        long delayMs = ((Number) params.get("delayMs")).longValue();
        if (delayMs < 1 || delayMs > MAX_DELAY_MS) {
            throw new CapabilityExecutionException("delayMs must be between 1 and " + MAX_DELAY_MS, false);
        }

        context.log("Waiting " + delayMs + "ms");
        long remaining = delayMs;
        long step = 50L;
        while (remaining > 0) {
            if (context.isCancelled()) {
                throw new CapabilityExecutionException("Task cancelled during delay", false);
            }
            long sleep = Math.min(remaining, step);
            try {
                Thread.sleep(sleep);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new CapabilityExecutionException("Task interrupted during delay", false, e);
            }
            remaining -= sleep;
        }
        return new CapabilityResult(Map.of(
                "waitedMs", delayMs,
                "label", params.getOrDefault("label", context.getNodeKey())
        ));
    }
}
