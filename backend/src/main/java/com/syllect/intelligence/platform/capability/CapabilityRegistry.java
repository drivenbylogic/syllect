package com.syllect.intelligence.platform.capability;

import com.syllect.intelligence.platform.capability.CapabilityField.FieldType;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class CapabilityRegistry {

    private final Map<String, CapabilityHandler> handlers = new LinkedHashMap<>();

    public CapabilityRegistry(List<CapabilityHandler> capabilityHandlers) {
        for (CapabilityHandler handler : capabilityHandlers) {
            String id = handler.descriptor().id();
            if (handlers.containsKey(id)) {
                throw new IllegalStateException("Duplicate capability ID registered: " + id);
            }
            handlers.put(id, handler);
        }
    }

    public Optional<CapabilityHandler> find(String capabilityId) {
        if (capabilityId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(handlers.get(capabilityId));
    }

    public Collection<CapabilityDescriptor> listDescriptors() {
        return handlers.values().stream()
                .map(CapabilityHandler::descriptor)
                .toList();
    }

    public List<String> validateParams(String capabilityId, Map<String, Object> params) {
        CapabilityHandler handler = handlers.get(capabilityId);
        if (handler == null) {
            return List.of("Unknown capability: " + capabilityId);
        }

        Map<String, Object> safeParams = params == null ? Map.of() : params;
        List<CapabilityField> schema = handler.descriptor().inputSchema();
        Set<String> allowedKeys = schema.stream().map(CapabilityField::name).collect(Collectors.toSet());

        java.util.ArrayList<String> errors = new java.util.ArrayList<>();
        for (String key : safeParams.keySet()) {
            if (!allowedKeys.contains(key)) {
                errors.add("Unsupported parameter '" + key + "' for capability '" + capabilityId + "'");
            }
        }

        for (CapabilityField field : schema) {
            Object value = safeParams.get(field.name());
            if (value == null) {
                if (field.required()) {
                    errors.add("Missing required parameter '" + field.name() + "' for capability '" + capabilityId + "'");
                }
                continue;
            }
            if (!matchesType(value, field.type())) {
                errors.add("Parameter '" + field.name() + "' must be of type " + field.type()
                        + " for capability '" + capabilityId + "'");
            }
        }
        return errors;
    }

    private boolean matchesType(Object value, FieldType type) {
        return switch (type) {
            case STRING -> value instanceof String;
            case INTEGER -> value instanceof Integer || value instanceof Long;
            case BOOLEAN -> value instanceof Boolean;
            case OBJECT -> value instanceof Map<?, ?>;
            case ARRAY -> value instanceof List<?>;
        };
    }
}
