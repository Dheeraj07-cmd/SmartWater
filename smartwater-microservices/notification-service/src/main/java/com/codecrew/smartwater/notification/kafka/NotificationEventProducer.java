package com.codecrew.smartwater.notification.kafka;

import com.codecrew.smartwater.common.event.AnnouncementPublishedEvent;
import com.codecrew.smartwater.common.event.KafkaTopics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventProducer {

    private static final Logger logger = LoggerFactory.getLogger(NotificationEventProducer.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public NotificationEventProducer(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishAnnouncement(AnnouncementPublishedEvent event) {
        String key = String.valueOf(event.getAnnouncementId());
        try {
            kafkaTemplate.send(KafkaTopics.ANNOUNCEMENT_PUBLISHED, key, event).whenComplete((result, ex) -> {
                if (ex != null) {
                    logger.error("Failed to publish '{}' (id={}): {}",
                            KafkaTopics.ANNOUNCEMENT_PUBLISHED, key, ex.getMessage());
                } else {
                    logger.info("Published '{}' (id={}) offset={}",
                            KafkaTopics.ANNOUNCEMENT_PUBLISHED, key, result.getRecordMetadata().offset());
                }
            });
        } catch (Exception ex) {
            logger.warn("Kafka unavailable while publishing announcement: {}", ex.getMessage());
        }
    }
}