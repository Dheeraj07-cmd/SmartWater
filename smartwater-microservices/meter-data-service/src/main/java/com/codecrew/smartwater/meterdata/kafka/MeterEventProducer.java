package com.codecrew.smartwater.meterdata.kafka;

import com.codecrew.smartwater.common.event.KafkaTopics;
import com.codecrew.smartwater.common.event.MeterReadingCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class MeterEventProducer {

    private static final Logger logger = LoggerFactory.getLogger(MeterEventProducer.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public MeterEventProducer(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishMeterReadingCreated(MeterReadingCreatedEvent event) {
        String key = String.valueOf(event.getMeterId());
        try {
            kafkaTemplate.send(KafkaTopics.METER_READING_CREATED, key, event).whenComplete((result, ex) -> {
                if (ex != null) {
                    logger.error("Failed to publish meter reading event (meterId={}): {}", key, ex.getMessage());
                } else {
                    logger.info("Published '{}' for meterId={} (consumption={} kL) offset={}",
                            KafkaTopics.METER_READING_CREATED, key, event.getConsumption(),
                            result.getRecordMetadata().offset());
                }
            });
        } catch (Exception ex) {
            logger.warn("Kafka unavailable while publishing meter reading: {}", ex.getMessage());
        }
    }
}