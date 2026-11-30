package com.codecrew.smartwater.notification.service;

import com.codecrew.smartwater.notification.dto.response.NotificationPushDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class WebSocketPushService {

    private static final Logger logger = LoggerFactory.getLogger(WebSocketPushService.class);

    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketPushService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * Push a private notification to a specific logged-in user (subscribes to /user/queue/notifications).
     */
    public void sendToUser(String userEmail, NotificationPushDto payload) {
        if (userEmail == null || userEmail.isBlank()) {
            return;
        }
        messagingTemplate.convertAndSendToUser(userEmail, "/queue/notifications", payload);
        logger.info("WebSocket pushed [{}] to user '{}'", payload.getType(), userEmail);
    }

    /**
     * Broadcast a real-time event to a topic (e.g., /topic/announcements, /topic/admin/alerts, /topic/household/{id}/usage).
     */
    public void broadcastToTopic(String topic, NotificationPushDto payload) {
        messagingTemplate.convertAndSend(topic, payload);
        logger.info("WebSocket broadcast [{}] to topic '{}'", payload.getType(), topic);
    }
}