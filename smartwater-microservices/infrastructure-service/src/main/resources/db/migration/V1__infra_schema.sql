-- Infrastructure Service Schema: apartments, households, water_meters

CREATE TABLE IF NOT EXISTS apartments (
                                          id                BIGSERIAL PRIMARY KEY,
                                          name              VARCHAR(255)   NOT NULL UNIQUE,
    address           VARCHAR(500)   NOT NULL,
    total_flats       INTEGER        NOT NULL,
    common_area_sq_ft NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    created_at        TIMESTAMP WITH TIME ZONE DEFAULT now()
    );

CREATE TABLE IF NOT EXISTS households (
                                          id              BIGSERIAL PRIMARY KEY,
                                          flat_number     VARCHAR(50)    NOT NULL,
    floor           INTEGER        NOT NULL,
    area_sq_ft      NUMERIC(10, 2) NOT NULL,
    occupants_count INTEGER        NOT NULL DEFAULT 1,
    apartment_id    BIGINT         NOT NULL REFERENCES apartments(id) ON DELETE CASCADE,
    resident_id     BIGINT         UNIQUE,
    created_at      TIMESTAMP WITH TIME ZONE DEFAULT now(),
    CONSTRAINT uk_apartment_flat UNIQUE (apartment_id, flat_number)
    );

CREATE TABLE IF NOT EXISTS water_meters (
                                            id                 BIGSERIAL PRIMARY KEY,
                                            meter_number       VARCHAR(100)   NOT NULL UNIQUE,
    installation_date  DATE           NOT NULL,
    status             VARCHAR(50)    NOT NULL DEFAULT 'ACTIVE',
    is_virtual         BOOLEAN        NOT NULL DEFAULT true,
    last_reading_value NUMERIC(12, 3) NOT NULL DEFAULT 0.000,
    last_reading_date  DATE,
    household_id       BIGINT         NOT NULL UNIQUE REFERENCES households(id) ON DELETE CASCADE,
    created_at         TIMESTAMP WITH TIME ZONE DEFAULT now()
    );