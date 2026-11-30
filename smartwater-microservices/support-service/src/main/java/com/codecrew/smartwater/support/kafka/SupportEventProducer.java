package com.codecrew.smartwater.support.kafka;

import com.codecrew.smartwater.common.event.KafkaTopics;
import com.codecrew.smartwater.common.event.TicketCreatedEvent;
import com.codecrew.smartwater.common.event.TicketStatusUpdatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class SupportEventProducer {

    private static final Logger logger = LoggerFactory.getLogger(SupportEventProducer.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public SupportEventProducer(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishTicketCreated(TicketCreatedEvent event) {
        String key = String.valueOf(event.getTicketId());
        try {
            kafkaTemplate.send(KafkaTopics.TICKET_CREATED, key, event).whenComplete((result, ex) -> {
                if (ex != null) {
                    logger.error("Failed to publish '{}' (ticketId={}): {}",
                            KafkaTopics.TICKET_CREATED, key, ex.getMessage());
                } else {
                    logger.info("Published '{}' (ticketId={}, issueType={}) offset={}",
                            KafkaTopics.TICKET_CREATED, key, event.getIssueType(),
                            result.getRecordMetadata().offset());
                }
            });
        } catch (Exception ex) {
            logger.warn("Kafka unavailable while publishing ticket event: {}", ex.getMessage());
        }
    }

    public void publishTicketStatusUpdated(TicketStatusUpdatedEvent event) {
        String key = String.valueOf(event.getTicketId());
        try {
            kafkaTemplate.send(KafkaTopics.TICKET_STATUS_UPDATED, key, event).whenComplete((result, ex) -> {
                if (ex != null) {
                    logger.error("Failed to publish '{}' (ticketId={}): {}",
                            KafkaTopics.TICKET_STATUS_UPDATED, key, ex.getMessage());
                } else {
                    logger.info("Published '{}' (ticketId={}, status={}) offset={}",
                            KafkaTopics.TICKET_STATUS_UPDATED, key, event.getNewStatus(),
                            result.getRecordMetadata().offset());
                }
            });
        } catch (Exception ex) {
            logger.warn("Kafka unavailable while publishing ticket status update: {}", ex.getMessage());
        }
    }
}