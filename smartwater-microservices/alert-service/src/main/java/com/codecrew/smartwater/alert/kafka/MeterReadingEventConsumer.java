package com.codecrew.smartwater.alert.kafka;

import com.codecrew.smartwater.alert.service.AlertEngineService;
import com.codecrew.smartwater.common.event.KafkaTopics;
import com.codecrew.smartwater.common.event.MeterReadingCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class MeterReadingEventConsumer {

    private static final Logger logger = LoggerFactory.getLogger(MeterReadingEventConsumer.class);

    private final AlertEngineService alertEngineService;

    public MeterReadingEventConsumer(AlertEngineService alertEngineService) {
        this.alertEngineService = alertEngineService;
    }

    @KafkaListener(topics = KafkaTopics.METER_READING_CREATED, groupId = "alert-service-group")
    public void handleMeterReadingCreated(MeterReadingCreatedEvent event) {
        logger.info("Consumed '{}' for meterId={}, householdId={}, consumption={} kL",
                KafkaTopics.METER_READING_CREATED,
                event.getMeterId(),
                event.getHouseholdId(),
                event.getConsumption());
        try {
            alertEngineService.evaluateSingleReading(event);
        } catch (Exception ex) {
            logger.error("Error evaluating meter reading event (logId={}): {}", event.getLogId(), ex.getMessage());
        }
    }
}