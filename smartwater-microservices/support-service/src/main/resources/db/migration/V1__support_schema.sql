-- Support Service Schema: support_tickets

CREATE TABLE IF NOT EXISTS support_tickets (
                                               id          BIGSERIAL PRIMARY KEY,
                                               resident_id BIGINT        NOT NULL,
                                               issue_type  VARCHAR(100)  NOT NULL,
    description VARCHAR(1000) NOT NULL,
    status      VARCHAR(50)   NOT NULL DEFAULT 'OPEN',
    created_at  TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP WITH TIME ZONE
                              );

CREATE INDEX IF NOT EXISTS idx_support_tickets_resident ON support_tickets (resident_id);