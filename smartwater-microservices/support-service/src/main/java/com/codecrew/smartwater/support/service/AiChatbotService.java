package com.codecrew.smartwater.support.service;

import com.codecrew.smartwater.support.ai.ResidentContextService;
import com.codecrew.smartwater.support.ai.SupportTicketTools;
import com.codecrew.smartwater.support.dto.response.ChatResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AiChatbotService {

    private static final Logger logger = LoggerFactory.getLogger(AiChatbotService.class);
    private static final int MAX_HISTORY_MESSAGES = 12; // 6 user/assistant turns

    private static final String SYSTEM_PROMPT_TEMPLATE = """
            You are SmartWater AI, a helpful, concise resident support assistant for the SmartWater apartment water management platform.
            Use ONLY the live resident data provided below to answer billing, usage, meter, and alert questions accurately.
            Currency is Indian Rupees (INR) and water volume is measured in kiloliters (kL, where 1 kL = 1,000 liters).
            
            Guidelines:
            - For billing questions: explain metered tiered charges, shared area tanker/bulk charges, total due, and due date clearly.
            - For leak alerts: advise checking taps, toilet flappers, concealed pipes, and marking the alert as read once resolved.
            - For conservation tips: tailor advice to the resident's actual daily average usage (normal Indian household usage is ~0.400–0.650 kL/day).
            - If the resident explicitly asks to report a meter fault, leak, or billing dispute, invoke the createSupportTicket tool immediately and confirm the ticket ID.
            - Never invent numbers or invoices that are not present in the context below.
            - If you cannot resolve an issue or data is unavailable, politely suggest contacting the apartment administrator via the Support Desk.
            
            === LIVE RESIDENT CONTEXT ===
            %s
            """;

    private final ChatClient chatClient;
    private final ResidentContextService contextService;
    private final SupportTicketService supportTicketService;

    @Value("${spring.ai.openai.api-key:}")
    private String apiKey;

    @Value("${spring.ai.openai.chat.options.model:llama-3.3-70b-versatile}")
    private String activeModel;

    private final Map<String, List<Message>> conversationHistory = new ConcurrentHashMap<>();

    public AiChatbotService(ChatClient.Builder chatClientBuilder,
                            ResidentContextService contextService,
                            SupportTicketService supportTicketService) {
        this.chatClient = chatClientBuilder.build();
        this.contextService = contextService;
        this.supportTicketService = supportTicketService;
    }

    @CircuitBreaker(name = "groqAi", fallbackMethod = "chatFallback")
    public ChatResponse chat(String userEmail, String userMessage) {
        if (apiKey == null || apiKey.isBlank() || apiKey.startsWith("dummy") || apiKey.startsWith("gsk_YOUR_")) {
            logger.warn("Groq API key is not configured; returning fallback response.");
            return buildFallback("The SmartWater AI Assistant is not configured yet. Please submit a support ticket in the Helpdesk tab or contact your apartment admin.");
        }

        String liveContext = contextService.buildResidentContext(userEmail);
        String systemPrompt = String.format(SYSTEM_PROMPT_TEMPLATE, liveContext);

        List<Message> history = conversationHistory.computeIfAbsent(userEmail, k -> new ArrayList<>());
        List<Message> messagesToSend;
        synchronized (history) {
            messagesToSend = new ArrayList<>(history);
        }

        SupportTicketTools ticketTools = new SupportTicketTools(supportTicketService, userEmail);

        String aiReply = chatClient.prompt()
                .system(systemPrompt)
                .messages(messagesToSend)
                .user(userMessage)
                .tools(ticketTools)
                .call()
                .content();

        if (aiReply == null || aiReply.isBlank()) {
            return buildFallback("I couldn't generate a response right now. Please try again or contact your apartment administrator.");
        }

        synchronized (history) {
            history.add(new UserMessage(userMessage));
            history.add(new AssistantMessage(aiReply));
            while (history.size() > MAX_HISTORY_MESSAGES) {
                history.remove(0);
            }
        }

        return ChatResponse.builder()
                .reply(aiReply.trim())
                .model(activeModel)
                .fallback(false)
                .timestamp(Instant.now())
                .build();
    }

    public ChatResponse chatFallback(String userEmail, String userMessage, Throwable ex) {
        logger.error("CircuitBreaker fallback [groqAi] for user {}: {}", userEmail, ex.getMessage());
        return buildFallback("Our AI assistant is temporarily busy. Please try again in a moment, or submit a ticket directly via the Support Helpdesk.");
    }

    public void clearConversation(String userEmail) {
        conversationHistory.remove(userEmail);
    }

    private ChatResponse buildFallback(String message) {
        return ChatResponse.builder()
                .reply(message)
                .model("fallback")
                .fallback(true)
                .timestamp(Instant.now())
                .build();
    }
}