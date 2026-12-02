package com.syllect.intelligence.acquisition.browser;

import java.util.UUID;

public interface BrowserAcquisitionClient {

    BrowserFetchResult fetch(UUID workflowRunId, String url);
}
