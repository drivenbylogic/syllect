package com.syllect.intelligence.platform.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.infrastructure.persistence.AiEvaluationEntity;
import com.syllect.intelligence.infrastructure.persistence.AiEvaluationRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiEvaluatorService {

    private final AiEvaluationRepository evaluationRepository;
    private final ObjectMapper objectMapper;

    public AiEvaluatorService(AiEvaluationRepository evaluationRepository, ObjectMapper objectMapper) {
        this.evaluationRepository = evaluationRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AiEvaluationEntity recordEvaluation(
            UUID ownerId,
            UUID workflowRunId,
            String evaluationType,
            double score,
            boolean passed,
            Map<String, Object> details) {
        return evaluationRepository.save(new AiEvaluationEntity(
                UUID.randomUUID(),
                ownerId,
                workflowRunId,
                evaluationType,
                Math.max(0.0, Math.min(1.0, score)),
                passed,
                toJson(details != null ? details : Map.of())
        ));
    }

    @Transactional(readOnly = true)
    public List<AiEvaluationEntity> listRecent(UUID ownerId) {
        return evaluationRepository.findTop25ByOwnerIdOrderByCreatedAtDesc(ownerId);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }
}
