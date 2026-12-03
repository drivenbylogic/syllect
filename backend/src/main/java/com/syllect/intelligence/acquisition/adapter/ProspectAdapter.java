package com.syllect.intelligence.acquisition.adapter;

import java.util.List;

public interface ProspectAdapter {

    DiscoveryAdapterType type();

    boolean isConfigured();

    String requiredCredentialHint();

    List<ProspectCandidate> discoverProspects(String query, boolean requireNoWebsite, int limit);
}
