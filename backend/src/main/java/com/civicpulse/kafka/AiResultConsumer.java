package com.civicpulse.kafka;

import com.civicpulse.service.ComplaintService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class AiResultConsumer {
    private final ObjectMapper mapper;
    private final ComplaintService service;

    public AiResultConsumer(ObjectMapper mapper, ComplaintService service) {
        this.mapper = mapper;
        this.service = service;
    }

    /** Exceptions here trigger retry, then the dead-letter topic (see KafkaConfig). */
    @KafkaListener(topics = Topics.CLASSIFIED)
    public void onClassified(String payload) throws Exception {
        JsonNode n = mapper.readTree(payload);
        service.applyAiResult(n.get("complaintId").asLong(),
                n.get("category").asText(), n.get("priority").asText(), n.get("confidence").asDouble());
    }
}
