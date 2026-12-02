package com.syllect.intelligence.platform.capability.builtin;

import com.syllect.intelligence.platform.capability.CapabilityContext;
import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityField;
import com.syllect.intelligence.platform.capability.CapabilityField.FieldType;
import com.syllect.intelligence.platform.capability.CapabilityHandler;
import com.syllect.intelligence.platform.capability.CapabilityResult;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class CoreMergeCapability implements CapabilityHandler {

    private static final CapabilityDescriptor DESCRIPTOR = new CapabilityDescriptor(
            "core.merge",
            "1.0.0",
            "Combines upstream dependency outputs into a single structured summary.",
            List.of(
                    new CapabilityField("summary", FieldType.STRING, false, "Optional summary label")
            ),
            List.of(
                    new CapabilityField("upstreamCount", FieldType.INTEGER, true, "Number of upstream outputs merged"),
                    new CapabilityField("upstreamOutputs", FieldType.OBJECT, true, "Merged outputs keyed by nodeKey")
            ),
            15,
            1
    );

    @Override
    public CapabilityDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public CapabilityResult execute(Map<String, Object> params, CapabilityContext context) {
        Map<String, Map<String, Object>> upstream = context.getUpstreamOutputs();
        context.log("Merging " + upstream.size() + " upstream node outputs");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("summary", params.getOrDefault("summary", "Merged upstream results"));
        out.put("upstreamCount", upstream.size());
        out.put("upstreamOutputs", upstream);
        return new CapabilityResult(out);
    }
}
