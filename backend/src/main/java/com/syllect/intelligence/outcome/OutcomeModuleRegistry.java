package com.syllect.intelligence.outcome;

import com.syllect.intelligence.application.BadRequestException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class OutcomeModuleRegistry {

    private final Map<String, OutcomeModule> modules = new LinkedHashMap<>();

    public OutcomeModuleRegistry(List<OutcomeModule> moduleList) {
        for (OutcomeModule module : moduleList) {
            String id = module.descriptor().id();
            if (modules.containsKey(id)) {
                throw new IllegalStateException("Duplicate outcome module ID: " + id);
            }
            modules.put(id, module);
        }
    }

    public OutcomeModule getRequired(String moduleId) {
        return find(moduleId)
                .orElseThrow(() -> new BadRequestException("Unsupported outcome module: " + moduleId));
    }

    public Optional<OutcomeModule> find(String moduleId) {
        if (moduleId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(modules.get(moduleId.trim().toLowerCase()));
    }

    public Collection<OutcomeModuleDescriptor> listDescriptors() {
        return modules.values().stream()
                .map(OutcomeModule::descriptor)
                .toList();
    }
}
