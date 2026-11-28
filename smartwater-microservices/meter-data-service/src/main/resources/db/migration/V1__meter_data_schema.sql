-- Meter Data Service Schema: water_usage_logs

CREATE TABLE IF NOT EXISTS water_usage_logs (
                                                id              BIGSERIAL PRIMARY KEY,
                                                meter_id        BIGINT         NOT NULL,
                                                reading_date    DATE           NOT NULL,
                                                current_reading NUMERIC(12, 3) NOT NULL,
    consumption     NUMERIC(12, 3) NOT NULL,
    reading_source  VARCHAR(50)    NOT NULL,
    is_simulated    BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
                                  CONSTRAINT uk_meter_reading_date UNIQUE (meter_id, reading_date)
    );

CREATE INDEX IF NOT EXISTS idx_usage_meter_date ON water_usage_logs (meter_id, reading_date);