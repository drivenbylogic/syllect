package com.syllect.intelligence.outcome;

import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec;
import java.util.Map;

public interface OutcomeModule {

    OutcomeModuleDescriptor descriptor();

    void validateInputs(Map<String, Object> inputs);

    WorkflowDefinitionSpec buildWorkflowTemplate(String objective, Map<String, Object> inputs);

    OutcomeEvaluationResult evaluate(OutcomeContext context);
}
