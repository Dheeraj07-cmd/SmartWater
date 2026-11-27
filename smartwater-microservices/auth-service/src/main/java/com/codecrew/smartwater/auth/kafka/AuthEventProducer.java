package com.codecrew.smartwater.auth.kafka;

import com.codecrew.smartwater.common.event.KafkaTopics;
import com.codecrew.smartwater.common.event.PasswordResetRequestedEvent;
import com.codecrew.smartwater.common.event.UserRegisteredEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class AuthEventProducer {

    private static final Logger logger = LoggerFactory.getLogger(AuthEventProducer.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public AuthEventProducer(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishUserRegistered(UserRegisteredEvent event) {
        sendAsync(KafkaTopics.USER_REGISTERED, String.valueOf(event.getUserId()), event);
    }

    public void publishPasswordResetRequested(PasswordResetRequestedEvent event) {
        sendAsync(KafkaTopics.PASSWORD_RESET_REQUESTED, String.valueOf(event.getUserId()), event);
    }

    private void sendAsync(String topic, String key, Object event) {
        try {
            kafkaTemplate.send(topic, key, event).whenComplete((result, ex) -> {
                if (ex != null) {
                    logger.error("Failed to publish event to topic '{}' (key={}): {}", topic, key, ex.getMessage());
                } else {
                    logger.info("Published event to topic '{}' partition={} offset={}",
                            topic,
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset());
                }
            });
        } catch (Exception ex) {
            logger.warn("Kafka unavailable while publishing to '{}': {}", topic, ex.getMessage());
        }
    }
}