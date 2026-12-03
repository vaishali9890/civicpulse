package com.civicpulse.config;

import com.civicpulse.kafka.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {
    @Bean NewTopic createdTopic() { return TopicBuilder.name(Topics.CREATED).partitions(1).replicas(1).build(); }
    @Bean NewTopic classifiedTopic() { return TopicBuilder.name(Topics.CLASSIFIED).partitions(1).replicas(1).build(); }

    /** Retry 3 times (1s apart); poison messages go to "<topic>.DLT" instead of blocking the consumer. */
    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> template) {
        return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(template), new FixedBackOff(1000L, 3));
    }
}
