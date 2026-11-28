package com.codecrew.smartwater.billing.kafka;

import com.codecrew.smartwater.billing.model.BillingUsageLedger;
import com.codecrew.smartwater.billing.repository.BillingUsageLedgerRepository;
import com.codecrew.smartwater.common.event.KafkaTopics;
import com.codecrew.smartwater.common.event.MeterReadingCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class MeterReadingBillingConsumer {

    private static final Logger logger = LoggerFactory.getLogger(MeterReadingBillingConsumer.class);

    private final BillingUsageLedgerRepository ledgerRepository;

    public MeterReadingBillingConsumer(BillingUsageLedgerRepository ledgerRepository) {
        this.ledgerRepository = ledgerRepository;
    }

    @Transactional
    @KafkaListener(topics = KafkaTopics.METER_READING_CREATED, groupId = "billing-service-group")
    public void handleMeterReadingCreated(MeterReadingCreatedEvent event) {
        if (event == null || event.getMeterId() == null || event.getReadingDate() == null
                || event.getHouseholdId() == null || event.getApartmentId() == null) {
            return;
        }

        // Idempotency guard: ignore duplicate redeliveries safely
        if (ledgerRepository.existsByMeterIdAndReadingDate(event.getMeterId(), event.getReadingDate())) {
            logger.debug("Billing ledger already contains meterId={} on {}, skipping duplicate.",
                    event.getMeterId(), event.getReadingDate());
            return;
        }

        BillingUsageLedger entry = BillingUsageLedger.builder()
                .sourceLogId(event.getLogId())
                .meterId(event.getMeterId())
                .householdId(event.getHouseholdId())
                .apartmentId(event.getApartmentId())
                .readingDate(event.getReadingDate())
                .consumptionKl(event.getConsumption())
                .build();

        ledgerRepository.save(entry);
        logger.info("Updated billing CQRS ledger: apartmentId={}, meterId={}, date={}, +{} kL",
                event.getApartmentId(), event.getMeterId(), event.getReadingDate(), event.getConsumption());
    }
}