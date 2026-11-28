package com.codecrew.smartwater.billing.kafka;

import com.codecrew.smartwater.common.event.BillingCycleClosedEvent;
import com.codecrew.smartwater.common.event.InvoiceGeneratedEvent;
import com.codecrew.smartwater.common.event.KafkaTopics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class BillingEventProducer {

    private static final Logger logger = LoggerFactory.getLogger(BillingEventProducer.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public BillingEventProducer(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishInvoiceGenerated(InvoiceGeneratedEvent event) {
        sendAsync(KafkaTopics.INVOICE_GENERATED, String.valueOf(event.getHouseholdId()), event);
    }

    public void publishBillingCycleClosed(BillingCycleClosedEvent event) {
        sendAsync(KafkaTopics.BILLING_CYCLE_CLOSED, String.valueOf(event.getCycleId()), event);
    }

    private void sendAsync(String topic, String key, Object event) {
        try {
            kafkaTemplate.send(topic, key, event).whenComplete((result, ex) -> {
                if (ex != null) {
                    logger.error("Failed to publish to '{}' (key={}): {}", topic, key, ex.getMessage());
                } else {
                    logger.info("Published '{}' (key={}) offset={}",
                            topic, key, result.getRecordMetadata().offset());
                }
            });
        } catch (Exception ex) {
            logger.warn("Kafka unavailable while publishing to '{}': {}", topic, ex.getMessage());
        }
    }
}