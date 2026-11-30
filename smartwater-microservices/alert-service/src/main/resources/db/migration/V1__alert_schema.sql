-- Alert Service Schema: usage_alerts

CREATE TABLE IF NOT EXISTS usage_alerts (
                                            id           BIGSERIAL PRIMARY KEY,
                                            household_id BIGINT       NOT NULL,
                                            alert_type   VARCHAR(50)  NOT NULL,
    message      VARCHAR(500) NOT NULL,
    is_read      BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
                               );

CREATE INDEX IF NOT EXISTS idx_usage_alerts_household ON usage_alerts (household_id);