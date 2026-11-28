-- Billing Service Schema: tariff_plans, billing_cycles, bulk_water_purchases, invoices

CREATE TABLE IF NOT EXISTS tariff_plans (
                                            id                 BIGSERIAL PRIMARY KEY,
                                            apartment_id       BIGINT         NOT NULL,
                                            plan_name          VARCHAR(255)   NOT NULL,
    base_rate_per_kl   NUMERIC(10, 2) NOT NULL,
    tier1_threshold_kl NUMERIC(10, 2) NOT NULL,
    tier2_rate_per_kl  NUMERIC(10, 2) NOT NULL,
    tier2_threshold_kl NUMERIC(10, 2),
    tier3_rate_per_kl  NUMERIC(10, 2),
    effective_from     DATE           NOT NULL,
    is_active          BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
                                     );

CREATE TABLE IF NOT EXISTS billing_cycles (
                                              id           BIGSERIAL PRIMARY KEY,
                                              apartment_id BIGINT       NOT NULL,
                                              cycle_name   VARCHAR(100) NOT NULL,
    start_date   DATE         NOT NULL,
    end_date     DATE         NOT NULL,
    status       VARCHAR(50)  NOT NULL DEFAULT 'OPEN',
    created_at   TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
                               );

CREATE TABLE IF NOT EXISTS bulk_water_purchases (
                                                    id               BIGSERIAL PRIMARY KEY,
                                                    apartment_id     BIGINT         NOT NULL,
                                                    billing_cycle_id BIGINT         NOT NULL REFERENCES billing_cycles(id) ON DELETE CASCADE,
    purchase_date    DATE           NOT NULL,
    volume_kl        NUMERIC(10, 2) NOT NULL,
    total_cost       NUMERIC(12, 2) NOT NULL,
    vendor_name      VARCHAR(255),
    created_at       TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
                                                                                                                               );

CREATE TABLE IF NOT EXISTS invoices (
                                        id                 BIGSERIAL PRIMARY KEY,
                                        household_id       BIGINT         NOT NULL,
                                        billing_cycle_id   BIGINT         NOT NULL REFERENCES billing_cycles(id) ON DELETE CASCADE,
    invoice_number     VARCHAR(100)   NOT NULL UNIQUE,
    issue_date         DATE           NOT NULL,
    due_date           DATE           NOT NULL,
    consumption_kl     NUMERIC(10, 3) NOT NULL DEFAULT 0.000,
    metered_charge     NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    shared_area_charge NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_amount       NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    status             VARCHAR(50)    NOT NULL DEFAULT 'UNPAID',
    pdf_path           VARCHAR(500),
    created_at         TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
                                                                                                                     );

CREATE INDEX IF NOT EXISTS idx_invoices_household ON invoices (household_id);
CREATE INDEX IF NOT EXISTS idx_invoices_cycle ON invoices (billing_cycle_id);