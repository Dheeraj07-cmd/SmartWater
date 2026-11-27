package com.codecrew.smartwater.common.event;

public final class KafkaTopics {

    private KafkaTopics() {
    }

    public static final String METER_READING_CREATED = "meter.reading.created";
    public static final String INVOICE_GENERATED = "invoice.generated";
    public static final String LEAK_DETECTED = "leak.detected";
    public static final String USER_REGISTERED = "user.registered";
    public static final String PASSWORD_RESET_REQUESTED = "password.reset.requested";
    public static final String TICKET_CREATED = "ticket.created";
    public static final String ANNOUNCEMENT_PUBLISHED = "announcement.published";
    public static final String BILLING_CYCLE_CLOSED = "billing.cycle.closed";
    public static final String TICKET_STATUS_UPDATED = "ticket.status.updated";
}