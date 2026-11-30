package com.codecrew.smartwater.alert.kafka;

import com.codecrew.smartwater.common.event.KafkaTopics;
import com.codecrew.smartwater.common.event.LeakDetectedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class AlertEventProducer {

    private static final Logger logger = LoggerFactory.getLogger(AlertEventProducer.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public AlertEventProducer(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishLeakDetected(LeakDetectedEvent event) {
        String key = String.valueOf(event.getHouseholdId());
        try {
            kafkaTemplate.send(KafkaTopics.LEAK_DETECTED, key, event).whenComplete((result, ex) -> {
                if (ex != null) {
                    logger.error("Failed to publish '{}' (householdId={}): {}",
                            KafkaTopics.LEAK_DETECTED, key, ex.getMessage());
                } else {
                    logger.info("Published '{}' (alertId={}, type={}) offset={}",
                            KafkaTopics.LEAK_DETECTED, event.getAlertId(), event.getAlertType(),
                            result.getRecordMetadata().offset());
                }
            });
        } catch (Exception ex) {
            logger.warn("Kafka unavailable while publishing leak alert: {}", ex.getMessage());
        }
    }
}