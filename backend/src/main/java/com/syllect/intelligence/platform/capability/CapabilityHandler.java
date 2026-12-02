package com.syllect.intelligence.platform.capability;

import java.util.Map;

public interface CapabilityHandler {

    CapabilityDescriptor descriptor();

    CapabilityResult execute(Map<String, Object> params, CapabilityContext context);
}
