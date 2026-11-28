-- CQRS Read Model populated asynchronously by Kafka (meter.reading.created)

CREATE TABLE IF NOT EXISTS billing_usage_ledger (
                                                    id             BIGSERIAL PRIMARY KEY,
                                                    source_log_id  BIGINT,
                                                    meter_id       BIGINT         NOT NULL,
                                                    household_id   BIGINT         NOT NULL,
                                                    apartment_id   BIGINT         NOT NULL,
                                                    reading_date   DATE           NOT NULL,
                                                    consumption_kl NUMERIC(12, 3) NOT NULL,
    recorded_at    TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
                                 CONSTRAINT uk_billing_ledger_meter_date UNIQUE (meter_id, reading_date)
    );

CREATE INDEX IF NOT EXISTS idx_billing_ledger_apt_date
    ON billing_usage_ledger (apartment_id, reading_date);