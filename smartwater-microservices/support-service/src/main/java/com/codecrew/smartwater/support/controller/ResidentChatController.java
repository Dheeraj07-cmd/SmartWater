package com.codecrew.smartwater.support.controller;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.support.dto.request.ChatRequest;
import com.codecrew.smartwater.support.dto.response.ChatResponse;
import com.codecrew.smartwater.support.service.AiChatbotService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/resident/support/chat")
@Tag(name = "AI Support Chatbot", description = "Spring AI + Groq conversational resident assistant")
@SecurityRequirement(name = "BearerAuth")
public class ResidentChatController {

    private final AiChatbotService aiChatbotService;

    public ResidentChatController(AiChatbotService aiChatbotService) {
        this.aiChatbotService = aiChatbotService;
    }

    @PostMapping
    @Operation(summary = "Ask SmartWater AI about bills, water usage, leak alerts, conservation tips, or create a support ticket")
    public ResponseEntity<ApiResponse<ChatResponse>> chat(
            @Valid @RequestBody ChatRequest request,
            Authentication authentication) {
        ChatResponse response = aiChatbotService.chat(authentication.getName(), request.getMessage());
        return ResponseEntity.ok(ApiResponse.success("AI response generated", response));
    }

    @DeleteMapping("/history")
    @Operation(summary = "Clear current resident's chat conversation history")
    public ResponseEntity<ApiResponse<String>> clearHistory(Authentication authentication) {
        aiChatbotService.clearConversation(authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Chat history cleared", null));
    }
}