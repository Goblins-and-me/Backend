package com.shop.SweetStory.chat.controller;

import com.shop.SweetStory.chat.dto.ChatMessageListResponse;
import com.shop.SweetStory.chat.dto.ChatMessageListResponse;
import com.shop.SweetStory.chat.dto.ChatMessageResponse;
import com.shop.SweetStory.chat.dto.CustomerSendMessageRequest;
import com.shop.SweetStory.chat.entity.ChatMessage;
import com.shop.SweetStory.chat.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatController(ChatService chatService, SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    @GetMapping("/messages")
    public ResponseEntity<ChatMessageListResponse> getMyMessages(Authentication authentication) {
        String customerEmail = extractEmail(authentication);
        return ResponseEntity.ok(chatService.getMyMessages(customerEmail));
    }

    @MessageMapping("/chat.send")
    public void handleCustomerMessage(
            @Valid @Payload CustomerSendMessageRequest request,
            Principal principal
    ) {
        String customerEmail = extractEmail(principal);
        ChatMessageResponse saved = chatService.sendCustomerMessage(customerEmail, request);

        messagingTemplate.convertAndSend("/topic/admin.chats", saved);
        messagingTemplate.convertAndSendToUser(customerEmail, "/queue/messages", saved);
    }

    private String extractEmail(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            throw new IllegalStateException("Authenticated user not found");
        }
        return authentication.getName();
    }

    private String extractEmail(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new IllegalStateException("Authenticated WebSocket principal not found");
        }
        return principal.getName();
    }
}