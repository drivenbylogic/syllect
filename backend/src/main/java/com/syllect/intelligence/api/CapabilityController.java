package com.syllect.intelligence.api;

import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityRegistry;
import java.util.Collection;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/capabilities")
public class CapabilityController {

    private final CapabilityRegistry capabilityRegistry;

    public CapabilityController(CapabilityRegistry capabilityRegistry) {
        this.capabilityRegistry = capabilityRegistry;
    }

    @GetMapping
    public Collection<CapabilityDescriptor> list() {
        return capabilityRegistry.listDescriptors();
    }
}
