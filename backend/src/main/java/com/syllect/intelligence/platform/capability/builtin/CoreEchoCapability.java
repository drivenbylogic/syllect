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
public class CoreEchoCapability implements CapabilityHandler {

    private static final CapabilityDescriptor DESCRIPTOR = new CapabilityDescriptor(
            "core.echo",
            "1.0.0",
            "Echoes a message and optional metadata for deterministic workflow validation.",
            List.of(
                    new CapabilityField("message", FieldType.STRING, true, "Message to echo"),
                    new CapabilityField("metadata", FieldType.OBJECT, false, "Optional structured metadata")
            ),
            List.of(
                    new CapabilityField("message", FieldType.STRING, true, "Echoed message"),
                    new CapabilityField("nodeKey", FieldType.STRING, true, "Executed node key")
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
        String message = String.valueOf(params.get("message"));
        context.log("Echoing message for node " + context.getNodeKey());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("message", message);
        out.put("nodeKey", context.getNodeKey());
        if (params.containsKey("metadata")) {
            out.put("metadata", params.get("metadata"));
        }
        return new CapabilityResult(out);
    }
}
