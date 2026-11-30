package com.codecrew.smartwater.notification.config;

import com.codecrew.smartwater.common.event.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic meterReadingCreatedTopic() {
        return TopicBuilder.name(KafkaTopics.METER_READING_CREATED).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic invoiceGeneratedTopic() {
        return TopicBuilder.name(KafkaTopics.INVOICE_GENERATED).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic leakDetectedTopic() {
        return TopicBuilder.name(KafkaTopics.LEAK_DETECTED).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic userRegisteredTopic() {
        return TopicBuilder.name(KafkaTopics.USER_REGISTERED).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic passwordResetRequestedTopic() {
        return TopicBuilder.name(KafkaTopics.PASSWORD_RESET_REQUESTED).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic ticketCreatedTopic() {
        return TopicBuilder.name(KafkaTopics.TICKET_CREATED).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic announcementPublishedTopic() {
        return TopicBuilder.name(KafkaTopics.ANNOUNCEMENT_PUBLISHED).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic billingCycleClosedTopic() {
        return TopicBuilder.name(KafkaTopics.BILLING_CYCLE_CLOSED).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic ticketStatusUpdatedTopic() {
        return TopicBuilder.name(KafkaTopics.TICKET_STATUS_UPDATED).partitions(1).replicas(1).build();
    }
}